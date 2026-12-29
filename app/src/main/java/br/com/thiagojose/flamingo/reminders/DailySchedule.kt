package br.com.thiagojose.flamingo.reminders

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime

/** One local-time slot and the minimum state needed to distinguish a late alarm from an obsolete one. */
internal data class DailySchedule(
    val reminder: Reminder,
    val pending: Instant? = null,
    val handledOn: LocalDate? = null,
    val skippedOn: LocalDate? = null,
) {
    private fun trigger(date: LocalDate, now: ZonedDateTime): Instant =
        date.atTime(reminder.time).atZone(now.zone).toInstant()

    private fun dueSlot(now: ZonedDateTime): Instant? {
        val scheduled = pending ?: return null
        val originalDate = scheduled.atZone(now.zone).toLocalDate()
        if (!reminder.enabled || scheduled != trigger(originalDate, now)) return null

        // The phone may have been off for days. Recover only today's slot if it is already due.
        val todayAt = trigger(now.toLocalDate(), now)
        val slot = if (scheduled < todayAt && todayAt <= now.toInstant()) todayAt else scheduled
        val delay = Duration.between(slot, now.toInstant())
        if (delay.isNegative || delay > MAX_DELAY) return null
        return slot.takeIf { eligible(it.atZone(now.zone).toLocalDate()) }
    }

    private fun eligible(date: LocalDate): Boolean = date != handledOn && date != skippedOn

    fun withWeightLoggedToday(logged: Boolean, now: ZonedDateTime): DailySchedule {
        require(reminder.kind == ReminderKind.WEIGHT)
        val skip = if (logged) now.toLocalDate() else null
        if (skippedOn == skip) return this
        // A deleted entry can re-enable a future slot, but can never undo an actual notification.
        return copy(skippedOn = skip, pending = if (logged) null else pending).refresh(now)
    }

    fun refresh(now: ZonedDateTime): DailySchedule {
        if (!reminder.enabled) return copy(pending = null)
        // Opening the app while Android is delaying delivery must not erase a due reminder.
        dueSlot(now)?.let { return copy(pending = it) }

        val today = now.toLocalDate()
        val todayAt = trigger(today, now)
        val next = if (todayAt.isAfter(now.toInstant()) && eligible(today)) {
            todayAt
        } else {
            // Recalculate on the next calendar date. A day can be 23 or 25 hours long.
            trigger(today.plusDays(1), now)
        }
        return copy(pending = next)
    }

    fun receive(expected: Instant, now: ZonedDateTime): Delivery? {
        if (pending != expected) return null
        val due = dueSlot(now)
        val date = due?.atZone(now.zone)?.toLocalDate() ?: handledOn
        val skip = skippedOn?.takeIf { it == now.toLocalDate() }
        val next = copy(pending = null, handledOn = date, skippedOn = skip).refresh(now)
        return Delivery(next, notify = due != null)
    }

    data class Delivery(val next: DailySchedule, val notify: Boolean)

    private companion object {
        // Avoid a surprise breakfast alert at lunchtime after a long period of power saving.
        val MAX_DELAY: Duration = Duration.ofHours(2)
    }
}
