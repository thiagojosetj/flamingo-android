package br.com.thiagojose.flamingo.core

import java.math.MathContext
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class WindowStats(
    val averageKg: Double?,
    val count: Int,
    val changeKg: Double?,
) {
    override fun toString(): String = "WindowStats(…)"
}

data class Summary(
    val latest: Measurement?,
    val previous: Measurement?,
    val yesterday: Measurement?,
    val deltaKg: Double?,
    val yesterdayDeltaKg: Double?,
    val daysSincePrevious: Long?,
    val bmi: Double?,
    val week: WindowStats,
    val month: WindowStats,
) {
    override fun toString(): String = "Summary(…)"
}

/**
 * Cada data local conta uma vez. A camada de dados resolve a origem das medições.
 * Se a lista ainda tiver edições repetidas, usa-se o último peso válido de cada dia.
 */
fun summarize(records: List<Measurement>, today: LocalDate, heightCm: Double? = null): Summary {
    val weights = records.asSequence()
        .filter { it.date <= today && it.validWeightKg != null }
        .associateBy { it.date }
        .values.sortedBy { it.date }
    val latest = weights.lastOrNull()
    val previous = weights.getOrNull(weights.lastIndex - 1)
    val yesterday = weights.lastOrNull { ChronoUnit.DAYS.between(it.date, today) == 1L }

    return Summary(
        latest = latest,
        previous = previous,
        yesterday = yesterday,
        deltaKg = difference(latest, previous),
        yesterdayDeltaKg = difference(latest?.takeIf { it.date == today }, yesterday),
        daysSincePrevious = if (previous != null && latest != null) {
            ChronoUnit.DAYS.between(previous.date, latest.date)
        } else {
            null
        },
        bmi = bmi(latest?.weightKg, heightCm),
        week = weights.windowEndingOn(today, 7),
        month = weights.windowEndingOn(today, 30),
    )
}

private fun List<Measurement>.windowEndingOn(today: LocalDate, length: Int): WindowStats {
    val readings = takeLastWhile { ChronoUnit.DAYS.between(it.date, today) < length }
    if (readings.isEmpty()) return WindowStats(averageKg = null, count = 0, changeKg = null)
    val sum = readings.sumOf { checkNotNull(it.weightKg).toBigDecimal() }
    return WindowStats(
        averageKg = sum.divide(readings.size.toBigDecimal(), MathContext.DECIMAL128).toDouble(),
        count = readings.size,
        changeKg = if (readings.size >= 2) difference(readings.last(), readings.first()) else null,
    )
}

// Preserva diferenças como 73,05 − 73,00 = 0,05 até o arredondamento da interface.
private fun difference(newer: Measurement?, older: Measurement?): Double? {
    val end = newer?.weightKg ?: return null
    val start = older?.weightKg ?: return null
    return (end.toBigDecimal() - start.toBigDecimal()).toDouble()
}
