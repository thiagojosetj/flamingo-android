package br.com.thiagojose.flamingo.core

import java.io.IOException
import java.io.Reader
import java.io.StringReader
import java.io.StringWriter
import java.time.LocalDate
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DiaryCsvTest {
    private val today = LocalDate.of(2024, 3, 1)
    private val header = "Data;Peso (kg);Gordura (%);Músculo esquelético (kg);Água (kg);Massa magra (kg)"
    private val partial = Measurement(today.minusDays(1), fatPercent = 0.0, waterKg = 41.01)
    private val complete = Measurement(today, 72.3456789, 17.5, 32.02, 41.5, 59.684321)

    private fun write(vararg rows: Measurement): String =
        StringWriter().also { DiaryCsv.write(rows.toList(), it) }.toString()

    private fun read(text: String): List<Measurement> = DiaryCsv.read(StringReader(text), today)

    private fun reject(text: String) {
        val error = assertThrows(IllegalArgumentException::class.java) { read(text) }
        assertEquals("Arquivo de medidas inválido.", error.message)
        assertNull(error.cause)
    }

    @Test
    fun exportsOnlyTheSixColumnsInAscendingOrderAndRetainsPrecision() {
        val csv = write(complete, partial)
        assertEquals(
            "$header\r\n" +
                "2024-02-29;;0;;41,01;\r\n" +
                "2024-03-01;72,3456789;17,5;32,02;41,5;59,684321\r\n",
            csv,
        )
        assertEquals(listOf(partial, complete), read(csv))
    }

    @Test
    fun supportsBomLfCrlfAndLastRowWithoutNewline() {
        val oldest = Measurement(LocalDate.of(1900, 1, 1), 70.0)
        val csv = "\uFEFF$header\n2024-02-29;;0;;41,01;\r\n1900-01-01;70;;;;"
        assertEquals(listOf(oldest, partial), read(csv))
        assertEquals(listOf(complete), read(write(complete).replace("\r\n", "\n")))
    }

    @Test
    fun headerOnlyIsAnEmptyDiaryButAnEmptyFileIsInvalid() {
        assertEquals("$header\r\n", write())
        assertTrue(read(header).isEmpty())
        assertTrue(read(write()).isEmpty())
        reject("")
        reject("\uFEFF")
    }

    @Test
    fun preservesPlainDecimalsEvenForVerySmallImportedValues() {
        val row = Measurement(today, 1000.0, 1e-12, Double.MIN_VALUE, 0.000001, 999.9999999999999)
        val csv = write(row)
        assertTrue(csv.substringAfter('\n').none { it == 'e' || it == 'E' })
        assertEquals(row, read(csv).single())
    }

    @Test
    fun twoYearsOfImportedMeasurementsRoundTripWithoutRounding() {
        val random = Random(47)
        val rows = List(730) { day ->
            val weight = random.nextDouble(60.0, 80.0)
            Measurement(
                date = today.minusDays(day.toLong()),
                weightKg = weight,
                fatPercent = random.nextDouble(0.0, 100.0),
                muscleKg = random.nextDouble(0.0, weight),
                waterKg = random.nextDouble(0.0, weight),
                leanKg = random.nextDouble(0.0, weight),
            )
        }
        val destination = StringWriter()
        DiaryCsv.write(rows, destination)
        assertEquals(rows.asReversed(), read(destination.toString()))
    }

    @Test
    fun rejectsUnknownLayoutsMalformedRowsAndDuplicateDays() {
        val first = write(partial)
        reject(first.replace("Água", "Altura"))
        reject(first.replace(';', ','))
        reject(first.replace("\r\n", "\r"))
        reject(first + "\n")
        reject(first + "2024-02-29;70;;;;")
        reject(first + "2024-03-01;;;;;")
        reject(first + "2024-03-01;70;;;")
        reject(first + "2024-03-01;70;;;;;")
        reject(first + "2024-03-01;70;;;;;perfil")
        reject(first + "\uFEFF2024-03-01;70;;;;")
    }

    @Test
    fun rejectsInvalidDatesAndPreservesNoParserCauseOrInputText() {
        for (date in listOf("1899-12-31", "2024-03-02", "2023-02-29", "29/02/2024", "2024-1-2", "privado")) {
            reject("$header\n$date;70;;;;")
        }
    }

    @Test
    fun rejectsInvalidFieldsIncludingMixedSeparatorsAndSpreadsheetExpressions() {
        for (weight in listOf(
            "9,99", "1001", "1.000", "72.50", "72,", ",50", "70,1,2", "+70", "70 kg", " 72",
            "7E1", "-70", "NaN", "Infinity", "=70+1", "@SUM(70)", "\"70\"", "1000,000000000000000001",
        )) {
            reject(write(partial) + "2024-03-01;$weight;;;;")
        }
        reject("$header\n2024-02-29;70;101;;;")
        reject("$header\n2024-02-29;70;;71;;")
        reject("$header\n2024-02-29;70;;;70,1;")
        reject("$header\n2024-02-29;70;;;;71")
        reject("$header\n2024-02-29;;;;1001;")
    }

    @Test
    fun validatesTheWholeDiaryBeforeWritingTheHeader() {
        val invalid = listOf(
            partial.copy(weightKg = 71.0),
            Measurement(today),
            complete.copy(weightKg = Double.NaN),
            complete.copy(waterKg = 100.0),
            complete.copy(date = LocalDate.of(1899, 12, 31)),
            complete.copy(date = LocalDate.of(10000, 1, 1)),
        )
        for (last in invalid) {
            val destination = StringWriter()
            val error = assertThrows(IllegalArgumentException::class.java) {
                DiaryCsv.write(listOf(partial, last), destination)
            }
            assertEquals("", destination.toString())
            assertEquals("Arquivo de medidas inválido.", error.message)
            assertNull(error.cause)
        }
    }

    @Test
    fun travelRetainsExistingDatesOnExportButDoesNotAllowFutureImports() {
        val date = LocalDate.now().plusDays(1)
        val recorded = complete.copy(date = date)
        val csv = write(recorded)
        assertThrows(IllegalArgumentException::class.java) { DiaryCsv.read(csv.reader(), date.minusDays(1)) }
        assertEquals(listOf(recorded), DiaryCsv.read(csv.reader(), date))
    }

    @Test
    fun stopsReadingAnEndlessLineBeforeAllocatingAnUnboundedString() {
        val prefix = "$header\n2024-03-01;"
        val source = object : Reader() {
            var consumed = 0
            override fun read(buffer: CharArray, offset: Int, length: Int): Int {
                check(consumed + length <= 4096) { "Reader exceeded the bounded read budget." }
                repeat(length) { buffer[offset + it] = prefix.getOrNull(consumed++) ?: '7' }
                return length
            }

            override fun close() = Unit
        }
        assertThrows(IllegalArgumentException::class.java) { DiaryCsv.read(source, today) }
        assertTrue(source.consumed <= 4096)
    }

    @Test
    fun boundsTheRecordCountEvenWhenEveryDateIsOtherwiseValid() {
        val first = LocalDate.of(1900, 1, 1)
        val text = buildString {
            appendLine(header)
            for (day in 0L..100_000L) append(first.plusDays(day)).append(";70;;;;\n")
        }
        val error = assertThrows(IllegalArgumentException::class.java) {
            DiaryCsv.read(StringReader(text), today = first.plusDays(100_000))
        }
        assertEquals("Arquivo de medidas inválido.", error.message)
    }

    @Test
    fun leavesStreamsOpenForTheCallerAndDistinguishesIoFailureFromInvalidContents() {
        val destination = object : StringWriter() {
            override fun close() = error("Caller owns the writer")
        }
        DiaryCsv.write(listOf(complete), destination)
        val source = object : StringReader(destination.toString()) {
            override fun close() = error("Caller owns the reader")
        }
        assertEquals(listOf(complete), DiaryCsv.read(source, today))
        val broken = object : Reader() {
            override fun read(buffer: CharArray, offset: Int, length: Int): Int = throw IOException()
            override fun close() = Unit
        }
        assertThrows(IOException::class.java) { DiaryCsv.read(broken, today) }
    }
}
