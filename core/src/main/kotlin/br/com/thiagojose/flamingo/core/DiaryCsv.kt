package br.com.thiagojose.flamingo.core

import java.io.Reader
import java.io.Writer
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.TreeMap

/** Formato local do diário. Quem abre o arquivo escolhe UTF-8 e fecha o fluxo. */
object DiaryCsv {
    private const val HEADER = "Data;Peso (kg);Gordura (%);Músculo esquelético (kg);Água (kg);Massa magra (kg)"
    private const val MAX_RECORDS = 100_000
    private const val MAX_LINE_CHARS = 2_048
    private val firstDay = LocalDate.of(1900, 1, 1)

    // Uma medida importada pode ter mais casas decimais que uma entrada manual.
    private val decimal = Regex("""[0-9]{1,4}(?:,[0-9]{1,325})?""")

    fun write(records: List<Measurement>, writer: Writer) {
        val rows = TreeMap<LocalDate, Measurement>()
        // A exportação preserva o acervo mesmo se o relógio do telefone tiver voltado.
        val lastIsoDate = LocalDate.of(9999, 12, 31)
        for (record in records) rows.addValidated(record, lastIsoDate)

        writer.write("$HEADER\r\n")
        for (row in rows.values) {
            val values = listOf(row.weightKg, row.fatPercent, row.muscleKg, row.waterKg, row.leanKg)
            writer.write(row.date.toString())
            for (value in values) {
                writer.write(";")
                if (value != null) {
                    writer.write(value.toBigDecimal().stripTrailingZeros().toPlainString().replace('.', ','))
                }
            }
            writer.write("\r\n")
        }
    }

    fun read(reader: Reader, today: LocalDate = LocalDate.now()): List<Measurement> {
        val input = reader.buffered(1024)
        if (input.boundedLine()?.removePrefix("\uFEFF") != HEADER) invalid()
        val rows = TreeMap<LocalDate, Measurement>()
        while (true) {
            val line = input.boundedLine() ?: break
            val columns = line.split(';', limit = 7)
            if (columns.size != 6 || columns[0].length != 10) invalid()
            val date = try {
                LocalDate.parse(columns[0])
            } catch (_: DateTimeParseException) {
                invalid()
            }
            val row = Measurement(
                date = date,
                weightKg = parseValue(columns[1]),
                fatPercent = parseValue(columns[2]),
                muscleKg = parseValue(columns[3]),
                waterKg = parseValue(columns[4]),
                leanKg = parseValue(columns[5]),
            )
            rows.addValidated(row, today)
        }
        return rows.values.toList()
    }

    private fun TreeMap<LocalDate, Measurement>.addValidated(row: Measurement, lastDate: LocalDate) {
        if (size >= MAX_RECORDS || row.date !in firstDay..lastDate || containsKey(row.date)) invalid()
        if (row.isEmpty || row.invalidFields().isNotEmpty()) invalid()
        this[row.date] = row
    }

    private fun parseValue(text: String): Double? {
        if (text.isEmpty()) return null
        if (!decimal.matches(text)) invalid()
        val exact = text.replace(',', '.').toBigDecimal()
        val value = exact.toDouble()
        // Não aceite números que só passam pelos limites após perda de precisão.
        if (!value.isFinite() || value.toBigDecimal().compareTo(exact) != 0) invalid()
        return value
    }

    // readLine() pode alocar a linha inteira antes de permitir a checagem de tamanho.
    private fun Reader.boundedLine(): String? {
        val line = StringBuilder()
        while (true) {
            when (val char = read()) {
                -1 -> return if (line.isEmpty()) null else line.toString()
                '\n'.code -> return line.toString()
                '\r'.code -> {
                    if (read() != '\n'.code) invalid()
                    return line.toString()
                }
                else -> {
                    if (line.length >= MAX_LINE_CHARS) invalid()
                    line.append(char.toChar())
                }
            }
        }
    }

    private fun invalid(): Nothing = throw IllegalArgumentException("Arquivo de medidas inválido.")
}
