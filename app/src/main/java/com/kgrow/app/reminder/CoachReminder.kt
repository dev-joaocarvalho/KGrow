package com.kgrow.app.reminder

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
import com.kgrow.app.data.*
import com.kgrow.app.water.WaterReminder
import java.time.LocalDate
import java.time.ZoneId

/**
 * Lembrete diário do coach: um pouco antes do horário em que a pessoa costuma treinar,
 * avisa o treino do dia (com duração e foco) ou que hoje é dia de descanso.
 */
object CoachReminder {

    private const val CHANNEL = "kgrow_coach"
    private const val ACTION = "com.kgrow.app.COACH_REMIND"
    private const val NOTIFICATION_ID = 4400
    private var scheduled: Pair<Boolean, Int>? = null

    fun hourFor(s: Settings, workouts: List<Workout>): Int =
        s.reminderHour ?: (Coach.typicalHour(workouts) - 1).coerceIn(6, 21)

    fun schedule(context: Context, s: Settings, workouts: List<Workout>) {
        val hour = hourFor(s, workouts)
        val key = s.coachReminders to hour
        if (key == scheduled) return
        scheduled = key
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = remindIntent(context)
        am.cancel(pi)
        if (!s.coachReminders) {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
            return
        }
        createChannel(context)
        val zone = ZoneId.systemDefault()
        var next = LocalDate.now().atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
        if (next <= System.currentTimeMillis() + 60_000) next += AlarmManager.INTERVAL_DAY
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, next, AlarmManager.INTERVAL_DAY, pi)
    }

    fun reschedule(context: Context) {
        scheduled = null
        val repo = Repository.get(context)
        schedule(context, repo.settings.value, repo.data.value.workouts)
    }

    private fun remindIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 4401,
        Intent(context, CoachReceiver::class.java).setAction(ACTION),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun openIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 4402,
        Intent(context, MainActivity::class.java)
            .putExtra(WaterReminder.EXTRA_OPEN, "home")
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, "Treino do dia", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "O coach avisa o treino de hoje ou se é dia de descanso"
        }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private fun canNotify(context: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    internal fun remind(context: Context) {
        val repo = Repository.get(context)
        val s = repo.settings.value
        val d = repo.data.value
        if (!s.coachReminders || !s.onboarded || d.active != null || !canNotify(context)) return
        if (d.workouts.any { it.startedAt.toLocalDate() == LocalDate.now() }) return
        val all = ExerciseLibrary.all + d.customExercises
        val week = WeekPlanner.plan(d.workouts, all, s, d.body, checkIn = d.checkInToday())
        val today = week.firstOrNull() ?: return
        val plan = DailyPlanner.plans(d.workouts, all, s, body = d.body, checkIn = d.checkInToday()).firstOrNull()
        val (title, text) = if (today.rest || plan == null || plan.restRecommended) {
            "Hoje é dia de descanso" to today.reason
        } else {
            "Hoje: ${plan.title}" to "${plan.exercises.size} exercícios · ${DailyPlanner.minutesLabel(plan.minutes)} · ${plan.reason}"
        }
        createChannel(context)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_coach)
            .setColor(s.accent.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openIntent(context))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, n)
    }
}

class CoachReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        CoachReminder.remind(context)
    }
}
