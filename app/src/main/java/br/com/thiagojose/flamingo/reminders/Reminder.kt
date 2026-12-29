package br.com.thiagojose.flamingo.reminders

import java.time.LocalTime

enum class ReminderKind(
    val label: String,
    val defaultTime: LocalTime,
    internal val requestCode: Int,
) {
    WEIGHT("Pesagem", LocalTime.of(7, 0), 101),
    BREAKFAST("Café da manhã", LocalTime.of(8, 0), 102),
    LUNCH("Almoço", LocalTime.of(12, 30), 103),
    DINNER("Jantar", LocalTime.of(19, 0), 104),
}

data class Reminder(
    val kind: ReminderKind,
    val time: LocalTime = kind.defaultTime,
    val enabled: Boolean = false,
)
