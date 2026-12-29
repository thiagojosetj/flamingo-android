package br.com.thiagojose.flamingo.health

import br.com.thiagojose.flamingo.core.Field
import java.text.Normalizer
import java.time.LocalDate
import java.time.Month

internal class CompositionRead(
    val values: Map<Field, Double> = emptyMap(),
    val ambiguous: Set<Field> = emptySet(),
    val waterInLitres: Boolean = false,
    private val numericDates: Set<String> = emptySet(),
) {
    /** Never change the day. Slash dates default to Brazil unless clearly month/day/year. */
    fun matchesDay(day: LocalDate): Boolean = numericDates.all { raw ->
        if ('-' in raw) return@all raw == day.toString()
        val parts = raw.split('/').map(String::toInt)
        val (first, second) = parts
        val monthFirst = second > 12
        (parts.size == 2 || day.year == parts[2]) && day.monthValue == (if (monthFirst) first else second) &&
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
private val history = Regex("""^(historico|tendencias?|variacao|variacoes|anterior|anteriores|history|trends?|changes?|variations?|previous)\b""")
private val comparison = Regex("""^(metas?|objetivos?|diferencas?|comparacao|comparacoes|goals?|targets?|differences?|comparisons?)\b""")
private val quantity = Regex("""[0-9] *(?:kg|%|l)""")
private val fullDate = Regex("""(?<![0-9])(?:[0-9]{4}-[0-9]{2}-[0-9]{2}|[0-9]{1,2}/[0-9]{1,2}/[0-9]{4})(?![0-9])""")
// Rows are already lowercased and accent-free, including "março".
private val portugueseMonths = buildMap {
    listOf(
        "janeiro", "fevereiro", "marco", "abril", "maio", "junho",
        "julho", "agosto", "setembro", "outubro", "novembro", "dezembro",
    ).forEachIndexed { index, name ->
        put(name, index + 1)
        put(name.take(3), index + 1)
    }
}
private const val NAMED_DAY = """([0-9]{1,2}) (?:de )?([a-z]{3,9})\.?"""
private const val WEEKDAY = """(?:(?:segunda|terca|quarta|quinta|sexta)(?:[- ]feira)?|sabado|domingo|(?:seg|ter|qua|qui|sex|sab|dom)\.?),?"""
private const val CLOCK = """(?:[01]?[0-9]|2[0-3]):[0-5][0-9](?::[0-5][0-9])?(?: [ap]m)?"""
private val namedDate = Regex("""(?<![0-9a-z.,/])$NAMED_DAY,? (?:de )?([0-9]{4})(?![0-9a-z])""")
private val shortDate = Regex(
    """(?:(?:data|date) *:? *)?(?:([0-9]{1,2}/[0-9]{1,2})|(?:$WEEKDAY )?($NAMED_DAY))""" +
        """(?:,? (?:(?:as|at) )?$CLOCK)?""",
)
private val dateContext = Regex("""composicao corporal|body composition|hoje|ontem|today|yesterday|.*(?:kg|%| l)\)?""")
private val namedDateContext = Regex("""$CLOCK|$WEEKDAY""")
private val nextLabel = Regex("""[;|•]|(?<=kg|%| l) (?=(?:${labels.keys.joinToString("|")})\b)""")
private const val NUMBER = """[0-9]{1,4}(?:[.,][0-9]{1,2})?"""
private val unsignedValue = Regex("""$NUMBER *(kg|%|l)?""")
private val measure = Regex(
    """([a-z -]{2,48}?) *:? *($NUMBER) *(kg|%|l)""" +
        """(?: *(?:\([+−-]|[↑↓▲▼△▽↗↘+−]) *$NUMBER *(?:kg|%|l)?\)?)?""" +
        """(?: *$NUMBER *(kg|%|l))?""",
)

/** OCR can drop the arrow and place a change before or after the actual result. */
private fun nextUnsignedUnit(rows: List<String>, index: Int): String? {
    val next = rows.getOrNull(index) ?: return null
    val match = unsignedValue.matchEntire(next) ?: return null
    return match.groups[1]?.value ?: rows.getOrNull(index + 1)
}

/** A short date needs its own heading. Avoid reading fragments of ratios, scores and BMI as dates. */
private fun shortHeading(line: String, previous: String?): String? {
    val (numeric, named, number, name) = shortDate.matchEntire(line)?.destructured ?: return null
    val raw = if (named.isEmpty()) numeric else "$number/${portugueseMonths[name] ?: return null}"
    val (first, second) = raw.split('/').map(String::toInt)
    val day = if (second > 12) second else first
    val month = if (second > 12) first else second
    if (month !in 1..12 || day !in 1..Month.of(month).maxLength()) return null
    if (line == numeric || line == named) {
        if (named.isEmpty() && raw.length < 5 && day <= 12) return null // "1/2" needs a date label or time.
        if (previous != null && !dateContext.matches(previous)) {
            // A clock or weekday above the heading is only enough when the month is spelled out.
            if (named.isEmpty() || !namedDateContext.matches(previous)) return null
        }
    }
    return raw
}

/** Only named measures with explicit units, never an isolated change or an inferred mass. */
internal fun readCompositionText(text: String): CompositionRead {
    if (text.length > MAX_COMPOSITION_TEXT) return CompositionRead()
    val rows = Normalizer.normalize(text, Normalizer.Form.NFKD).lowercase().replace(accents, "")
        .lineSequence()
        .flatMap { it.trim().replace(whitespace, " ").splitToSequence(nextLabel) }
        .map(String::trim)
        .filter(String::isNotEmpty)
        .takeWhile { line ->
            // A goal on one line ("Meta de peso 70 kg") is not a section heading.
            !history.containsMatchIn(line) && (!comparison.containsMatchIn(line) || quantity.containsMatchIn(line))
        }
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
                val (name, raw, unit, secondUnit) = match.destructured
                val field = labels[name] ?: break
                if (unit == "l" && field != Field.WATER_KG) break
                if ((unit == "%") != (field == Field.FAT_PERCENT)) break
                if (unit == secondUnit || unit == nextUnsignedUnit(rows, index + extra)) {
                    ambiguous.add(field)
                    index += extra
                    break
                }
                if (secondUnit.isNotEmpty()) break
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
    val dates = buildSet {
        rows.forEachIndexed { position, line ->
            fullDate.findAll(line).forEach { add(it.value) }
            for (match in namedDate.findAll(line)) {
                val (day, name, year) = match.destructured
                val month = portugueseMonths[name] ?: continue
                add("$day/$month/$year")
            }
            shortHeading(line, rows.getOrNull(position - 1))?.let(::add)
        }
    }
    return CompositionRead(values - ambiguous, ambiguous, litres && Field.WATER_KG !in ambiguous, dates)
}
