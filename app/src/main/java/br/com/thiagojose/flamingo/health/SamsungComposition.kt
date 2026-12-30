package br.com.thiagojose.flamingo.health

import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.Measurement
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.TreeMap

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

private class SamsungRevision(val modifiedAt: Instant, val measurement: Measurement)

internal suspend fun readSamsungDays(
    now: Instant,
    zone: ZoneId,
    load: suspend (String?) -> SamsungPage,
): List<Measurement> {
    val firstInstant = now.minus(READ_WINDOW)
    val today = now.atZone(zone).toLocalDate()
    val days = sortedMapOf<LocalDate, TreeMap<Instant, SamsungRevision>>()
    val visited = mutableSetOf<String>()
    var token: String? = null
    do {
        val page = load(token)
        for (point in page.points) {
            if (point.source != SAMSUNG_HEALTH_PACKAGE || point.time !in firstInstant..now) continue
            val date = point.time.atZone(point.offset ?: zone).toLocalDate()
            if (date !in FIRST_DATE..today) continue
            val reading = point.measurement(date) ?: continue
            // Uma correção do mesmo instante substitui a leitura inteira, inclusive campos removidos.
            val samples = days.getOrPut(date) { TreeMap() }
            val modified = point.updatedAt ?: point.time
            val previous = samples[point.time]
            if (previous == null || modified > previous.modifiedAt) {
                samples[point.time] = SamsungRevision(modified, reading)
            }
        }
        token = page.nextToken
        check(token == null || visited.add(token)) { "O Samsung Health repetiu uma página." }
    } while (token != null)
    return days.map { (date, samples) ->
        // Uma pesagem posterior pode vir sem a composição do relógio. As conversões de cada
        // medição já usaram seu próprio peso antes de selecionar o último valor de cada campo.
        val newestFirst = samples.descendingMap().values
        val weight = checkNotNull(newestFirst.first().measurement.weightKg)
        fun latestMass(field: (Measurement) -> Double?): Double? =
            newestFirst.firstNotNullOfOrNull { sample -> field(sample.measurement)?.takeIf { it <= weight } }

        Measurement(
            date = date,
            weightKg = weight,
            fatPercent = newestFirst.firstNotNullOfOrNull { it.measurement.fatPercent },
            muscleKg = latestMass(Measurement::muscleKg),
            waterKg = latestMass(Measurement::waterKg),
            leanKg = latestMass(Measurement::leanKg),
        )
    }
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
