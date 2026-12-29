package br.com.thiagojose.flamingo.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasurementTest {
    private val date = LocalDate.of(2026, 12, 28)

    @Test
    fun computesBmiWithHeightInCentimetersAndDoesNotRoundBeforeDisplay() {
        assertEquals(22.857142857, requireNotNull(bmi(70.0, 175.0)), 1e-9)
        assertEquals("22,9", number(requireNotNull(bmi(70.0, 175.0))))
        assertEquals(25.0, bmi(72.25, 170.0))
    }

    @Test
    fun invalidOrAbsentInputDoesNotProduceBmi() {
        assertNull(bmi(null, 180.0))
        assertNull(bmi(70.0, null))
        assertNull(bmi(70.0, 0.0))
        assertNull(bmi(70.0, 1.80))
        assertNull(bmi(Double.NaN, 180.0))
        assertNull(bmi(Double.POSITIVE_INFINITY, 180.0))
        assertNull(bmi(-70.0, 180.0))
    }

    @Test
    fun convertsUnitsForOneObservationWithoutAddingOverlappingCompartments() {
        val row = Measurement(date, weightKg = 80.0, fatPercent = 20.0, muscleKg = 32.0, waterKg = 44.0, leanKg = 64.0)
        assertTrue(row.invalidFields().isEmpty())
        assertEquals(16.0, row.fatKg)
        assertEquals(40.0, row.musclePercent)
        assertEquals(55.0, row.waterPercent)
        assertEquals(80.0, row.leanPercent)
    }

    @Test
    fun doesNotInventWeightOrMuscleForPartialReadings() {
        val partial = Measurement(date, fatPercent = 18.2, waterKg = 45.2, leanKg = 62.0)
        assertFalse(partial.isEmpty)
        assertTrue(partial.invalidFields().isEmpty())
        assertNull(partial.fatKg)
        assertNull(partial.waterPercent)
        assertNull(partial.leanPercent)
        assertNull(partial.copy(weightKg = 75.0).musclePercent)
        assertTrue(Measurement(date).isEmpty)
    }

    @Test
    fun treatsReportedZeroAsAnExplicitValue() {
        assertFalse(Measurement(date, fatPercent = 0.0).isEmpty)
        assertEquals(0.0, Measurement(date, weightKg = 80.0, fatPercent = 0.0).fatKg)
    }

    @Test
    fun rejectsImpossibleComponentsIndividuallyWithoutHidingValidMeasurements() {
        val row = Measurement(date, 75.0, 101.0, 76.0, 45.0, Double.NaN)
        assertEquals(setOf(Field.FAT_PERCENT, Field.MUSCLE_KG, Field.LEAN_KG), row.invalidFields())
        assertNull(row.fatKg)
        assertNull(row.musclePercent)
        assertNull(row.leanPercent)
        assertEquals(60.0, row.waterPercent)
    }

    @Test
    fun invalidWeightDoesNotInvalidateValuesTakenFromOtherSources() {
        val row = Measurement(date, weightKg = 0.0, waterKg = 42.0, leanKg = -5.0)
        assertEquals(setOf(Field.WEIGHT_KG, Field.LEAN_KG), row.invalidFields())
        assertNull(row.waterPercent)
    }
}
