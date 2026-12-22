package com.kgrow.app.rest

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.kgrow.app.MainActivity
import com.kgrow.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * @param exerciseName exercício que acabou de ter a série concluída
 * @param next o que vem depois do descanso, ex.: "Supino reto · série 3 de 4 · 80 kg × 8"
 */
data class RestTimer(val exerciseName: String, val endsAt: Long, val total: Int, val next: String = "")

/**
 * Timer de descanso do processo. Fica fora do ViewModel para que os botoes da
 * notificacao e o alarme consigam agir sobre ele com o app em segundo plano.
 * Enquanto o descanso corre, um servico em primeiro plano mantem o processo vivo
 * para a notificacao mostrar o tempo restante segundo a segundo.
 */
object RestController {

    private const val CHANNEL_TIMER = "rest_timer"
    private const val CHANNEL_DONE = "rest_done"
    private const val CHANNEL_DONE_QUIET = "rest_done_quiet"
    internal const val ID_TIMER = 1001
    private const val ID_DONE = 1002

    const val ACTION_DONE = "com.kgrow.app.REST_DONE"
    const val ACTION_ADD = "com.kgrow.app.REST_ADD"
    const val ACTION_SKIP = "com.kgrow.app.REST_SKIP"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null
    private lateinit var app: Context

    /** Serviço já em primeiro plano. */
    private var service: RestService? = null

    /** Quando o serviço foi pedido ao sistema e ainda não chegou ao primeiro plano; 0 = nada pendente. */
    private var pendingSince = 0L

    /** O sistema dá poucos segundos para o serviço subir: depois disso o pedido se perdeu e vale tentar de novo. */
    private val servicePending get() = pendingSince != 0L && SystemClock.elapsedRealtime() - pendingSince < 10_000

    private val _state = MutableStateFlow<RestTimer?>(null)
    val state: StateFlow<RestTimer?> = _state.asStateFlow()

    @Volatile var inForeground = false
    @Volatile var notificationsEnabled = true
    @Volatile var vibrate = true
    @Volatile var accent: Int = com.kgrow.app.data.WHITE_ACCENT.toInt()

    fun init(context: Context) {
        if (::app.isInitialized && app === context.applicationContext) return
        app = context.applicationContext
        service = null
        pendingSince = 0L
        createChannels()
    }

    fun start(name: String, seconds: Int, next: String = "") {
        if (seconds <= 0) return
        set(RestTimer(name, System.currentTimeMillis() + seconds * 1000L, seconds, next))
    }

    fun adjust(deltaSec: Int) {
        val r = _state.value ?: return
        val ends = r.endsAt + deltaSec * 1000L
        if (ends <= System.currentTimeMillis()) skip()
        else set(r.copy(endsAt = ends, total = (r.total + deltaSec).coerceAtLeast(1)))
    }

    fun skip() {
        job?.cancel()
        _state.value = null
        cancelAlarm()
        stopService()
        nm().cancel(ID_TIMER)
    }

    private fun set(r: RestTimer) {
        _state.value = r
        nm().cancel(ID_DONE)
        scheduleAlarm(r.endsAt)
        startService()
        showCountdown(r)
        job?.cancel()
        job = scope.launch {
            var lastShown = remainingSec(r)
            while (true) {
                val cur = _state.value ?: break
                val left = cur.endsAt - System.currentTimeMillis()
                if (left <= 0) {
                    finish()
                    break
                }
                val sec = remainingSec(cur)
                if (sec != lastShown) {
                    lastShown = sec
                    showCountdown(cur)
                }
                // Acorda logo depois da virada do proximo segundo
                delay((left % 1000).coerceAtLeast(1) + 20)
            }
        }
    }

    private fun remainingSec(r: RestTimer): Int =
        ((r.endsAt - System.currentTimeMillis() + 999) / 1000).toInt().coerceAtLeast(0)

    /** Fim do descanso: em primeiro plano so vibra; em segundo plano avisa por notificacao. */
    private fun finish() {
        val r = _state.value ?: return
        _state.value = null
        job?.cancel()
        cancelAlarm()
        stopService()
        nm().cancel(ID_TIMER)
        if (inForeground || !notificationsEnabled) {
            if (vibrate) vibrateDone()
        } else {
            showDone(r.exerciseName, r.next)
        }
    }

    internal fun onAlarm(name: String, next: String, endsAt: Long) {
        _state.value?.let { r ->
            // Alarme de um descanso que acabou de ganhar mais tempo: o novo já está agendado
            if (r.endsAt - System.currentTimeMillis() < 1500) finish()
            return
        }
        // Processo recriado pelo alarme: o estado em memoria se perdeu, mas o aviso ainda vale
        stopService()
        nm().cancel(ID_TIMER)
        if (!inForeground && System.currentTimeMillis() - endsAt < 60_000) showDone(name, next)
    }

    // ---------- Servico em primeiro plano ----------

    private fun startService() {
        if (service != null || servicePending || !canNotify()) return
        pendingSince = runCatching {
            ContextCompat.startForegroundService(app, Intent(app, RestService::class.java))
            SystemClock.elapsedRealtime().coerceAtLeast(1)
        }.getOrDefault(0L)
    }

    /**
     * Só encerra um serviço que já está em primeiro plano. Parar um que ainda está subindo derruba o app;
     * nesse caso ele mesmo se encerra em [onServiceStarted], ao ver que não há mais descanso.
     */
    private fun stopService() {
        service?.finish()
        service = null
    }

    /** Notificação para o serviço entrar em primeiro plano, mesmo que o descanso já tenha acabado. */
    internal fun serviceNotification(): Notification = _state.value?.let { buildCountdown(it) }
        ?: NotificationCompat.Builder(app, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle("Descanso")
            .setSilent(true)
            .build()

    /** O serviço entrou em primeiro plano; devolve se ele ainda é necessário. */
    internal fun onServiceStarted(s: RestService): Boolean {
        pendingSince = 0L
        val needed = _state.value != null
        service = if (needed) s else null
        return needed
    }

    internal fun onServiceGone(s: RestService) { if (service === s) service = null }

    // ---------- Notificacoes ----------

    private fun nm() = NotificationManagerCompat.from(app)

    private fun canNotify(): Boolean =
        notificationsEnabled && (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    private fun createChannels() {
        val manager = app.getSystemService(NotificationManager::class.java)
        val timer = NotificationChannel(CHANNEL_TIMER, "Timer de descanso", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Contagem regressiva do descanso entre séries"
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val done = NotificationChannel(CHANNEL_DONE, "Fim do descanso", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Avisa quando o descanso termina"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 300, 150, 300, 150, 500)
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT).build(),
            )
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        // No Android 8+ quem manda na vibração é o canal: sem vibração, o aviso usa este
        val quiet = NotificationChannel(CHANNEL_DONE_QUIET, "Fim do descanso (sem vibrar)", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Usado quando a vibração está desligada no app"
            enableVibration(false)
            setSound(done.sound, done.audioAttributes)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannels(listOf(timer, done, quiet))
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        app, 0,
        Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun broadcast(action: String, code: Int): PendingIntent = PendingIntent.getBroadcast(
        app, code,
        Intent(app, RestReceiver::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun clock(sec: Int) = "${sec / 60}:${"%02d".format(sec % 60)}"

    private fun buildCountdown(r: RestTimer): Notification {
        val left = remainingSec(r)
        val elapsed = (r.total - left).coerceIn(0, r.total)
        val endsAt = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(r.endsAt))
        val next = r.next.ifBlank { r.exerciseName.takeIf { it.isNotBlank() && it != "Descanso" }?.let { "Próxima série: $it" } ?: "Próxima série em breve" }
        val n = NotificationCompat.Builder(app, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle("Descanso · ${clock(left)} restantes")
            .setContentText(next)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$next\nTermina às $endsAt · total ${clock(r.total)}"))
            .setSubText("termina às ${endsAt.dropLast(3)}")
            .setProgress(r.total, elapsed, false)
            // Cronometro desenhado pelo sistema: continua exato mesmo se o processo pausar
            .setWhen(r.endsAt)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setTimeoutAfter((r.endsAt - System.currentTimeMillis()).coerceAtLeast(1000L) + 2000L)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setColor(accent)
            .setContentIntent(openApp())
            .addAction(0, "−15s", broadcast("$ACTION_ADD:-15", 2))
            .addAction(0, "+15s", broadcast("$ACTION_ADD:15", 3))
            .addAction(0, "Pular", broadcast(ACTION_SKIP, 4))
            .build()
        // Android 16+: pede "Live Update", com o tempo restante num chip da barra de status
        if (Build.VERSION.SDK_INT >= 36) n.extras.putBoolean("android.requestPromotedOngoing", true)
        return n
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun showCountdown(r: RestTimer) {
        if (!canNotify()) return
        nm().notify(ID_TIMER, buildCountdown(r))
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun showDone(name: String, next: String) {
        if (!canNotify()) { if (vibrate) vibrateDone(); return }
        val text = next.ifBlank { if (name.isBlank() || name == "Descanso") "Bora para a próxima série" else "Próxima série: $name" }
        val n = NotificationCompat.Builder(app, if (vibrate) CHANNEL_DONE else CHANNEL_DONE_QUIET)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle("Descanso finalizado · hora da série")
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(accent)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setAutoCancel(true)
            .setTimeoutAfter(90_000)
            .setVibrate(if (vibrate) longArrayOf(0, 300, 150, 300, 150, 500) else longArrayOf(0))
            .setContentIntent(openApp())
            .build()
        nm().notify(ID_DONE, n)
    }

    // ---------- Alarme (garante o aviso com a tela apagada) ----------

    private fun alarmIntent(name: String = "", next: String = "", at: Long = 0L): PendingIntent = PendingIntent.getBroadcast(
        app, 1,
        Intent(app, RestReceiver::class.java).setAction(ACTION_DONE)
            .putExtra("name", name).putExtra("next", next).putExtra("endsAt", at),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun scheduleAlarm(at: Long) {
        val am = app.getSystemService(AlarmManager::class.java) ?: return
        val r = _state.value
        val pi = alarmIntent(r?.exerciseName.orEmpty(), r?.next.orEmpty(), at)
        runCatching {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun cancelAlarm() {
        runCatching { app.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent()) }
    }

    private fun vibrateDone() = runCatching {
        val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31)
            app.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else @Suppress("DEPRECATION") app.getSystemService(Vibrator::class.java)
        v?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 250, 120, 250, 120, 400), -1))
    }
}

/** Mantem o processo ativo durante o descanso para a contagem nao congelar em segundo plano. */
class RestService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        RestController.init(this)
        // Todo startForegroundService precisa chegar ao startForeground, mesmo que o descanso já tenha acabado
        val n = RestController.serviceNotification()
        val shown = runCatching {
            if (Build.VERSION.SDK_INT >= 34)
                startForeground(RestController.ID_TIMER, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else
                startForeground(RestController.ID_TIMER, n)
        }.isSuccess
        val needed = RestController.onServiceStarted(this)
        if (!shown || !needed) finish()
        return START_NOT_STICKY
    }

    fun finish() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        RestController.onServiceGone(this)
        super.onDestroy()
    }
}

class RestReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        RestController.init(context)
        val action = intent.action ?: return
        when {
            action == RestController.ACTION_DONE -> RestController.onAlarm(
                intent.getStringExtra("name").orEmpty(),
                intent.getStringExtra("next").orEmpty(),
                intent.getLongExtra("endsAt", 0L),
            )
            action == RestController.ACTION_SKIP -> RestController.skip()
            action.startsWith(RestController.ACTION_ADD) ->
                RestController.adjust(action.substringAfter(':').toIntOrNull() ?: 15)
        }
    }
}
