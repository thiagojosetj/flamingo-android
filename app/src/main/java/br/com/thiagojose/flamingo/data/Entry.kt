package br.com.thiagojose.flamingo.data

import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.Measurement
import java.time.LocalDate

/** As variantes automáticas respeitam exclusões e gravam a mesma origem que a leitura confirmada. */
enum class Origin(internal val automaticSource: Origin? = null) {
    MANUAL,
    /** Código histórico da sincronização via Health Connect. */
    SAMSUNG,
    SAMSUNG_CSV,
    BACKUP,
    SAMSUNG_AUTO(SAMSUNG),
    SAMSUNG_DIRECT,
    SAMSUNG_DIRECT_AUTO(SAMSUNG_DIRECT),
}

data class Entry(
    val measurement: Measurement,
    val origins: Map<Field, Origin>,
) {
    init {
        require(!measurement.isEmpty && measurement.invalidFields().isEmpty()) { "Confira os valores da medição." }
        require(measurement.values().keys == origins.keys) { "Confira a origem de cada campo preenchido." }
    }

    override fun toString(): String = "Entry(…)"
}

data class ImportReport(
    val inserted: Int,
    val updated: Int,
    val unchanged: Int,
    val rejected: Int,
)

internal fun Measurement.values(): Map<Field, Double> = buildMap {
    weightKg?.let { put(Field.WEIGHT_KG, it) }
    fatPercent?.let { put(Field.FAT_PERCENT, it) }
    muscleKg?.let { put(Field.MUSCLE_KG, it) }
    waterKg?.let { put(Field.WATER_KG, it) }
    leanKg?.let { put(Field.LEAN_KG, it) }
}

internal fun measurementOn(date: LocalDate, values: Map<Field, Double>) = Measurement(
    date = date,
    weightKg = values[Field.WEIGHT_KG],
    fatPercent = values[Field.FAT_PERCENT],
    muscleKg = values[Field.MUSCLE_KG],
    waterKg = values[Field.WATER_KG],
    leanKg = values[Field.LEAN_KG],
)
