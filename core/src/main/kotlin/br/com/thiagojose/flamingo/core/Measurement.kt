package br.com.thiagojose.flamingo.core

import java.math.MathContext
import java.time.LocalDate

/** Registro consolidado do dia. Uma importação pode trazer só parte da composição. */
data class Measurement(
    val date: LocalDate,
    val weightKg: Double? = null,
    val fatPercent: Double? = null,
    val muscleKg: Double? = null,
    val waterKg: Double? = null,
    val leanKg: Double? = null,
) {
    val isEmpty: Boolean
        get() = weightKg == null && fatPercent == null && muscleKg == null && waterKg == null && leanKg == null

    internal val validWeightKg: Double?
        get() = weightKg?.takeIf(Field.WEIGHT_KG::accepts)

    val musclePercent: Double? get() = percentageOfWeight(muscleKg)
    val waterPercent: Double? get() = percentageOfWeight(waterKg)
    val leanPercent: Double? get() = percentageOfWeight(leanKg)

    val fatKg: Double?
        get() {
            val weight = validWeightKg ?: return null
            val percent = fatPercent?.takeIf(Field.FAT_PERCENT::accepts) ?: return null
            return (weight.toBigDecimal() * percent.toBigDecimal()).movePointLeft(2).toDouble()
        }

    /** Os componentes podem se sobrepor. Cada massa é checada separadamente. */
    fun invalidFields(): Set<Field> = buildSet {
        val weight = validWeightKg
        if (weightKg != null && weight == null) add(Field.WEIGHT_KG)
        if (fatPercent != null && !Field.FAT_PERCENT.accepts(fatPercent)) add(Field.FAT_PERCENT)

        fun checkMass(field: Field, kg: Double?) {
            if (kg != null && (!field.accepts(kg) || (weight != null && kg > weight))) add(field)
        }

        checkMass(Field.MUSCLE_KG, muscleKg)
        checkMass(Field.WATER_KG, waterKg)
        checkMass(Field.LEAN_KG, leanKg)
    }

    private fun percentageOfWeight(mass: Double?): Double? {
        val weight = validWeightKg ?: return null
        if (mass == null || mass !in 0.0..weight) return null
        return mass.toBigDecimal().movePointRight(2).divide(weight.toBigDecimal(), MathContext.DECIMAL128).toDouble()
    }

    override fun toString(): String = "Measurement(…)"
}

/** IMC em kg/m². A altura de entrada está em centímetros. */
fun bmi(weightKg: Double?, heightCm: Double?): Double? {
    if (weightKg == null || !Field.WEIGHT_KG.accepts(weightKg)) return null
    if (heightCm == null || !Field.HEIGHT_CM.accepts(heightCm)) return null
    val heightMeters = heightCm.toBigDecimal().movePointLeft(2)
    return weightKg.toBigDecimal().divide(heightMeters.pow(2), MathContext.DECIMAL128).toDouble()
}
