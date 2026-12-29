package br.com.thiagojose.flamingo.ui.chart

import java.time.LocalDate
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineSeriesTest {
    private val start = LocalDate.of(2024, 2, 26)
    private fun point(day: Int, value: Double) = Sample(start.plusDays(day.toLong()), value)

    @Test
    fun gapsAndLeapDayUseRealTimeRatherThanArrayIndices() {
        val samples = listOf(point(6, 70.0), point(0, 71.0), point(1, 72.0))
        val series = TimelineSeries(samples, start, start.plusDays(6))
        assertEquals(0f, series.x(start), 0f)
        assertEquals(1f / 6f, series.x(start.plusDays(1)), 1e-6f)
        assertEquals(0.5f, series.x(LocalDate.of(2024, 2, 29)), 1e-6f)
        assertEquals(1f, series.x(start.plusDays(6)), 0f)
        assertEquals(1, series.nearest(0.5f))
        assertEquals(2, series.nearest(0.6f))
        assertEquals(0, series.nearest(-0.5f))
        assertEquals(2, series.nearest(2f))
        assertEquals(2, series.activeIndex(null))
        assertEquals(1, series.activeIndex(start.plusDays(1)))
    }

    @Test
    fun aTieSelectsTheMostRecentOfTwoActualMeasurements() {
        val series = TimelineSeries(listOf(point(1, 80.0), point(5, 78.0)), start, start.plusDays(6))
        assertEquals(1, series.nearest(0.5f))
        assertEquals(0, series.nearest(0.49f))
        assertEquals(1, series.activeIndex(start.plusDays(4)))
    }

    @Test
    fun ignoresInvalidAndOutOfRangeValuesAndKeepsTheLastEdit() {
        val samples = listOf(point(-1, 15.0), point(2, 72.0), point(2, 70.0), point(3, Double.NaN), point(7, 900.0))
        val series = TimelineSeries(samples, start, start.plusDays(6))
        assertEquals(listOf(point(2, 70.0)), series.samples)
        assertEquals(0, series.nearest(0.95f))
        assertEquals(1f / 3f, series.x(series.samples.single().date), 1e-6f)
        assertEquals(0.5f, series.y(70.0), 1e-6f)
    }

    @Test
    fun aSingleDayCentersTheOnlyPointAndLabel() {
        val series = TimelineSeries(listOf(point(0, 68.5)), start, start)
        assertEquals(0.5f, series.x(start), 0f)
        assertEquals(0.5f, series.y(68.5), 1e-6f)
        assertEquals(listOf(start), series.ticks(5))
    }

    @Test
    fun constantOrNearlyConstantSamplesKeepDistinctAxisLabels() {
        val rows = listOf(point(1, 75.01), point(2, 75.02), point(3, 75.01))
        val series = TimelineSeries(rows, start, start.plusDays(6))
        assertEquals(3, series.valueLabels.distinct().size)
        assertTrue(series.y(75.01) - series.y(75.02) < 0.02f)
        assertTrue(series.valueLabels.all { ',' in it })
        for (value in listOf(0.0, 0.1, 22.3, 100.0, 999.99)) {
            val flat = TimelineSeries(List(7) { point(it, value) }, start, start.plusDays(6))
            assertTrue(flat.y(value) in 0f..1f)
            assertEquals(3, flat.valueLabels.distinct().size)
            assertFalse(flat.valueLabels.any { it.startsWith('-') })
        }
    }

    @Test
    fun highAndLowValuesRemainInFrameAndScreenYIsInverted() {
        val series = TimelineSeries(listOf(point(0, 51.2), point(1, 84.3)), start, start.plusDays(6))
        assertTrue(series.y(84.3) in 0f..0.25f)
        assertTrue(series.y(51.2) in 0.75f..1f)
        assertEquals(0.5f, (series.y(84.3) + series.y(51.2)) / 2, 0.03f)
    }

    @Test
    fun weeklyTicksUseBrazilianWeekdaysAndLongerRangesKeepBothEnds() {
        val week = TimelineSeries(emptyList(), start, start.plusDays(6))
        assertEquals(listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom"), week.ticks(3).map { week.label(it) })
        assertEquals(listOf("S", "T", "Q", "Q", "S", "S", "D"), week.ticks(5).map { week.label(it, true) })
        for (days in listOf(30L, 90L, 365L, 1_000L, 10_000L)) {
            val end = start.plusDays(days - 1)
            val series = TimelineSeries(emptyList(), start, end)
            for (count in 3..5) {
                val ticks = series.ticks(count)
                assertEquals(start, ticks.first())
                assertEquals(end, ticks.last())
                assertEquals(count, ticks.distinct().size)
                assertEquals(count, ticks.map { series.label(it) }.distinct().size)
            }
        }
    }

    @Test
    fun emptyOrReversedIntervalsHaveNoSelectablePoint() {
        val series = TimelineSeries(listOf(point(0, 72.0)), start, start.minusDays(1))
        assertEquals(-1, series.nearest(0f))
        assertEquals(-1, series.activeIndex(null))
        assertTrue(series.samples.isEmpty())
        assertTrue(series.valueLabels.none { label -> label.any(Char::isDigit) })
    }

    @Test
    fun longHistoriesPreservePeaksAndExactSelectionWhenDrawingIsReduced() {
        val samples = List(10_001) { point(it, if (it == 442) 89.5 else if (it == 443) 55.0 else 70.0) }
        val series = TimelineSeries(samples, start, start.plusDays(10_000))
        val reduced = series.forDrawing(200)
        assertTrue(reduced.size <= 402)
        assertEquals(samples.first(), reduced.first())
        assertEquals(samples.last(), reduced.last())
        assertTrue(samples[442] in reduced && samples[443] in reduced)
        assertTrue(reduced.zipWithNext().all { (a, b) -> a.date < b.date })
        assertEquals(445, series.nearest(0.0445f))
    }

    @Test
    fun nearestAlwaysFindsTheClosestMeasuredDayForTheWholeGesture() {
        val rows = listOf(7, 24, 25, 26, 62, 81).map { point(it, 75.0) }
        val series = TimelineSeries(rows.reversed(), start, start.plusDays(89))
        var previous = 0
        for (pixel in 0..600) {
            val position = pixel / 600f
            val index = series.nearest(position)
            assertTrue(index >= previous)
            val nearestDistance = rows.minOf { abs(position - series.x(it.date)) }
            assertEquals(nearestDistance, abs(position - series.x(rows[index].date)), 1e-6f)
            previous = index
        }
    }
}
