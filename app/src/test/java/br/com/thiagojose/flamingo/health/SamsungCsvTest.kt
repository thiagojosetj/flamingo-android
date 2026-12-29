package br.com.thiagojose.flamingo.health

import br.com.thiagojose.flamingo.core.Measurement
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SamsungCsvTest {
    private val today = LocalDate.of(2026, 9, 10)
    private val clock = Clock.fixed(Instant.parse("2026-09-10T15:00:00Z"), ZoneId.of("America/Sao_Paulo"))

    @Test
    fun readsSamsungMetadataAndQuotedFieldsWithoutStoringPrivateColumns() {
        val data = "\uFEFFcom.samsung.health.weight,53010,1\r\n" +
            "body_fat,skeletal_muscle_mass,weight,start_time,comment,total_body_water,fat_free_mass,\r\n" +
            "21.5,29.3,73.2,2026-09-10 06:58:20.316,\"comentário, \"\"aspas\"\"\r\n" +
            "e outra linha\",43.3,57.5,\r\n"
        val result = parse(data)
        assertEquals(
            listOf(Measurement(today, 73.2, fatPercent = 21.5, muscleKg = 29.3, waterKg = 43.3, leanKg = 57.5)),
            result.measurements,
        )
        assertEquals(0, result.skipped + result.duplicates + result.invalidFields)
    }

    @Test
    fun ignoresMusclePercentagesInsteadOfMislabelingThemAsKilograms() {
        val result = parse(
            """
            weight,start_time,muscle_mass,skeletal_muscle,total_body_water,fat_free_mass,body_fat
            80,2026-09-10,40,15,0,60,0
            """,
        )
        assertEquals(listOf(Measurement(today, weightKg = 80.0, leanKg = 60.0)), result.measurements)
        assertEquals(0, result.invalidFields)
    }

    @Test
    fun supportsNamespacedHeadersSemicolonsAndDecimalCommas() {
        val result = parse(
            """
            com.samsung.health.weight.start_time;com.samsung.health.weight.weight;body_fat
            2026-09-10T06:45:30;74,9;22,4
            """,
        )
        assertEquals(listOf(Measurement(today, 74.9, 22.4)), result.measurements)
    }

    @Test
    fun eventTimeWinsOverFileOrderAndEarlierColumnsAreNotReused() {
        val result = parse(
            """
            start_time,weight,body_fat
            2026-09-10 08:00:00,73.2,
            2026-09-10 07:00:00,72.8,21.5
            2026-09-09 07:00:00,"73,7",21
            """,
        )
        assertEquals(
            listOf(Measurement(today.minusDays(1), 73.7, 21.0), Measurement(today, 73.2)),
            result.measurements,
        )
        assertEquals(1, result.duplicates)
    }

    @Test
    fun usesEventOffsetForEpochMillisecondsButPreservesLocalCalendarDates() {
        val epoch = Instant.parse("2026-09-10T02:41:00Z").toEpochMilli()
        val result = parse(
            """
            time_offset,start_time,weight
            UTC-0300,$epoch,61
            UTC-0300,2026-09-10 00:15:00.000,62
            """,
        )
        assertEquals(
            listOf(Measurement(today.minusDays(1), 61.0), Measurement(today, 62.0)),
            result.measurements,
        )
    }

    @Test
    fun invalidRowsAndMetricsAreCountedWithoutLosingValidData() {
        val result = parse(
            """
            start_time,weight,skeletal_muscle_mass,body_fat,total_body_water,fat_free_mass
            2026-02-30,70,28,20,40,56
            2026-09-11,70,28,20,40,56
            1899-12-31,70,28,20,40,56
            2026-09-08,NaN,28,20,40,56
            2026-09-10,70,80,-10,Infinity,56
            2026-09-09,,32,20,40,56
            """,
        )
        assertEquals(listOf(Measurement(today, 70.0, leanKg = 56.0)), result.measurements)
        assertEquals(5, result.skipped)
        assertEquals(3, result.invalidFields)
    }

    @Test
    fun extraValuesDoNotTurnAnUnquotedDecimalFractionIntoAnotherMetric() {
        val result = parse(
            """
            start_time,weight,body_fat,
            2026-09-09,74,5,20,1,
            2026-09-10,74.5,20.1,
            """,
        )
        assertEquals(listOf(Measurement(today, 74.5, 20.1)), result.measurements)
        assertEquals(1, result.skipped)
    }

    @Test
    fun honorsOffsetOnUtcTimestampsAndRejectsAmbiguousNumericDates() {
        val result = parse(
            """
            start_time,time_offset,weight
            2026-09-10T01:30:00Z,UTC-0300,74
            1757458800,UTC-0300,72
            2026-09-10 06:37:50,-10800000,73
            """,
        )
        assertEquals(
            listOf(Measurement(today.minusDays(1), 74.0), Measurement(today, 73.0)),
            result.measurements,
        )
        assertEquals(1, result.skipped)
    }

    @Test
    fun invalidFilesFailBeforeAnythingCanBeSaved() {
        listOf(
            "",
            "com.samsung.health.sleep,1\nstart_time,weight\n2026-09-10,70",
            "date,weight\n2026-09-10,70",
            "start_time,weight,weight\n2026-09-10,70,80",
            "start_time,weight\n2026-09-10,70\n2026-09-09,\"68",
            "start_time,weight\n2026-09-10,\"70\"2",
            "start_time,weight,comment\n2026-09-10,70," + "a".repeat(100_000),
        ).forEach {
            assertThrows(IllegalArgumentException::class.java) { parse(it) }
        }
    }

    private fun parse(text: String) = SamsungCsv.parse(text.trimIndent().reader(), clock)
}
