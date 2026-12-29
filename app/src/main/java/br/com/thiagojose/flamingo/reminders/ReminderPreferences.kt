package br.com.thiagojose.flamingo.reminders

import android.content.Context
import androidx.core.content.edit
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

internal class ReminderPreferences(context: Context) {
    private val preferences = context.getSharedPreferences("flamingo_reminders", Context.MODE_PRIVATE)

    fun read(kind: ReminderKind): DailySchedule {
        val key = kind.requestCode
        val minutes = preferences.getInt("$key.minutes", -1)
        val time = if (minutes in 0 until 24 * 60) {
            LocalTime.of(minutes / 60, minutes % 60)
        } else {
            kind.defaultTime
        }
        return DailySchedule(
            reminder = Reminder(kind, time, preferences.getBoolean("$key.enabled", false)),
            pending = preferences.getLong("$key.pending", 0L).takeIf { it > 0 }?.let(Instant::ofEpochMilli),
            handledOn = preferences.getLong("$key.handled", -1L).takeIf { it >= 0 }?.let(LocalDate::ofEpochDay),
            skippedOn = preferences.getLong("$key.skipped", -1L).takeIf { it >= 0 }?.let(LocalDate::ofEpochDay),
        )
    }

    fun write(schedule: DailySchedule) {
        val reminder = schedule.reminder
        val key = reminder.kind.requestCode
        preferences.edit {
            putInt("$key.minutes", reminder.time.toSecondOfDay() / 60)
            putBoolean("$key.enabled", reminder.enabled)
            putLong("$key.pending", schedule.pending?.toEpochMilli() ?: 0L)
            putLong("$key.handled", schedule.handledOn?.toEpochDay() ?: -1L)
            if (schedule.skippedOn == null) {
                remove("$key.skipped")
            } else {
                putLong("$key.skipped", schedule.skippedOn.toEpochDay())
            }
        }
    }

    fun clear() = preferences.edit { clear() }
}
