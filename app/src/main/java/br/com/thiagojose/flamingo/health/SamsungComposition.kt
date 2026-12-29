package br.com.thiagojose.flamingo.health

import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.Measurement
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** Uma leitura indivisível de BODY_COMPOSITION. Não guardamos identificadores do aparelho. */
internal class SamsungComposition(
    val time: Instant,
    val offset: ZoneOffset?,
    val source: String?,
    val weightKg: Float?,
    val fatPercent: Float? = null,
    val fatKg: Float? = null,
    val skeletalKg: Float? = null,
    val skeletalPercent: Float? = null,
    val totalWaterLitres: Float? = null,
    val leanKg: Float? = null,
    val updatedAt: Instant? = null,
)

internal class SamsungPage(val points: List<SamsungComposition>, val nextToken: String? = null)

internal suspend fun readSamsungDays(
    now: Instant,
    zone: ZoneId,
    load: suspend (String?) -> SamsungPage,
): List<Measurement> {
    val firstInstant = now.minus(READ_WINDOW)
    val today = now.atZone(zone).toLocalDate()
    val days = sortedMapOf<LocalDate, Pair<SamsungComposition, Measurement>>()
    val byEvent = compareBy(SamsungComposition::time, { it.updatedAt ?: it.time })
    val visited = mutableSetOf<String>()
    var token: String? = null
    do {
        val page = load(token)
        for (point in page.points) {
            if (point.source != SAMSUNG_HEALTH_PACKAGE || point.time !in firstInstant..now) continue
            val date = point.time.atZone(point.offset ?: zone).toLocalDate()
            if (date !in FIRST_DATE..today) continue
            val previous = days[date]?.first
            if (previous != null && byEvent.compare(point, previous) <= 0) continue
            val reading = point.measurement(date) ?: continue
            days[date] = point to reading
        }
        token = page.nextToken
        check(token == null || visited.add(token)) { "O Samsung Health repetiu uma página." }
    } while (token != null)
    return days.values.map { it.second }
}

// Mesma aproximação usada para total_body_water em litros no CSV da Samsung.
private const val WATER_KG_PER_LITRE = 1.0

private fun SamsungComposition.measurement(date: LocalDate): Measurement? {
    // Preserve os decimais informados pelo SDK sem introduzir o erro de Float.toDouble().
    fun Float?.amount() = this?.takeIf { it in 2f..500f }?.toString()?.toDouble()
    fun Float?.percent() = this?.takeIf { it in 0f..100f }?.toString()?.toDouble()
    val weight = weightKg.amount()?.takeIf(Field.WEIGHT_KG::accepts) ?: return null
    return Measurement(
        date = date,
        weightKg = weight,
        fatPercent = fatPercent.percent() ?: fatKg.amount()?.let { it * 100 / weight },
        muscleKg = skeletalKg.amount() ?: skeletalPercent.percent()?.let { it * weight / 100 },
        waterKg = totalWaterLitres.amount()?.times(WATER_KG_PER_LITRE),
        leanKg = leanKg.amount(),
    ).withoutInvalidComposition()
}
