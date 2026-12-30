package br.com.thiagojose.flamingo.health

import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.Measurement
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

internal const val SAMSUNG_HEALTH_PACKAGE = "com.sec.android.app.shealth"
internal val READ_WINDOW: Duration = Duration.ofDays(30)
internal val FIRST_DATE: LocalDate = LocalDate.of(1900, 1, 1)

internal class HealthPoint(
    val field: Field,
    val value: Double,
    val time: Instant,
    val zoneOffset: ZoneOffset?,
    val origin: String,
    val modifiedAt: Instant,
)

internal data class HealthPage(val points: List<HealthPoint>, val nextToken: String? = null)

internal suspend fun readAuthorizedHealthDays(
    granted: suspend () -> Set<Field>,
    now: Instant,
    zone: ZoneId,
    load: suspend (Field, String?) -> HealthPage,
): HealthResult {
    // Fixe o escopo inicial mesmo se o provedor reutilizar um conjunto mutável.
    val allowed = granted().toSet()
    if (allowed.isEmpty()) throw SecurityException("Acesso ao Health Connect revogado.")
    val records = readHealthDays(allowed, now, zone, load)
    // O Health Connect pode aceitar a última página depois da revogação de outro indicador.
    if (!granted().containsAll(allowed)) throw SecurityException("Acesso ao Health Connect revogado.")
    return HealthResult(records, allowed)
}

/**
 * Health Connect stores each indicator separately. Keep the latest reading of
 * each kind per local day, even when the device has changed time zones since.
 * Pages are staged in memory so a failed read cannot yield a partial import.
 */
internal suspend fun readHealthDays(
    allowed: Set<Field>,
    now: Instant,
    zone: ZoneId,
    load: suspend (Field, String?) -> HealthPage,
): List<Measurement> {
    val firstInstant = now.minus(READ_WINDOW)
    val today = now.atZone(zone).toLocalDate()
    val days = sortedMapOf<LocalDate, MutableMap<Field, HealthPoint>>()
    val byEvent = compareBy(HealthPoint::time, HealthPoint::modifiedAt)
    for (field in allowed) {
        val visited = mutableSetOf<String>()
        var token: String? = null
        do {
            val page = load(field, token)
            for (point in page.points) {
                if (point.origin != SAMSUNG_HEALTH_PACKAGE || point.field != field) continue
                if (point.time !in firstInstant..now || !field.accepts(point.value)) continue
                val date = point.time.atZone(point.zoneOffset ?: zone).toLocalDate()
                if (date !in FIRST_DATE..today) continue
                val values = days.getOrPut(date) { mutableMapOf() }
                val previous = values[field]
                if (previous == null || byEvent.compare(point, previous) > 0) values[field] = point
            }
            token = page.nextToken
            check(token == null || visited.add(token)) { "Health Connect repetiu uma página." }
        } while (token != null)
    }
    return days.mapNotNull { (date, values) ->
        Measurement(
            date = date,
            weightKg = values[Field.WEIGHT_KG]?.value,
            fatPercent = values[Field.FAT_PERCENT]?.value,
            waterKg = values[Field.WATER_KG]?.value,
            leanKg = values[Field.LEAN_KG]?.value,
        ).withoutInvalidComposition().takeUnless { it.isEmpty }
    }
}

/** A component can exceed the weight even when both are individually valid. */
internal fun Measurement.withoutInvalidComposition(
    invalid: Set<Field> = invalidFields(),
): Measurement = copy(
    fatPercent = fatPercent.takeUnless { Field.FAT_PERCENT in invalid },
    muscleKg = muscleKg.takeUnless { Field.MUSCLE_KG in invalid },
    waterKg = waterKg.takeUnless { Field.WATER_KG in invalid },
    leanKg = leanKg.takeUnless { Field.LEAN_KG in invalid },
)
