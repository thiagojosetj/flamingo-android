package br.com.thiagojose.flamingo.ui

import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.Measurement
import br.com.thiagojose.flamingo.diary.MeasurementDraft
import br.com.thiagojose.flamingo.health.readCompositionText
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompositionPreviewTest {
    private val date = LocalDate.of(2026, 3, 26)
    private val reading = readCompositionText("Peso 81kg\nMúsculo esquelético 32kg\nGordura corporal 21,5%\nÁgua corporal 40L")

    @Test
    fun keepsOriginalPrecisionTypedValuesAndIntentionalRemovals() {
        val original = Measurement(date, weightKg = 81.12345, muscleKg = 34.0)
        val draft = MeasurementDraft(date, original)
            .edit(Field.FAT_PERCENT, "25,87")
            .edit(Field.MUSCLE_KG, "")
        val preview = CompositionPreview(draft, reading, mapOf(Field.WEIGHT_KG to "88"))
        assertEquals(mapOf(Field.WATER_KG to "40"), preview.accepted)
        assertEquals(setOf(Field.WEIGHT_KG, Field.MUSCLE_KG, Field.FAT_PERCENT), preview.preserved)
        assertEquals(original.weightKg, draft.validate().measurement.weightKg)
    }

    @Test
    fun reviewsOnlySuggestedFieldsAllowsOmissionsAndNormalizesDecimals() {
        val edits = mapOf(Field.FAT_PERCENT to "", Field.MUSCLE_KG to "30.75", Field.LEAN_KG to "45")
        val preview = CompositionPreview(MeasurementDraft(date), reading, edits)
        assertEquals(
            mapOf(Field.WEIGHT_KG to "81", Field.MUSCLE_KG to "30,75", Field.WATER_KG to "40"),
            preview.accepted,
        )
    }

    @Test
    fun neverAppliesMeasurementsThatConflictWithThePreservedWeight() {
        val draft = MeasurementDraft(date).edit(Field.WEIGHT_KG, "39")
        val preview = CompositionPreview(draft, reading)
        assertTrue(preview.accepted.isEmpty())
        assertEquals(setOf(Field.WATER_KG), preview.errors.keys)
        val fixed = CompositionPreview(draft, reading, mapOf(Field.WATER_KG to "25,75"))
        assertEquals("25,75", fixed.accepted[Field.WATER_KG])
    }

    @Test
    fun partialReadingCanBeReviewedBeforeWeightIsEnteredButDoesNotValidateANewRecord() {
        val blank = MeasurementDraft(date)
        val preview = CompositionPreview(blank, readCompositionText("Músculo esquelético 30kg"))
        assertEquals(mapOf(Field.MUSCLE_KG to "30"), preview.accepted)
        val applied = MeasurementDraft(date, text = preview.accepted)
        assertEquals(setOf(Field.WEIGHT_KG), applied.validate().errors.keys)
    }

    @Test
    fun rejectsDifferentOrMultipleExplicitDatesEvenWhenFieldsAreDisjoint() {
        val draft = MeasurementDraft(date)
        val incompatible = listOf(
            "25/03/2026\nPeso 81 kg",
            "2026-03-25\nMúsculo esquelético 30 kg",
            "26/03/2026\nPeso 81 kg\n27/03/2026\nÁgua corporal 44 kg",
        )
        for (text in incompatible) {
            assertTrue(CompositionPreview(draft, readCompositionText(text)).accepted.isEmpty())
        }
        for (day in listOf("26/03/2026", "26/3/2026", "2026-03-26", "03/26/2026")) {
            val read = readCompositionText("$day 08:22\nPeso 81 kg\nHistórico\n25/03/2026")
            assertEquals(mapOf(Field.WEIGHT_KG to "81"), CompositionPreview(draft, read).accepted)
        }
    }

    @Test
    fun rejectsUnconfirmedConflictsAndInvalidEditsAsAWhole() {
        val draft = MeasurementDraft(date)
        val conflict = readCompositionText("Peso 79 kg\nPeso 82 kg\nGordura corporal 18%")
        assertTrue(CompositionPreview(draft, conflict).accepted.isEmpty())
        for (edit in listOf("12,222", "101", "-3", "9.9.9")) {
            val invalid = CompositionPreview(draft, reading, mapOf(Field.FAT_PERCENT to edit))
            assertTrue(invalid.accepted.isEmpty())
            assertEquals(setOf(Field.FAT_PERCENT), invalid.errors.keys)
        }
    }
}
