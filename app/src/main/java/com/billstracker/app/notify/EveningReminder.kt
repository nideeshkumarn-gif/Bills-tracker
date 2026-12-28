package com.billstracker.app.notify

import android.Manifest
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
import com.billstracker.app.R
import com.billstracker.app.data.Expense
import com.billstracker.app.data.ExpenseRepository
import com.billstracker.app.settings.SettingsStore
import com.billstracker.app.ui.MainActivity
import com.billstracker.app.util.Dates
import com.billstracker.app.util.Money
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Once a day, asks about spends that still need a category. Stays silent when there are none. */
object EveningReminder {
    const val CHANNEL = "reminders"
    /** Spend notifications use their row id, which is always positive. */
    const val NOTIFICATION_ID = -1
    const val ACTION_REMIND = "com.billstracker.app.REMIND"
    const val EXTRA_DAY = "day"

    fun createChannel(context: Context) {
        val ch = NotificationChannel(CHANNEL, "End-of-day reminder", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Reminds you about spends that still need a category"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    /**
     * When to remind next. If today's reminder is still due, that is today even when the time has passed, so that
     * opening the app or restarting the phone just then doesn't lose it.
     */
    fun next(now: LocalDateTime, minutes: Int, handled: LocalDate?): LocalDateTime {
        val today = now.toLocalDate()
        return (if (handled == today) today.plusDays(1) else today).atTime(LocalTime.ofSecondOfDay(minutes * 60L))
    }

    /** Sets the next alarm, replacing any earlier one. Alarms are lost on restart, so this runs whenever the app starts. */
    fun schedule(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val settings = SettingsStore.get(context).current
        val at = next(LocalDateTime.now(), settings.reminderMinutes, handled(context))
        val intent = PendingIntent.getBroadcast(
            context, NOTIFICATION_ID,
            Intent(context, EveningReminderReceiver::class.java).setAction(ACTION_REMIND).putExtra(EXTRA_DAY, at.toLocalDate().toEpochDay()),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (!settings.reminder) return alarms.cancel(intent)
        // May come a few minutes late. Exact alarms would need a permission that this isn't worth.
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), intent)
    }

    /** Call after the person changes the reminder: a time already gone today starts tomorrow, a later one still counts today. */
    fun onSettingsChanged(context: Context) {
        val now = LocalDateTime.now()
        val passed = now.toLocalTime() >= LocalTime.ofSecondOfDay(SettingsStore.get(context).current.reminderMinutes * 60L)
        setHandled(context, if (passed) now.toLocalDate() else null)
        schedule(context)
    }

    fun handled(context: Context): LocalDate? =
        prefs(context).getLong("handledDay", -1).takeIf { it >= 0 }?.let(LocalDate::ofEpochDay)

    fun setHandled(context: Context, day: LocalDate?) =
        prefs(context).edit().putLong("handledDay", day?.toEpochDay() ?: -1).apply()

    private fun prefs(context: Context) = context.getSharedPreferences("reminder", Context.MODE_PRIVATE)

    /** Shows the reminder if any spend is waiting. Money received doesn't count. */
    suspend fun remind(context: Context) {
        val waiting = ExpenseRepository.get(context).pending.first().filter { !it.isIncome }
        if (waiting.isNotEmpty()) show(context, waiting)
    }

    private fun show(context: Context, waiting: List<Expense>) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val open = PendingIntent.getActivity(
            context, NOTIFICATION_ID,
            // A fresh start, so that it opens on Home, where these spends are listed first.
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = text(waiting, Dates.startOfDay())
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_rupee)
            .setContentTitle(title(waiting.size))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, n)
        } catch (_: SecurityException) { }
    }

    fun title(count: Int) = if (count == 1) "1 spend needs a category" else "$count spends need a category"

    fun text(waiting: List<Expense>, startOfToday: Long): String {
        val earlier = waiting.count { it.timestamp < startOfToday }
        val from = when (earlier) {
            0 -> "from today"
            waiting.size -> "from earlier days"
            else -> "in all, $earlier from earlier days"
        }
        return "${Money.format(waiting.sumOf { it.amount })} $from. Tap to sort ${if (waiting.size == 1) "it" else "them"}."
    }
}

/** Gets the daily alarm, and sets it again after a restart, an app update or a clock change. */
class EveningReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != EveningReminder.ACTION_REMIND) return EveningReminder.schedule(context)

        // The day the alarm was set for, which can be yesterday when a late one arrives after midnight.
        val day = LocalDate.ofEpochDay(intent.getLongExtra(EveningReminder.EXTRA_DAY, LocalDate.now().toEpochDay()))
        // App start sets a due alarm again just before this runs, so the same one can arrive twice.
        if (day == EveningReminder.handled(context)) return
        EveningReminder.setHandled(context, day)
        EveningReminder.schedule(context)
        if (!SettingsStore.get(context).current.reminder) return

        val result = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                EveningReminder.remind(context)
            } finally {
                result.finish()
            }
        }
    }
}
