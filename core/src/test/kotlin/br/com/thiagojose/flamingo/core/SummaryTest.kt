package br.com.thiagojose.flamingo.core

import java.time.LocalDate
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class SummaryTest {
    private val today = LocalDate.of(2024, 3, 1)

    private fun weighing(daysAgo: Long, value: Double) = Measurement(today.minusDays(daysAgo), value)

    @Test
    fun noMeasurementsGivesNoValuesInsteadOfFalseZeros() {
        val result = summarize(emptyList(), today, 172.0)
        assertNull(result.latest)
        assertNull(result.previous)
        assertNull(result.yesterday)
        assertNull(result.daysSincePrevious)
        assertNull(result.deltaKg)
        assertNull(result.yesterdayDeltaKg)
        assertNull(result.bmi)
        assertEquals(0, result.week.count)
        assertNull(result.week.averageKg)
        assertNull(result.month.changeKg)
    }

    @Test
    fun anInitialWeightHasAnAverageButNoChange() {
        val result = summarize(listOf(weighing(0, 72.25)), today, 170.0)
        assertEquals(25.0, result.bmi)
        assertEquals(1, result.month.count)
        assertEquals(72.25, result.month.averageKg)
        assertNull(result.week.changeKg)
        assertNull(result.deltaKg)
        assertNull(result.previous)
    }

    @Test
    fun distinguishesPreviousReadingFromYesterdayAndDoesNotFillGaps() {
        val earlier = weighing(3, 70.0)
        val latest = weighing(0, 71.0)
        val result = summarize(listOf(latest, Measurement(today.minusDays(1), fatPercent = 20.0), earlier), today)
        assertEquals(latest, result.latest)
        assertEquals(earlier, result.previous)
        assertEquals(3L, result.daysSincePrevious)
        assertEquals(1.0, result.deltaKg)
        assertNull(result.yesterday)
        assertNull(result.yesterdayDeltaKg)
        assertEquals(2, result.week.count)
        assertEquals(70.5, result.week.averageKg)
        assertNull(result.bmi)
    }

    @Test
    fun leapDayComparisonPreservesSignAndDecimalPrecision() {
        val yesterday = weighing(1, 73.05)
        val result = summarize(listOf(yesterday, weighing(0, 73.0)), today)
        assertEquals(LocalDate.of(2024, 2, 29), result.yesterday?.date)
        assertEquals(1L, result.daysSincePrevious)
        assertEquals(-0.05, result.yesterdayDeltaKg)
        assertEquals("-0,1", signedNumber(requireNotNull(result.deltaKg)))
        assertEquals(-0.05, result.week.changeKg)
    }

    @Test
    fun missingTodayPreventsLabelingAnOldChangeAsDaily() {
        val result = summarize(listOf(weighing(2, 70.0), weighing(1, 70.0)), today)
        assertEquals(result.latest, result.yesterday)
        assertNull(result.yesterdayDeltaKg)
        assertEquals(0.0, result.deltaKg)
        assertEquals(0.0, result.week.changeKg)
    }

    @Test
    fun windowsIncludeTodayAndExcludeTheSeventhAndThirtiethDaysBack() {
        val result = summarize(
            listOf(
                weighing(6, 70.0), weighing(30, 65.0), weighing(7, 69.0),
                weighing(29, 67.0), weighing(0, 72.0),
            ),
            today,
        )
        assertEquals(2, result.week.count)
        assertEquals(71.0, result.week.averageKg)
        assertEquals(2.0, result.week.changeKg)
        assertEquals(4, result.month.count)
        assertEquals(69.5, result.month.averageKg)
        assertEquals(5.0, result.month.changeKg)
    }

    @Test
    fun oldHistoryDoesNotShiftWindowsAndRecentCompositionDoesNotReplaceTheLastWeight() {
        val old = weighing(34, 78.0)
        val result = summarize(listOf(weighing(80, 77.0), old, Measurement(today, waterKg = 40.0)), today)
        assertEquals(old, result.latest)
        assertEquals(1.0, result.deltaKg)
        assertEquals(0, result.month.count)
        assertNull(result.month.averageKg)
    }

    @Test
    fun editsCountOnceAndFutureOrInvalidMeasurementsAreExcluded() {
        val readings = listOf(
            weighing(0, 74.0), weighing(1, 71.0), weighing(0, 72.0), weighing(0, Double.NaN),
            weighing(-1, 80.0), weighing(4, 0.0), Measurement(today, waterKg = 44.0),
        )
        val result = summarize(readings, today)
        assertEquals(72.0, result.latest?.weightKg)
        assertEquals(1.0, result.deltaKg)
        assertEquals(2, result.month.count)
        assertEquals(71.5, result.month.averageKg)
    }

    @Test
    fun shuffledHistoryKeepsCalendarWindowsAcrossYearAndMonthBoundaries() {
        val random = Random(2024)
        val start = LocalDate.of(2023, 12, 1)
        val values = (0L..400L).filter { random.nextBoolean() }
            .associate { start.plusDays(it) to random.nextInt(6800, 7200) }
        val records = values.map { (date, centiKg) -> Measurement(date, centiKg / 100.0) }.shuffled(random)

        for (offset in 0L..400L) {
            val asOf = start.plusDays(offset)
            val result = summarize(records, asOf)
            for ((length, stats) in listOf(7 to result.week, 30 to result.month)) {
                val days = (0 until length).mapNotNull { values[asOf.minusDays(it.toLong())] }
                assertEquals(days.size, stats.count)
                if (days.isEmpty()) {
                    assertNull(stats.averageKg)
                } else {
                    assertEquals(days.average() / 100.0, requireNotNull(stats.averageKg), 1e-10)
                }
                val delta = if (days.size < 2) null else (days.first() - days.last()) / 100.0
                assertEquals(delta, stats.changeKg)
            }
        }
    }

    @Test
    fun stringInterpolationDoesNotRevealHealthDataOrDates() {
        val row = weighing(0, 71.25)
        val summary = summarize(listOf(row), today, 171.0)
        for (item in listOf(row, summary, summary.week)) {
            assertFalse(item.toString().any(Char::isDigit))
        }
    }
}
