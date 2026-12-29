package br.com.thiagojose.flamingo.health

import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.Measurement
import java.io.Reader
import java.time.Clock
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

data class SamsungCsvResult(
    val measurements: List<Measurement>,
    val skipped: Int,
    val duplicates: Int,
    val invalidFields: Int,
)

/** Parses only the weight CSV. The caller owns the reader and handles file selection. */
object SamsungCsv {
    private val names = setOf("com.samsung.health.weight", "com.samsung.shealth.weight")
    private val number = Regex("""[0-9]{1,4}(?:[.,][0-9]{1,16})?""")
    private val columns = setOf(
        "start_time", "time_offset", "weight", "body_fat", "skeletal_muscle_mass",
        "total_body_water", "fat_free_mass",
    )

    fun parse(reader: Reader, clock: Clock = Clock.systemDefaultZone()): SamsungCsvResult {
        val rows = CsvRows(reader)
        val (indexes, width) = readHeader(rows)
        val today = LocalDate.now(clock)
        val days = sortedMapOf<LocalDate, Pair<Instant, Measurement>>()
        var skipped = 0
        var duplicates = 0
        var invalid = 0

        while (true) {
            val row = rows.next() ?: break
            // A stray decimal comma can otherwise shift every subsequent metric.
            if (row.size > width && row.subList(width, row.size).any(String::isNotBlank)) {
                skipped++
                continue
            }
            fun cell(name: String) = indexes[name]?.let(row::getOrNull)?.trim().orEmpty()

            val stamp = timestamp(cell("start_time"), cell("time_offset"), clock.zone)
            val date = stamp?.toLocalDate()
            val weight = decimal(cell("weight"))
            if (stamp == null || date == null || date !in FIRST_DATE..today ||
                weight == null || !Field.WEIGHT_KG.accepts(weight)
            ) {
                skipped++
                continue
            }

            fun metric(name: String): Double? {
                val raw = cell(name)
                if (raw.isEmpty() || raw.equals("null", ignoreCase = true)) return null
                val value = decimal(raw)
                if (value == null) invalid++
                // Some CSV exports encode an unmeasured component as zero.
                return value?.takeUnless { it == 0.0 }
            }

            val sample = Measurement(
                date = date,
                weightKg = weight,
                fatPercent = metric("body_fat"),
                // "muscle_mass" and "skeletal_muscle" are ratios, not masses in kg.
                muscleKg = metric("skeletal_muscle_mass"),
                // Samsung's water volume in L is approximated as kg at 1 kg/L.
                waterKg = metric("total_body_water"),
                leanKg = metric("fat_free_mass"),
            )
            val rejected = sample.invalidFields()
            invalid += rejected.size
            val existing = days[date]
            val instant = stamp.toInstant()
            if (existing != null) {
                duplicates++
                if (instant < existing.first) continue
            }
            days[date] = instant to sample.withoutInvalidComposition(rejected)
        }

        return SamsungCsvResult(days.values.map { it.second }, skipped, duplicates, invalid)
    }

    private fun readHeader(rows: CsvRows): Pair<Map<String, Int>, Int> {
        var row = requireNotNull(rows.next()) { "Arquivo vazio." }
        if (row.first().trim().lowercase() in names) {
            row = requireNotNull(rows.next()) { "Cabeçalho ausente." }
        }
        val indexes = mutableMapOf<String, Int>()
        row.forEachIndexed { index, heading ->
            val key = names.fold(heading.trim().lowercase()) { value, prefix ->
                value.removePrefix(prefix + ".")
            }
            if (key in columns) {
                require(indexes.put(key, index) == null) { "Coluna repetida no arquivo." }
            }
        }
        require("start_time" in indexes && "weight" in indexes) { "Selecione o CSV de peso do Samsung Health." }
        return indexes to (row.indexOfLast(String::isNotBlank) + 1)
    }

    private fun decimal(text: String): Double? {
        if (!number.matches(text)) return null
        return text.replace(',', '.').toDoubleOrNull()
    }

    private fun timestamp(raw: String, offset: String, fallback: ZoneId): ZonedDateTime? {
        if (raw.length !in 10..40 || offset.length > 16) return null
        return try {
            val millis = raw.toLongOrNull()
            when {
                millis != null && raw.length >= 12 -> Instant.ofEpochMilli(millis).atZone(parseZone(offset, fallback))
                raw.length == 10 -> LocalDate.parse(raw).atStartOfDay(parseZone(offset, fallback))
                else -> {
                    val iso = raw.replace(' ', 'T')
                    if (iso.endsWith("Z")) {
                        Instant.parse(iso).atZone(parseZone(offset, fallback))
                    } else if (iso.indexOfAny(charArrayOf('+', '-'), 10) != -1) {
                        OffsetDateTime.parse(iso).toZonedDateTime()
                    } else {
                        LocalDateTime.parse(iso).atZone(parseZone(offset, fallback))
                    }
                }
            }
        } catch (_: DateTimeException) {
            null
        }
    }

    private fun parseZone(raw: String, fallback: ZoneId): ZoneId {
        if (raw.isEmpty()) return fallback
        if (raw == "UTC" || raw == "GMT") return ZoneOffset.UTC
        if (raw == "0" || raw.length >= 6 && ':' !in raw && raw.toIntOrNull() != null) {
            val millis = raw.toInt()
            if (millis % 1_000 != 0) throw DateTimeException("Fuso inválido.")
            return ZoneOffset.ofTotalSeconds(millis / 1_000)
        }
        return ZoneOffset.of(raw.removePrefix("UTC").removePrefix("GMT"))
    }
}
