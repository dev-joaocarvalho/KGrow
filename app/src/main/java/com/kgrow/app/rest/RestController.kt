package com.kgrow.app.rest

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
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

data class RestTimer(val exerciseName: String, val endsAt: Long, val total: Int)

/**
 * Timer de descanso do processo. Fica fora do ViewModel para que os botoes da
 * notificacao e o alarme consigam agir sobre ele com o app em segundo plano.
 */
object RestController {

    private const val CHANNEL_TIMER = "rest_timer"
    private const val CHANNEL_DONE = "rest_done"
    private const val ID_TIMER = 1001
    private const val ID_DONE = 1002

    const val ACTION_DONE = "com.kgrow.app.REST_DONE"
    const val ACTION_ADD = "com.kgrow.app.REST_ADD"
    const val ACTION_SKIP = "com.kgrow.app.REST_SKIP"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null
    private lateinit var app: Context

    private val _state = MutableStateFlow<RestTimer?>(null)
    val state: StateFlow<RestTimer?> = _state.asStateFlow()

    @Volatile var inForeground = false
    @Volatile var notificationsEnabled = true
    @Volatile var vibrate = true

    fun init(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        createChannels()
    }

    fun start(name: String, seconds: Int) {
        if (seconds <= 0) return
        set(RestTimer(name, System.currentTimeMillis() + seconds * 1000L, seconds))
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
        nm().cancel(ID_TIMER)
    }

    private fun set(r: RestTimer) {
        _state.value = r
        nm().cancel(ID_DONE)
        scheduleAlarm(r.endsAt)
        showCountdown(r)
        job?.cancel()
        job = scope.launch {
            while (true) {
                val cur = _state.value ?: break
                if (System.currentTimeMillis() >= cur.endsAt) {
                    finish()
                    break
                }
                delay(250)
            }
        }
    }

    /** Fim do descanso: em primeiro plano so vibra; em segundo plano avisa por notificacao. */
    private fun finish() {
        if (_state.value == null) return
        val name = _state.value?.exerciseName.orEmpty()
        _state.value = null
        job?.cancel()
        cancelAlarm()
        nm().cancel(ID_TIMER)
        if (inForeground || !notificationsEnabled) {
            if (vibrate) vibrateDone()
        } else {
            showDone(name)
        }
    }

    internal fun onAlarm(name: String, endsAt: Long) {
        if (_state.value != null) { finish(); return }
        // Processo recriado pelo alarme: o estado em memoria se perdeu, mas o aviso ainda vale
        if (!inForeground && System.currentTimeMillis() - endsAt < 60_000) {
            nm().cancel(ID_TIMER)
            showDone(name)
        }
    }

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
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        val done = NotificationChannel(CHANNEL_DONE, "Fim do descanso", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Avisa quando o descanso termina"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 300, 150, 300, 150, 500)
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT).build(),
            )
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannels(listOf(timer, done))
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

    @android.annotation.SuppressLint("MissingPermission")
    private fun showCountdown(r: RestTimer) {
        if (!canNotify()) return
        val n = NotificationCompat.Builder(app, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle("Descanso")
            .setContentText(r.exerciseName.ifBlank { "Próxima série em breve" })
            .setSubText("${r.total / 60}:${"%02d".format(r.total % 60)}")
            .setWhen(r.endsAt)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setTimeoutAfter((r.endsAt - System.currentTimeMillis()).coerceAtLeast(1000L) + 1000L)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(0xFFB6FF3B.toInt())
            .setContentIntent(openApp())
            .addAction(0, "−15s", broadcast(ACTION_ADD + ":-15", 2))
            .addAction(0, "+15s", broadcast(ACTION_ADD + ":15", 3))
            .addAction(0, "Pular", broadcast(ACTION_SKIP, 4))
            .build()
        nm().notify(ID_TIMER, n)
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun showDone(name: String) {
        if (!canNotify()) { if (vibrate) vibrateDone(); return }
        val n = NotificationCompat.Builder(app, CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle("Descanso finalizado 💪")
            .setContentText(if (name.isBlank()) "Bora para a próxima série" else "Próxima série: $name")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(0xFFB6FF3B.toInt())
            .setAutoCancel(true)
            .setTimeoutAfter(60_000)
            .setVibrate(if (vibrate) longArrayOf(0, 300, 150, 300, 150, 500) else longArrayOf(0))
            .setContentIntent(openApp())
            .build()
        nm().notify(ID_DONE, n)
    }

    // ---------- Alarme (garante o aviso com a tela apagada) ----------

    private fun alarmIntent(name: String = "", at: Long = 0L): PendingIntent = PendingIntent.getBroadcast(
        app, 1,
        Intent(app, RestReceiver::class.java).setAction(ACTION_DONE).putExtra("name", name).putExtra("endsAt", at),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun scheduleAlarm(at: Long) {
        val am = app.getSystemService(AlarmManager::class.java) ?: return
        val pi = alarmIntent(_state.value?.exerciseName.orEmpty(), at)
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

class RestReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        RestController.init(context)
        val action = intent.action ?: return
        when {
            action == RestController.ACTION_DONE ->
                RestController.onAlarm(intent.getStringExtra("name").orEmpty(), intent.getLongExtra("endsAt", 0L))
            action == RestController.ACTION_SKIP -> RestController.skip()
            action.startsWith(RestController.ACTION_ADD) ->
                RestController.adjust(action.substringAfter(':').toIntOrNull() ?: 15)
        }
    }
}
