package br.com.thiagojose.flamingo.core

import java.math.RoundingMode

/** Limites de entrada do aplicativo, sem classificação clínica. */
enum class Field(private val min: Int, private val max: Int, unit: String) {
    HEIGHT_CM(50, 300, "cm"),
    WEIGHT_KG(10, 1000, "kg"),
    FAT_PERCENT(0, 100, "%"),
    MUSCLE_KG(0, 1000, "kg"),
    WATER_KG(0, 1000, "kg"),
    LEAN_KG(0, 1000, "kg");

    val hint: String = "De $min a $max $unit"

    /** Preserva a precisão de medidas importadas. */
    fun accepts(value: Double): Boolean = value.isFinite() && value >= min && value <= max

    fun parse(raw: String): Double? = parseNumber(raw)?.takeIf(::accepts)
}

private val inputPattern = Regex("""[0-9]{1,4}(?:[.,][0-9]{1,2})?""")

/** Entrada digitada, sem sinal, expoente ou agrupamento de milhares. */
fun parseNumber(raw: String): Double? = raw.trim()
    .takeIf(inputPattern::matches)
    ?.replace(',', '.')
    ?.toDoubleOrNull()

fun number(value: Double, decimals: Int = 1): String = format(value, decimals, signed = false)

fun signedNumber(value: Double, decimals: Int = 1): String = format(value, decimals, signed = true)

private fun format(value: Double, decimals: Int, signed: Boolean): String {
    if (!value.isFinite()) return "—"
    val rounded = value.toBigDecimal().setScale(decimals, RoundingMode.HALF_UP)
    val prefix = if (signed && rounded.signum() > 0) "+" else ""
    return prefix + rounded.toPlainString().replace('.', ',')
}
