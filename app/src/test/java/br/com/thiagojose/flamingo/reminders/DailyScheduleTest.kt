package br.com.thiagojose.flamingo.reminders

import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyScheduleTest {
    private val morning = ZonedDateTime.parse("2026-01-05T07:00-03:00[America/Sao_Paulo]")
    private val weight = Reminder(ReminderKind.WEIGHT, enabled = true)
    private val scheduled = DailySchedule(weight).refresh(morning.minusMinutes(15))

    @Test
    fun allSlotsAreIndependentAndOptIn() {
        val kinds = ReminderKind.entries
        assertEquals(4, kinds.size)
        assertEquals(kinds.size, kinds.map { it.requestCode }.distinct().size)
        kinds.forEach { kind ->
            val reminder = Reminder(kind)
            assertFalse(reminder.enabled)
            assertNull(DailySchedule(reminder).refresh(morning).pending)
        }
    }

    @Test
    fun newAlarmIsAlwaysInTheFuture() {
        assertEquals(morning.toInstant(), scheduled.pending)
        assertEquals(morning.plusDays(1).toInstant(), DailySchedule(weight).refresh(morning).pending)
        assertEquals(morning.plusDays(1).toInstant(), DailySchedule(weight).refresh(morning.plusMinutes(1)).pending)
    }

    @Test
    fun deliveryRearmsOnlyOnceEvenAfterClockMovesBack() {
        val delivery = requireNotNull(scheduled.receive(morning.toInstant(), morning))
        assertTrue(delivery.notify)
        assertEquals(morning.plusDays(1).toInstant(), delivery.next.pending)
        assertNull(delivery.next.receive(morning.toInstant(), morning.plusSeconds(1)))
        assertEquals(delivery.next, delivery.next.refresh(morning.minusMinutes(30)))
    }

    @Test
    fun openingAppDoesNotDiscardADelayedAlarm() {
        val later = morning.plusMinutes(35)
        assertEquals(scheduled, scheduled.refresh(later))
        assertTrue(requireNotNull(scheduled.receive(morning.toInstant(), later)).notify)
    }

    @Test
    fun anEarlyBroadcastDoesNotNotifyOrConsumeTheSlot() {
        val early = morning.minusSeconds(1)
        val delivery = requireNotNull(scheduled.receive(morning.toInstant(), early))
        assertFalse(delivery.notify)
        assertEquals(scheduled, delivery.next)
    }

    @Test
    fun staleReminderIsSkippedButTomorrowIsStillScheduled() {
        val late = morning.plusHours(2).plusSeconds(1)
        val delivery = requireNotNull(scheduled.receive(morning.toInstant(), late))
        assertFalse(delivery.notify)
        assertEquals(morning.plusDays(1).toInstant(), delivery.next.pending)
    }

    @Test
    fun deliveryAcrossMidnightDoesNotSkipTheFollowingEvening() {
        val late = morning.withHour(23).withMinute(55)
        val slot = DailySchedule(Reminder(ReminderKind.DINNER, late.toLocalTime(), true)).refresh(morning)
        val delivery = requireNotNull(slot.receive(late.toInstant(), late.plusMinutes(25)))
        assertTrue(delivery.notify)
        assertEquals(late.plusDays(1).toInstant(), delivery.next.pending)
    }

    @Test
    fun disablingOrChangingTheTimeInvalidatesAnInFlightAlarm() {
        val disabled = scheduled.copy(reminder = weight.copy(enabled = false)).refresh(morning)
        assertNull(disabled.pending)
        assertNull(disabled.receive(morning.toInstant(), morning))
        val edited = scheduled.copy(reminder = weight.copy(time = LocalTime.NOON)).refresh(morning)
        assertEquals(morning.withHour(12).toInstant(), edited.pending)
        assertNull(edited.receive(morning.toInstant(), morning))
    }

    @Test
    fun travelKeepsTheLocalTimeAndInvalidatesAnOldTrigger() {
        val inManaus = morning.withZoneSameInstant(ZoneId.of("America/Manaus"))
        val revised = scheduled.refresh(inManaus)
        assertEquals(inManaus.withHour(7).toInstant(), revised.pending)
        assertNull(revised.receive(morning.toInstant(), inManaus))
        val oldTrigger = requireNotNull(scheduled.receive(morning.toInstant(), inManaus))
        assertFalse(oldTrigger.notify)
        assertEquals(revised, oldTrigger.next)
    }

    @Test
    fun daylightSavingTransitionsKeepTheLocalHour() {
        for ((day, hours) in listOf("2026-03-07" to 23L, "2026-10-31" to 25L)) {
            val local = LocalDate.parse(day).atTime(7, 0).atZone(ZoneId.of("America/New_York"))
            val next = DailySchedule(weight).refresh(local).pending
            assertEquals(local.plusDays(1).toInstant(), next)
            assertEquals(hours, Duration.between(local.toInstant(), next).toHours())
        }
    }

    @Test
    fun nonexistentHourShiftsForwardForOneDayOnly() {
        val start = ZonedDateTime.parse("2026-03-08T01:00-05:00[America/New_York]")
        val slot = DailySchedule(weight.copy(time = LocalTime.of(2, 30))).refresh(start)
        val actual = start.withHour(3).withMinute(30)
        assertEquals(actual.toInstant(), slot.pending)
        val delivery = requireNotNull(slot.receive(actual.toInstant(), actual))
        assertTrue(delivery.notify)
        assertEquals(actual.plusDays(1).withHour(2).toInstant(), delivery.next.pending)
    }

    @Test
    fun repeatedHourProducesOnlyOneNotification() {
        val first = ZonedDateTime.parse("2026-11-01T01:30-04:00[America/New_York]")
        val second = first.withLaterOffsetAtOverlap()
        val slot = DailySchedule(weight.copy(time = first.toLocalTime())).refresh(first.minusMinutes(1))
        val delivery = requireNotNull(slot.receive(first.toInstant(), first))
        assertTrue(delivery.notify)
        assertNull(delivery.next.receive(second.toInstant(), second))
        assertEquals(first.plusDays(1).toInstant(), delivery.next.refresh(second).pending)
    }

    @Test
    fun loggingBeforeAnAlertSkipsOnlyTodayAndIsIdempotentAcrossRefreshes() {
        val now = morning.minusMinutes(10)
        val logged = scheduled.withWeightLoggedToday(true, now)
        assertEquals(morning.plusDays(1).toInstant(), logged.pending)
        assertEquals(logged, logged.withWeightLoggedToday(true, now.plusMinutes(1)))
        assertEquals(logged, logged.refresh(morning))
        assertNull(logged.receive(morning.toInstant(), morning))
        val tomorrow = morning.plusDays(1)
        assertTrue(requireNotNull(logged.receive(tomorrow.toInstant(), tomorrow)).notify)
    }

    @Test
    fun deletingAWeightRestoresOnlyAnUpcomingAlert() {
        val now = morning.minusMinutes(10)
        val logged = scheduled.withWeightLoggedToday(true, now)
        val undone = logged.withWeightLoggedToday(false, morning.minusSeconds(1))
        assertEquals(scheduled, undone)
        assertEquals(undone, undone.withWeightLoggedToday(false, morning))
        assertTrue(requireNotNull(undone.receive(morning.toInstant(), morning)).notify)
        val lateUndo = logged.withWeightLoggedToday(false, morning.plusMinutes(5))
        assertEquals(morning.plusDays(1).toInstant(), lateUndo.pending)
        assertNull(lateUndo.receive(morning.toInstant(), morning.plusMinutes(6)))
    }

    @Test
    fun loggingDuringAnAndroidDelaySuppressesTheInFlightAlarm() {
        val logged = scheduled.withWeightLoggedToday(true, morning.plusMinutes(1))
        assertNull(logged.receive(morning.toInstant(), morning.plusMinutes(2)))
        val tomorrow = morning.plusDays(1)
        val delayed = logged.withWeightLoggedToday(false, tomorrow.plusMinutes(1))
        assertTrue(requireNotNull(delayed.receive(tomorrow.toInstant(), tomorrow.plusMinutes(2))).notify)
    }

    @Test
    fun enablingAfterLoggingOrChangingTimeDoesNotUndoTheSkip() {
        val now = morning.minusMinutes(15)
        val off = DailySchedule(Reminder(ReminderKind.WEIGHT)).withWeightLoggedToday(true, now)
        assertNull(off.pending)
        val enabled = off.copy(reminder = weight).refresh(now)
        assertEquals(morning.plusDays(1).toInstant(), enabled.pending)
        val moved = enabled.copy(reminder = weight.copy(time = LocalTime.NOON)).refresh(now)
        assertEquals(morning.plusDays(1).withHour(12).toInstant(), moved.pending)
    }

    @Test
    fun undoDoesNotDuplicateAnAlertAlreadyDeliveredThisMorning() {
        val delivered = requireNotNull(scheduled.receive(morning.toInstant(), morning)).next
        val logged = delivered.withWeightLoggedToday(true, morning.plusMinutes(1))
        val clockMovedBack = morning.minusMinutes(10)
        val undone = logged.withWeightLoggedToday(false, clockMovedBack)
        assertEquals(delivered, undone)
    }

    @Test
    fun rebootWithYesterdaysPendingAlarmRecoversTodaysSlotOnlyOnce() {
        val today = ZonedDateTime.parse("2026-12-29T07:00-03:00[America/Sao_Paulo]")
        val yesterday = today.minusDays(1).toInstant()
        val reboot = today.plusMinutes(5)
        val restored = DailySchedule(weight, yesterday).refresh(reboot)
        assertEquals(today.toInstant(), restored.pending)
        assertEquals(restored, restored.refresh(reboot.plusMinutes(1)))
        assertNull(restored.receive(yesterday, reboot))
        val delivery = requireNotNull(restored.receive(today.toInstant(), reboot))
        assertTrue(delivery.notify)
        assertEquals(today.toLocalDate(), delivery.next.handledOn)
        assertEquals(today.plusDays(1).toInstant(), delivery.next.pending)
        assertNull(delivery.next.receive(today.toInstant(), reboot))
    }

    @Test
    fun delayedBroadcastCanDeliverTodaysReminderWithoutReplayingYesterday() {
        val today = ZonedDateTime.parse("2026-12-29T07:00-03:00[America/Sao_Paulo]")
        val yesterday = today.minusDays(1).toInstant()
        val pending = DailySchedule(weight, yesterday)
        val now = today.plusMinutes(5)
        val delivery = requireNotNull(pending.receive(yesterday, now))
        assertTrue(delivery.notify)
        assertEquals(today.toLocalDate(), delivery.next.handledOn)
        assertEquals(today.plusDays(1).toInstant(), delivery.next.pending)
        assertNull(delivery.next.receive(yesterday, now))
        assertNull(delivery.next.receive(today.toInstant(), now))
    }

    @Test
    fun recoverySkipsHandledLoggedExpiredOrRescheduledReminders() {
        val earlier = morning.minusDays(2).toInstant()
        val now = morning.plusMinutes(5)
        val stale = DailySchedule(weight, earlier)
        val edited = stale.copy(reminder = weight.copy(time = LocalTime.of(6, 55)))
        for (slot in listOf(
            stale.copy(skippedOn = morning.toLocalDate()),
            stale.copy(handledOn = morning.toLocalDate()),
            edited,
        )) {
            val tomorrow = morning.plusDays(1).with(slot.reminder.time).toInstant()
            assertEquals(tomorrow, slot.refresh(now).pending)
            val delivery = requireNotNull(slot.receive(earlier, now))
            assertFalse(delivery.notify)
            assertEquals(tomorrow, delivery.next.pending)
        }
        val expired = morning.plusHours(2).plusMinutes(1)
        assertEquals(morning.plusDays(1).toInstant(), stale.refresh(expired).pending)
        assertFalse(requireNotNull(stale.receive(earlier, expired)).notify)
    }
}
