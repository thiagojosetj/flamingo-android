package br.com.thiagojose.flamingo.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import java.time.Instant
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** Called from the UI and the manifest receiver on the main thread. No measurements are read. */
class ReminderScheduler(context: Context) {
    private val app = context.applicationContext
    private val preferences = ReminderPreferences(app)
    private val notifications = ReminderNotifications(app)
    private val alarms = requireNotNull(app.getSystemService(AlarmManager::class.java))

    fun reminders(): List<Reminder> = ReminderKind.entries.map { preferences.read(it).reminder }

    fun notificationsEnabled(): Boolean = notifications.enabled()

    fun canNotify(kind: ReminderKind): Boolean = notifications.canNotify(kind)

    fun sendTest(kind: ReminderKind = ReminderKind.WEIGHT): Boolean = notifications.show(kind, test = true)

    /** Synchronize after loading, saving or removing today's weight. Never pass an unloaded screen state. */
    fun setWeightLoggedToday(logged: Boolean) {
        val kind = ReminderKind.WEIGHT
        val current = preferences.read(kind)
        val next = current.withWeightLoggedToday(logged, ZonedDateTime.now())
        if (current == next) return
        preferences.write(next)
        if (logged) notifications.cancelDaily(kind)
        if (current.pending != next.pending) updateAlarm(kind, next.pending)
    }

    fun save(reminder: Reminder) {
        val current = preferences.read(reminder.kind)
        val normalized = reminder.copy(time = reminder.time.truncatedTo(ChronoUnit.MINUTES))
        val unchanged = normalized == current.reminder
        val edited = if (unchanged) current else current.copy(reminder = normalized, pending = null)
        val next = edited.refresh(ZonedDateTime.now())
        preferences.write(next)
        if (normalized.enabled) notifications.createChannels() else notifications.cancel(reminder.kind)
        updateAlarm(reminder.kind, next.pending)
    }

    fun rescheduleAll() {
        val now = ZonedDateTime.now()
        for (kind in ReminderKind.entries) {
            val current = preferences.read(kind)
            if (!current.reminder.enabled) continue
            val next = current.refresh(now)
            if (current != next) preferences.write(next)
            updateAlarm(kind, next.pending)
        }
    }

    fun clear() {
        preferences.clear()
        for (kind in ReminderKind.entries) {
            updateAlarm(kind, null)
            notifications.cancel(kind)
        }
    }

    internal fun receive(kind: ReminderKind, trigger: Instant) {
        val delivery = preferences.read(kind).receive(trigger, ZonedDateTime.now()) ?: return
        // Queue tomorrow before posting. Revoking permission must not break the schedule.
        preferences.write(delivery.next)
        updateAlarm(kind, delivery.next.pending)
        if (delivery.notify) notifications.show(kind, test = false)
    }

    private fun updateAlarm(kind: ReminderKind, trigger: Instant?) {
        val flag = if (trigger == null) PendingIntent.FLAG_NO_CREATE else PendingIntent.FLAG_UPDATE_CURRENT
        val operation = PendingIntent.getBroadcast(
            app,
            kind.requestCode,
            ReminderReceiver.alarm(app, kind, trigger),
            flag or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        if (trigger == null) {
            alarms.cancel(operation)
            operation.cancel()
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.toEpochMilli(), operation)
        }
    }

    companion object {
        const val ACTION_WEIGH_IN = "br.com.thiagojose.flamingo.action.WEIGH_IN"
    }
}
