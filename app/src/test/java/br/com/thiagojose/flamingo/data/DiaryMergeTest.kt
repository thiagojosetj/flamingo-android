package br.com.thiagojose.flamingo.data

import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.Measurement
import java.time.LocalDate
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DiaryMergeTest {
    private val today = LocalDate.of(2026, 12, 29)
    private val empty = emptyMap<LocalDate, Entry?>()
    private val reading = Measurement(today, weightKg = 80.012345, fatPercent = 20.0)

    private fun initialEntry(origin: Origin = Origin.SAMSUNG) =
        planImport(empty, listOf(reading), origin, today).writes.single()

    @Test
    fun editsPreservePrecisionAndAttributionOfUntouchedFields() {
        val previous = initialEntry()
        val form = Measurement(today, weightKg = 80.01, fatPercent = 19.0)
        val edit = manualEntry(previous, form, setOf(Field.FAT_PERCENT), today)
        assertEquals(reading.copy(fatPercent = 19.0), edit.measurement)
        assertEquals(Origin.SAMSUNG, edit.origins[Field.WEIGHT_KG])
        assertEquals(Origin.MANUAL, edit.origins[Field.FAT_PERCENT])
        assertEquals(reading, previous.measurement)
    }

    @Test
    fun clearingOneFieldAlsoClearsItsOriginButAnEmptyDayRequiresAnExplicitDeletion() {
        val single = manualEntry(initialEntry(), Measurement(today), setOf(Field.FAT_PERCENT), today)
        assertEquals(reading.copy(fatPercent = null), single.measurement)
        assertEquals(mapOf(Field.WEIGHT_KG to Origin.SAMSUNG), single.origins)
        assertThrows(IllegalArgumentException::class.java) {
            manualEntry(single, Measurement(today), setOf(Field.WEIGHT_KG), today)
        }
    }

    @Test
    fun rejectsHeightInvalidDatesAndImpossibleManualEdits() {
        val previous = initialEntry()
        assertThrows(IllegalArgumentException::class.java) {
            manualEntry(previous, reading, setOf(Field.HEIGHT_CM), today)
        }
        assertThrows(IllegalArgumentException::class.java) {
            manualEntry(null, reading.copy(date = today.plusDays(1)), setOf(Field.WEIGHT_KG), today)
        }
        assertThrows(IllegalArgumentException::class.java) {
            manualEntry(previous, reading.copy(waterKg = 90.0), setOf(Field.WATER_KG), today)
        }
        assertThrows(IllegalArgumentException::class.java) {
            manualEntry(null, Measurement(today), emptySet(), today)
        }
    }

    @Test
    fun importsOnlyFillMissingValuesAroundProtectedManualFields() {
        val manual = manualEntry(null, reading, setOf(Field.WEIGHT_KG), today)
        for (origin in Origin.entries.filterNot { it == Origin.MANUAL }) {
            val plan = planImport(mapOf(today to manual), listOf(reading.copy(weightKg = 90.0)), origin, today)
            assertEquals(ImportReport(0, 1, 0, 0), plan.report)
            val updated = plan.writes.single()
            assertEquals(reading, updated.measurement)
            assertEquals(Origin.MANUAL, updated.origins[Field.WEIGHT_KG])
            val fatSource = when (origin) {
                Origin.SAMSUNG_AUTO -> Origin.SAMSUNG
                Origin.SAMSUNG_DIRECT_AUTO -> Origin.SAMSUNG_DIRECT
                else -> origin
            }
            assertEquals(fatSource, updated.origins[Field.FAT_PERCENT])
        }
    }

    @Test
    fun healthConnectCanComplementButNeverDowngradeDirectFieldsInEitherOrder() {
        val direct = Measurement(today, weightKg = 80.0, muscleKg = 30.0)
        val connect = Measurement(today, weightKg = 75.0, waterKg = 42.0)
        val expected = Entry(
            direct.copy(waterKg = 42.0),
            mapOf(
                Field.WEIGHT_KG to Origin.SAMSUNG_DIRECT,
                Field.MUSCLE_KG to Origin.SAMSUNG_DIRECT,
                Field.WATER_KG to Origin.SAMSUNG,
            ),
        )
        for (directSource in listOf(Origin.SAMSUNG_DIRECT, Origin.SAMSUNG_DIRECT_AUTO)) {
            for (connectSource in listOf(Origin.SAMSUNG, Origin.SAMSUNG_AUTO)) {
                val first = planImport(empty, listOf(direct), directSource, today).writes.single()
                val fallback = planImport(mapOf(today to first), listOf(connect), connectSource, today)
                assertEquals(expected, fallback.writes.single())
                val legacy = planImport(empty, listOf(connect), connectSource, today).writes.single()
                val granted = planImport(mapOf(today to legacy), listOf(direct), directSource, today)
                assertEquals(expected, granted.writes.single())
                assertTrue(planImport(mapOf(today to expected), listOf(connect), connectSource, today).writes.isEmpty())
            }
        }
    }

    @Test
    fun laterDirectReadKeepsEarlierCompositionAndManualOverrides() {
        val morning = Measurement(today, weightKg = 80.0, muscleKg = 30.0)
        val first = planImport(empty, listOf(morning), Origin.SAMSUNG_DIRECT_AUTO, today).writes.single()
        val edited = manualEntry(first, Measurement(today, fatPercent = 19.0), setOf(Field.FAT_PERCENT), today)
        val later = Measurement(today, weightKg = 75.0, fatPercent = 20.0)
        val updated = planImport(mapOf(today to edited), listOf(later), Origin.SAMSUNG_DIRECT, today).writes.single()
        assertEquals(Measurement(today, 75.0, 19.0, 30.0), updated.measurement)
        assertEquals(Origin.MANUAL, updated.origins[Field.FAT_PERCENT])
        assertEquals(Origin.SAMSUNG_DIRECT, updated.origins[Field.MUSCLE_KG])
    }

    @Test
    fun automaticDirectReadSkipsDeletedDatesUntilAnExplicitRestore() {
        val deleted = mapOf(today to null)
        val automatic = planImport(deleted, listOf(reading), Origin.SAMSUNG_DIRECT_AUTO, today)
        assertEquals(ImportReport(0, 0, 1, 0), automatic.report)
        assertTrue(automatic.writes.isEmpty())
        val explicit = planImport(deleted, listOf(reading), Origin.SAMSUNG_DIRECT, today)
        assertEquals(ImportReport(1, 0, 0, 0), explicit.report)
        assertEquals(Origin.SAMSUNG_DIRECT, explicit.writes.single().origins[Field.WEIGHT_KG])
    }

    @Test
    fun disallowsImportsThatPretendToBeManualEdits() {
        assertThrows(IllegalArgumentException::class.java) {
            planImport(empty, listOf(reading), Origin.MANUAL, today)
        }
    }

    @Test
    fun restoresBackupWithoutReplacingExistingValuesEvenFromAnotherBackup() {
        val backup = initialEntry(Origin.BACKUP)
        val next = reading.copy(weightKg = 83.0, fatPercent = 22.0, waterKg = 47.0)
        val restored = planImport(mapOf(today to backup), listOf(next), Origin.BACKUP, today)
        assertEquals(reading.copy(waterKg = 47.0), restored.writes.single().measurement)
        val again = planImport(mapOf(today to restored.writes.single()), listOf(next), Origin.BACKUP, today)
        assertEquals(ImportReport(0, 0, 1, 0), again.report)
        assertTrue(again.writes.isEmpty())
    }

    @Test
    fun samsungCsvComplementsHealthConnectWithoutFightingItOnEachSync() {
        val health = initialEntry()
        val csv = reading.copy(weightKg = 81.0, muscleKg = 32.0)
        val combined = planImport(mapOf(today to health), listOf(csv), Origin.SAMSUNG_CSV, today).writes.single()
        assertEquals(reading.copy(muscleKg = 32.0), combined.measurement)
        assertEquals(Origin.SAMSUNG_CSV, combined.origins[Field.MUSCLE_KG])
        val daily = planImport(mapOf(today to combined), listOf(reading), Origin.SAMSUNG_AUTO, today)
        assertEquals(ImportReport(0, 0, 1, 0), daily.report)
        val corrected = reading.copy(weightKg = 79.5)
        val refresh = planImport(mapOf(today to combined), listOf(corrected), Origin.SAMSUNG_AUTO, today)
        assertEquals(corrected.copy(muscleKg = 32.0), refresh.writes.single().measurement)
    }

    @Test
    fun moreAuthoritativeSourcesTakePrecedenceInEitherOrder() {
        val backup = initialEntry(Origin.BACKUP)
        val csv = reading.copy(weightKg = 83.0, leanKg = 65.0)
        val restored = planImport(mapOf(today to backup), listOf(csv), Origin.SAMSUNG_CSV, today).writes.single()
        assertEquals(csv, restored.measurement)
        val health = planImport(mapOf(today to restored), listOf(reading), Origin.SAMSUNG, today).writes.single()
        assertEquals(reading.copy(leanKg = 65.0), health.measurement)
        assertEquals(Origin.SAMSUNG_CSV, health.origins[Field.LEAN_KG])
        assertEquals(Origin.SAMSUNG, health.origins[Field.WEIGHT_KG])
    }

    @Test
    fun revalidatesDateNonFiniteValuesAndCompositionBeforeWritingOtherDays() {
        val oldest = reading.copy(date = LocalDate.of(1900, 1, 1))
        val records = listOf(
            oldest, oldest.copy(date = oldest.date.minusDays(1)), reading.copy(date = today.plusDays(1)),
            reading.copy(weightKg = Double.NaN), reading.copy(fatPercent = 101.0), Measurement(today),
            reading.copy(leanKg = 90.0), Measurement(today, waterKg = 45.0),
        )
        val plan = planImport(empty, records, Origin.BACKUP, today)
        assertEquals(ImportReport(2, 0, 0, 6), plan.report)
        assertEquals(listOf(oldest, Measurement(today, waterKg = 45.0)), plan.writes.map { it.measurement })
    }

    @Test
    fun rejectsCombinedRecordIfProtectedValueMakesItImpossible() {
        val manual = manualEntry(null, reading.copy(weightKg = 60.0), setOf(Field.WEIGHT_KG), today)
        val plan = planImport(mapOf(today to manual), listOf(reading.copy(leanKg = 70.0)), Origin.SAMSUNG, today)
        assertEquals(ImportReport(0, 0, 0, 1), plan.report)
        assertTrue(plan.writes.isEmpty())
    }

    @Test
    fun repeatedDatesCountOnceAndTheSameBatchIsIdempotent() {
        val records = listOf(reading, Measurement(today, weightKg = 81.0), Measurement(today, waterKg = 45.0))
        val first = planImport(empty, records, Origin.SAMSUNG, today)
        assertEquals(ImportReport(1, 0, 2, 0), first.report)
        val merged = first.writes.single()
        assertEquals(reading.copy(weightKg = 81.0, waterKg = 45.0), merged.measurement)
        val second = planImport(mapOf(today to merged), records, Origin.SAMSUNG, today)
        assertEquals(ImportReport(0, 0, 3, 0), second.report)
        assertTrue(second.writes.isEmpty())
    }

    @Test
    fun automaticSyncSkipsDeletedDaysAndExplicitImportsCanRestoreThem() {
        val deleted = mapOf(today to null)
        val auto = planImport(deleted, listOf(reading), Origin.SAMSUNG_AUTO, today)
        assertEquals(ImportReport(0, 0, 1, 0), auto.report)
        assertTrue(auto.writes.isEmpty())
        val restored = planImport(deleted, listOf(reading), Origin.SAMSUNG, today)
        assertEquals(ImportReport(1, 0, 0, 0), restored.report)
        assertEquals(reading, restored.writes.single().measurement)
    }

    @Test
    fun provenanceCannotBeMissingOrPointToAnAbsentField() {
        assertThrows(IllegalArgumentException::class.java) {
            Entry(reading, mapOf(Field.WEIGHT_KG to Origin.MANUAL))
        }
        assertThrows(IllegalArgumentException::class.java) {
            Entry(reading, initialEntry().origins + (Field.HEIGHT_CM to Origin.MANUAL))
        }
        assertFalse(initialEntry().toString().any(Char::isDigit))
    }

    @Test
    fun recurringImportsRemainStableForEverySourceAcrossAYearWithRepeatedDates() {
        val random = Random(2026)
        val manual = (0L..364L step 3).associate { offset ->
            val day = today.minusDays(offset)
            val item = reading.copy(date = day)
            day to manualEntry(null, item, setOf(Field.WEIGHT_KG), today)
        }
        val input = List(2_000) {
            val date = today.minusDays(random.nextLong(365))
            Measurement(date, random.nextDouble(70.0, 90.0), random.nextDouble(10.0, 35.0))
        }
        for (origin in Origin.entries.filterNot { it == Origin.MANUAL }) {
            val plan = planImport(manual, input, origin, today)
            val report = plan.report
            assertEquals(input.size, report.inserted + report.updated + report.unchanged + report.rejected)
            val saved = manual + plan.writes.associateBy { it.measurement.date }
            manual.forEach { (date, original) ->
                assertEquals(original.measurement.weightKg, saved.getValue(date).measurement.weightKg)
                assertEquals(Origin.MANUAL, saved.getValue(date).origins[Field.WEIGHT_KG])
            }
            val repeated = planImport(saved, input, origin, today)
            assertEquals(ImportReport(0, 0, input.size, 0), repeated.report)
            assertTrue(repeated.writes.isEmpty())
        }
    }
}
