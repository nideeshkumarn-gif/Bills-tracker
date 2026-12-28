package com.billstracker.app.notify

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.billstracker.app.data.Expense
import com.billstracker.app.data.ExpenseRepository
import com.billstracker.app.data.FreshDatabase
import com.billstracker.app.settings.SettingsStore
import com.billstracker.app.ui.DialogScreen
import com.billstracker.app.ui.screens.ReminderTimeDialog
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EveningReminderTest {
    @get:Rule val database = FreshDatabase()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val ninePm = 21 * 60

    @Test fun nextTime() {
        val day = LocalDate.of(2026, 12, 31)
        val at = day.atTime(21, 0)
        assertEquals(at, EveningReminder.next(day.atTime(8, 0), ninePm, handled = day.minusDays(1)))
        // Due but not delivered yet: still today's, so it goes off at once.
        assertEquals(at, EveningReminder.next(day.atTime(21, 5), ninePm, handled = null))
        assertEquals(LocalDateTime.of(2027, 1, 1, 21, 0), EveningReminder.next(day.atTime(21, 5), ninePm, handled = day))
    }

    @Test fun wording() {
        val today = 1_000_000L
        fun spend(amount: Double, time: Long) = Expense(amount = amount, timestamp = time, pending = true)
        assertEquals("1 spend needs a category", EveningReminder.title(1))
        assertEquals("₹100 from today. Tap to sort it.", EveningReminder.text(listOf(spend(100.0, today)), today))
        assertEquals("₹350 in all, 1 from earlier days. Tap to sort them.",
            EveningReminder.text(listOf(spend(100.0, today), spend(250.0, today - 1)), today))
    }

    @Test fun remindsOnlyAboutSpendsWithoutACategory() = runBlocking {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val repo = ExpenseRepository.get(app)
        fun shown(): Notification? =
            shadowOf(app.getSystemService(NotificationManager::class.java)).getNotification(EveningReminder.NOTIFICATION_ID)

        repo.save(Expense(amount = 50.0, pending = false))
        repo.save(Expense(amount = 60.0, pending = true, isIncome = true))
        EveningReminder.remind(app)
        assertNull(shown())

        repo.save(Expense(amount = 100.0, pending = true))
        repo.save(Expense(amount = 200.0, pending = true))
        EveningReminder.remind(app)
        assertEquals("2 spends need a category", shown()!!.extras.getString(Notification.EXTRA_TITLE))
    }

    @Test fun alarmFollowsTheSettingAndMovesOnOnceDelivered() {
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
        assertNotNull("set when the app starts", alarms.peekNextScheduledAlarm())

        SettingsStore.get(app).update { it.copy(reminder = false) }
        EveningReminder.onSettingsChanged(app)
        assertNull(alarms.peekNextScheduledAlarm())

        SettingsStore.get(app).update { it.copy(reminder = true) }
        EveningReminder.onSettingsChanged(app)
        EveningReminder.setHandled(app, null)
        val today = LocalDate.now()
        app.sendBroadcast(Intent(app, EveningReminderReceiver::class.java)
            .setAction(EveningReminder.ACTION_REMIND).putExtra(EveningReminder.EXTRA_DAY, today.toEpochDay()))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(today, EveningReminder.handled(app))
        assertEquals(1, alarms.scheduledAlarms.size)
        val next = java.time.Instant.ofEpochMilli(alarms.peekNextScheduledAlarm()!!.triggerAtTime)
            .atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
        assertEquals(today.plusDays(1).atTime(21, 0), next)
    }

    @Test fun timeDialogSavesTheTimeShown() {
        var saved = -1
        val screen = DialogScreen { ReminderTimeDialog(minutes = 20 * 60 + 30, onDismiss = {}, onSave = { saved = it }) }
        screen.click("Save")
        assertEquals(20 * 60 + 30, saved)
    }
}
