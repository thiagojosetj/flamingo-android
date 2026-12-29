package br.com.thiagojose.flamingo.ui.chart

import br.com.thiagojose.flamingo.core.number
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.round
import kotlin.math.roundToLong

data class Sample(val date: LocalDate, val value: Double) {
    override fun toString(): String = "Sample(…)"
}

private val weekdays = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
private val months = listOf("jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez")

/** Coordenadas normalizadas. Os dias sem registro conservam seu espaço no calendário. */
internal class TimelineSeries(source: List<Sample>, private val start: LocalDate, end: LocalDate) {
    val samples = source.asSequence()
        .filter { it.date in start..end && it.value.isFinite() }
        .associateBy { it.date }
        .values.sortedBy { it.date }
    private val span = (end.toEpochDay() - start.toEpochDay()).coerceAtLeast(0L)
    private val low = samples.minOfOrNull { it.value } ?: 0.0
    private val high = samples.maxOfOrNull { it.value } ?: 0.0
    private val increment = when {
        high - low < 4.0 -> 0.1
        high - low < 10.0 -> 0.5
        high - low < 40.0 -> 1.0
        high - low < 100.0 -> 5.0
        else -> 10.0
    }
    private val center = round((high + low) / (2 * increment)) * increment
    private val padding = max(0.04, (high - low) * 0.06)
    private val step = max(0.5, ceil((max(high - center, center - low) + padding) / increment) * increment)
    private val bottom = if (low >= 0) max(0.0, center - step) else center - step
    val valueLabels = List(3) { index ->
        if (samples.isEmpty()) "—" else number(bottom + step * (2 - index))
    }

    fun x(date: LocalDate): Float {
        if (span == 0L) return 0.5f
        return (date.toEpochDay() - start.toEpochDay()).toFloat() / span
    }

    fun y(value: Double): Float = (1.0 - (value - bottom) / (2 * step)).toFloat().coerceIn(0f, 1f)

    fun activeIndex(selected: LocalDate?): Int {
        if (selected == null) return samples.lastIndex
        return samples.binarySearchBy(selected) { it.date }.takeIf { it >= 0 } ?: samples.lastIndex
    }

    fun nearest(fraction: Float): Int {
        if (samples.isEmpty()) return -1
        val index = samples.binarySearch { x(it.date).compareTo(fraction) }
        if (index >= 0) return index
        val right = -index - 1
        if (right == 0) return 0
        if (right == samples.size) return samples.lastIndex
        val halfway = (x(samples[right - 1].date) + x(samples[right].date)) / 2
        return if (fraction < halfway) right - 1 else right
    }

    fun ticks(limit: Int): List<LocalDate> {
        if (span < 7) return (0L..span).map(start::plusDays)
        val count = limit.coerceIn(3, 5)
        return List(count) { start.plusDays((span.toDouble() * it / (count - 1)).roundToLong()) }
    }

    fun label(date: LocalDate, compact: Boolean = false): String {
        val month = months[date.monthValue - 1]
        return when {
            span < 7 -> weekdays[date.dayOfWeek.value - 1].let { if (compact) it.take(1) else it }
            span < 154 && compact -> "${date.dayOfMonth}/${date.monthValue}"
            span < 154 -> "${date.dayOfMonth} $month"
            span >= 1464 -> date.year.toString()
            compact -> "${date.monthValue}/${date.year.toString().takeLast(2)}"
            else -> "$month ${date.year.toString().takeLast(2)}"
        }
    }

    /** Limita o desenho de históricos extensos a dois extremos por pixel, sem reduzir a seleção. */
    fun forDrawing(pixels: Int): List<Sample> {
        val width = pixels.coerceAtLeast(1)
        if (samples.size <= width * 2) return samples
        fun column(index: Int) = (x(samples[index].date) * width).toInt().coerceAtMost(width - 1)
        return buildList {
            add(samples.first())
            var index = 1
            while (index < samples.lastIndex) {
                val bucket = column(index)
                var minimum = index
                var maximum = index
                while (index < samples.lastIndex && column(index) == bucket) {
                    if (samples[index].value < samples[minimum].value) minimum = index
                    if (samples[index].value > samples[maximum].value) maximum = index
                    index++
                }
                add(samples[minOf(minimum, maximum)])
                if (minimum != maximum) add(samples[maxOf(minimum, maximum)])
            }
            add(samples.last())
        }
    }
}
