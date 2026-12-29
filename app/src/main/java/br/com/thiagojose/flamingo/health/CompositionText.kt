package br.com.thiagojose.flamingo.health

import br.com.thiagojose.flamingo.core.Field
import java.text.Normalizer
import java.time.LocalDate

internal class CompositionRead(
    val values: Map<Field, Double> = emptyMap(),
    val ambiguous: Set<Field> = emptySet(),
    val waterInLitres: Boolean = false,
    private val numericDates: Set<String> = emptySet(),
) {
    /** Never change the day. Slash dates default to Brazil unless clearly month/day/year. */
    fun matchesDay(day: LocalDate): Boolean = numericDates.all { raw ->
        if ('-' in raw) return@all raw == day.toString()
        val (first, second, year) = raw.split('/').map(String::toInt)
        val monthFirst = second > 12
        day.year == year && day.monthValue == (if (monthFirst) first else second) &&
            day.dayOfMonth == (if (monthFirst) second else first)
    }
}

internal const val MAX_COMPOSITION_TEXT = 8_192

private val labels = mapOf(
    Field.WEIGHT_KG to listOf("peso", "peso corporal", "weight", "body weight"),
    Field.FAT_PERCENT to listOf(
        "gordura corporal", "percentual de gordura corporal", "porcentagem de gordura corporal",
        "body fat", "body fat percentage", "percent body fat",
    ),
    Field.MUSCLE_KG to listOf(
        "musculo esqueletico", "musculos esqueleticos", "massa muscular esqueletica",
        "massa de musculo esqueletico", "skeletal muscle", "skeletal muscle mass",
    ),
    Field.WATER_KG to listOf(
        "agua corporal", "agua corporal total", "total de agua corporal", "body water", "total body water",
    ),
    Field.LEAN_KG to listOf("massa magra", "massa livre de gordura", "lean body mass", "lean mass", "fat-free mass"),
).flatMap { (field, names) -> names.map { it to field } }.toMap()

private val accents = Regex("""\p{M}+""")
private val whitespace = Regex("""[\s\p{Z}]+""")
private val history = Regex("""^(historico|tendencias|variacao|anterior|history|trends|changes?|previous)\b""")
private val fullDate = Regex("""(?<![0-9])(?:[0-9]{4}-[0-9]{2}-[0-9]{2}|[0-9]{1,2}/[0-9]{1,2}/[0-9]{4})(?![0-9])""")
private val nextLabel = Regex("""[;|•]|(?<=kg|%| l) (?=(?:${labels.keys.joinToString("|")})\b)""")
private const val NUMBER = """[0-9]{1,4}(?:[.,][0-9]{1,2})?"""
private val measure = Regex(
    """([a-z -]{2,48}?) *:? *($NUMBER) *(kg|%|l)""" +
        """(?: *(?:\([+−-]|[↑↓▲▼△▽↗↘+−]) *$NUMBER *(?:kg|%|l)?\)?)?""",
)

/** Only named measures with explicit units, never an isolated change or an inferred mass. */
internal fun readCompositionText(text: String): CompositionRead {
    if (text.length > MAX_COMPOSITION_TEXT) return CompositionRead()
    val rows = Normalizer.normalize(text, Normalizer.Form.NFKD).lowercase().replace(accents, "")
        .lineSequence()
        .flatMap { it.trim().replace(whitespace, " ").splitToSequence(nextLabel) }
        .map(String::trim)
        .filter(String::isNotEmpty)
        .takeWhile { !history.containsMatchIn(it) }
        .toList()
    val values = mutableMapOf<Field, Double>()
    val ambiguous = mutableSetOf<Field>()
    var litres = false
    var index = 0
    while (index < rows.size) {
        // A selection can put parts of the label, the number and its unit on separate lines.
        var line = rows[index++]
        for (extra in 0..3) {
            val match = measure.matchEntire(line)
            if (match != null) {
                val (name, raw, unit) = match.destructured
                val field = labels[name] ?: break
                if (unit == "l" && field != Field.WATER_KG) break
                if ((unit == "%") != (field == Field.FAT_PERCENT)) break
                val value = field.parse(raw)?.takeIf { it > 0 } ?: break
                if (unit == "l") litres = true
                if (values.put(field, value)?.let { it != value } == true) ambiguous.add(field)
                index += extra
                break
            }
            val next = rows.getOrNull(index + extra) ?: break
            if (line.length + next.length > 100) break
            line += " $next"
        }
    }
    val dates = rows.asSequence().flatMap { fullDate.findAll(it) }.map { it.value }.toSet()
    return CompositionRead(values - ambiguous, ambiguous, litres && Field.WATER_KG !in ambiguous, dates)
}
