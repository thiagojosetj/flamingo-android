package br.com.thiagojose.flamingo.diary

import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.Measurement
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasurementDraftTest {
    private val day = LocalDate.of(2026, 1, 31)
    private val original = Measurement(day, 70.123456, 18.0, 30.2, 50.0)

    @Test
    fun editsOnlyTheChangedFieldAndLeavesImportedPrecisionAlone() {
        val result = MeasurementDraft(day, original).edit(Field.FAT_PERCENT, "19,5").validate()
        assertTrue(result.valid)
        assertEquals(setOf(Field.FAT_PERCENT), result.editedFields)
        assertEquals(original.copy(fatPercent = 19.5), result.measurement)
    }

    @Test
    fun preservesExplicitRemovalsAndNoOpEdits() {
        val result = MeasurementDraft(day, original)
            .edit(Field.FAT_PERCENT, "18.00")
            .edit(Field.MUSCLE_KG, "")
            .validate()
        assertNull(result.measurement.muscleKg)
        assertEquals(setOf(Field.MUSCLE_KG), result.editedFields)
        assertEquals("100", 100.0.editText())
    }

    @Test
    fun detectsAConflictWithARetainedMassAndInvalidOrEmptyNewWeight() {
        val adjusted = MeasurementDraft(day, original).edit(Field.WEIGHT_KG, "45,8").validate()
        assertEquals(setOf(Field.WATER_KG), adjusted.errors.keys)
        listOf("", "7e1", "0", "75.321", "72,", "-12", "70 kg").forEach {
            assertFalse(MeasurementDraft(day).edit(Field.WEIGHT_KG, it).validate().valid)
        }
    }

    @Test
    fun canCompleteAPartialMeasurementOrClearOnlyAnOptionalMetric() {
        val partial = MeasurementDraft(day, Measurement(day, fatPercent = 20.0))
        val result = partial.edit(Field.WEIGHT_KG, "74.00").validate()
        assertTrue(result.valid)
        assertEquals(Measurement(day, 74.0, 20.0), result.measurement)
        assertFalse(partial.edit(Field.FAT_PERCENT, "").validate().valid)
    }

    @Test
    fun profileRefusesWrongUnitsAndDoesNotExposeValues() {
        assertTrue(runCatching { Profile(heightCm = 1.80) }.isFailure)
        assertTrue(runCatching { Profile(targetKg = -1.0) }.isFailure)
        assertFalse(Profile(heightCm = 174.0, targetKg = 75.0).toString().any(Char::isDigit))
    }
}
