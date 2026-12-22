package com.kgrow.app.water

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.kgrow.app.MainActivity
import com.kgrow.app.R
import com.kgrow.app.data.Repository
import com.kgrow.app.data.Settings
import com.kgrow.app.data.WaterEntry
import com.kgrow.app.data.fmtWater
import com.kgrow.app.data.waterOn
import java.time.LocalDate
import java.time.LocalTime

/** Lembretes de beber água, com botões para registrar o copo direto da notificação. */
object WaterReminder {

    const val CHANNEL = "kgrow_water"
    const val ACTION_REMIND = "com.kgrow.app.WATER_REMIND"
    const val ACTION_ADD = "com.kgrow.app.WATER_ADD"
    const val EXTRA_ML = "ml"
    const val EXTRA_OPEN = "com.kgrow.app.OPEN"
    const val OPEN_WATER = "water"
    private const val NOTIFICATION_ID = 4200

    private var scheduled: Triple<Boolean, Int, Int>? = null

    fun schedule(context: Context, s: Settings) {
        val key = Triple(s.waterReminders, s.waterReminderEveryMin, s.waterReminderStart)
        if (key == scheduled) return
        scheduled = key
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = remindIntent(context)
        am.cancel(pi)
        if (!s.waterReminders) {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
            return
        }
        createChannel(context)
        val interval = s.waterReminderEveryMin.coerceAtLeast(30) * 60_000L
        // Alinha os lembretes ao início da janela (ex.: 8h, 10h, 12h...).
        val startOfDay = LocalDate.now().atTime(s.waterReminderStart, 0)
            .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val now = System.currentTimeMillis()
        var next = startOfDay
        while (next <= now + 60_000) next += interval
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, next, interval, pi)
    }

    /** Reagenda após reiniciar o aparelho ou atualizar o app. */
    fun reschedule(context: Context) {
        scheduled = null
        schedule(context, Repository.get(context).settings.value)
    }

    private fun remindIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 4201,
        Intent(context, WaterReceiver::class.java).setAction(ACTION_REMIND),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun addIntent(context: Context, ml: Int): PendingIntent = PendingIntent.getBroadcast(
        context, 4300 + ml,
        Intent(context, WaterReceiver::class.java).setAction(ACTION_ADD).putExtra(EXTRA_ML, ml),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun openIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 4202,
        Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_OPEN, OPEN_WATER)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, "Lembretes de água", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Lembra de beber água ao longo do dia"
        }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private fun canNotify(context: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    internal fun remind(context: Context) {
        val repo = Repository.get(context)
        val s = repo.settings.value
        if (!s.waterReminders) return
        val hour = LocalTime.now().hour
        if (hour < s.waterReminderStart || hour >= s.waterReminderEnd) return
        val total = repo.data.value.waterOn(LocalDate.now())
        if (total >= s.waterGoalMl) return
        show(context, s, total, "Hora de beber água", "${fmtWater(total)} de ${fmtWater(s.waterGoalMl)} hoje · faltam ${fmtWater(s.waterGoalMl - total)}", alert = true)
    }

    internal fun add(context: Context, ml: Int) {
        if (ml <= 0) return
        val repo = Repository.get(context)
        repo.updateData { it.copy(water = it.water + WaterEntry(ml = ml)) }
        repo.flushNow()
        val s = repo.settings.value
        val total = repo.data.value.waterOn(LocalDate.now())
        if (total >= s.waterGoalMl) {
            show(context, s, total, "Meta de água batida!", "${fmtWater(total)} hoje. Mandou bem.", alert = false, actions = false)
        } else {
            show(context, s, total, "+${fmtWater(ml)} registrado", "${fmtWater(total)} de ${fmtWater(s.waterGoalMl)} · faltam ${fmtWater(s.waterGoalMl - total)}", alert = false)
        }
    }

    @SuppressLint("MissingPermission")
    private fun show(context: Context, s: Settings, total: Int, title: String, text: String, alert: Boolean, actions: Boolean = true) {
        if (!canNotify(context)) return
        createChannel(context)
        val b = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_water)
            .setColor(0xFF3BA7FF.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setProgress(s.waterGoalMl, total.coerceAtMost(s.waterGoalMl), false)
            .setContentIntent(openIntent(context))
            .setAutoCancel(true)
            .setOnlyAlertOnce(!alert)
            .setSilent(!alert)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setTimeoutAfter(if (alert) s.waterReminderEveryMin * 60_000L else 8_000L)
        if (actions) s.waterCups.take(3).forEach { ml -> b.addAction(0, "+${fmtWater(ml)}", addIntent(context, ml)) }
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, b.build())
    }
}

class WaterReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            WaterReminder.ACTION_REMIND -> WaterReminder.remind(context)
            WaterReminder.ACTION_ADD -> WaterReminder.add(context, intent.getIntExtra(WaterReminder.EXTRA_ML, 0))
        }
    }
}

/** Depois de reiniciar, atualizar o app ou mudar a hora ou o fuso, os alarmes precisam ser refeitos. */
private val RESCHEDULE_ON = setOf(
    Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
    Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
)

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in RESCHEDULE_ON) {
            WaterReminder.reschedule(context)
            com.kgrow.app.reminder.CoachReminder.reschedule(context)
        }
    }
}
