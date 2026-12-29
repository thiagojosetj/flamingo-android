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
    fun aFailedPasteBlocksStaleValuesWithoutLosingCorrectedSuggestions() {
        val draft = MeasurementDraft(date)
        val edits = mapOf(Field.WATER_KG to "42,5", Field.MUSCLE_KG to "")
        val blocked = CompositionPreview(draft, reading, edits, sourcePaused = true)
        assertTrue(blocked.accepted.isEmpty())
        assertEquals("42,5", blocked.suggestions[Field.WATER_KG])
        val resumed = CompositionPreview(draft, reading, edits, sourcePaused = false)
        assertEquals("42,5", resumed.accepted[Field.WATER_KG])
        assertTrue(Field.MUSCLE_KG !in resumed.accepted)
    }

    @Test
    fun aClearedDraftFieldNeedsOptInAndSavedRemovalsStillStayEmpty() {
        val draft = MeasurementDraft(date, Measurement(date, weightKg = 79.0, muscleKg = 34.0))
            .edit(Field.WATER_KG, "40,5")
            .edit(Field.WATER_KG, "")
            .edit(Field.MUSCLE_KG, "")
        val preview = CompositionPreview(draft, reading)
        assertEquals(mapOf(Field.FAT_PERCENT to "21,5"), preview.accepted)
        val unlocked = CompositionPreview(draft, reading, refillCleared = true)
        assertEquals(mapOf(Field.FAT_PERCENT to "21,5", Field.WATER_KG to "40"), unlocked.accepted)
        assertEquals(setOf(Field.WEIGHT_KG, Field.MUSCLE_KG), unlocked.preserved)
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
    fun disallowsMixingDayHeadingsWithAndWithoutAYear() {
        val draft = MeasurementDraft(date)
        val incompatible = listOf(
            "25/03\nPeso 81 kg",
            "26/03\nPeso 78 kg\n25/03\nÁgua corporal 43 kg",
            "26/03/2026\nPeso 78 kg\n25/3 08:15\nMúsculo esquelético 32 kg",
            "26/03 06:35\nPeso 78 kg\n2026-03-25\nGordura corporal 23%",
            "Data: 3/4\nPeso 81 kg",
            "03/25 07:20\nPeso 81 kg",
        )
        for (text in incompatible) {
            assertTrue(text, CompositionPreview(draft, readCompositionText(text)).accepted.isEmpty())
        }
    }

    @Test
    fun keepsOneDayWithAShortHeadingOrTimeAndIgnoresHistoryDates() {
        val draft = MeasurementDraft(date)
        for (header in listOf("26/03", "26/3", "26/03 às 07:40", "03/26 7:40 AM", "Data: 26/03")) {
            val text = "$header\nPeso 81 kg\n26/03 08:10\nÁgua corporal 41 L\nHistórico\n25/03"
            val preview = CompositionPreview(draft, readCompositionText(text))
            assertEquals(header, mapOf(Field.WEIGHT_KG to "81", Field.WATER_KG to "41"), preview.accepted)
        }
    }

    @Test
    fun verifiesPortugueseDatesAgainstTheFormWithoutChoosingADay() {
        val selected = LocalDate.of(2026, 11, 9)
        val expected = mapOf(Field.WEIGHT_KG to "81")
        for (header in listOf(
            "9 de novembro de 2026", "9 de nov. de 2026", "9 nov 2026",
            "segunda-feira, 09 de NOV. de 2026, às 07:55", "Data: 9\u202fnov.\u00a02026",
        )) {
            val read = readCompositionText("$header\nPeso 81 kg")
            assertEquals(header, expected, CompositionPreview(MeasurementDraft(selected), read).accepted)
            for (other in listOf(selected.minusDays(1), selected.minusMonths(1), selected.minusYears(1))) {
                val draft = MeasurementDraft(other)
                val preview = CompositionPreview(draft, read, mapOf(Field.WEIGHT_KG to "82"))
                assertTrue(header, preview.accepted.isEmpty())
                assertEquals(other, draft.date)
            }
        }
    }

    @Test
    fun checksYearlessHeadingsNearTheStatusBarClockOrWeekdayWithoutChoosingADay() {
        val selected = LocalDate.of(2026, 11, 9)
        val other = selected.plusDays(1)
        for (header in listOf(
            "14:03\n9 de nov.", "7:05\n9 de novembro", "segunda-feira, 9 de novembro",
            "Seg., 9 de nov., às 07:20", "Segunda-feira\n9 nov.", "14:03\nSegunda-feira,\n9 de novembro\n07:30",
        )) {
            val read = readCompositionText("$header\nPeso 81 kg\nHistórico\nterça-feira, 10 de novembro")
            val draft = MeasurementDraft(other)
            assertTrue(header, CompositionPreview(draft, read, mapOf(Field.WEIGHT_KG to "82")).accepted.isEmpty())
            assertEquals(header, other, draft.date)
            val preview = CompositionPreview(MeasurementDraft(selected), read)
            assertEquals(header, mapOf(Field.WEIGHT_KG to "81"), preview.accepted)
        }
    }

    @Test
    fun rejectsConflictingNamedAndNumericDatesAndStopsAtHistory() {
        val draft = MeasurementDraft(date)
        for (other in listOf("25 de março de 2026", "26 MAR. 2025", "26 de abril de 2026", "25 mar.")) {
            val text = "26/03/2026\nPeso 81 kg\n$other\nÁgua corporal 40 L"
            assertTrue(other, CompositionPreview(draft, readCompositionText(text)).accepted.isEmpty())
        }
        val same = readCompositionText("26 de março de 2026\nPeso 81 kg\nHistórico\n25 mar 2026\nPeso 78 kg")
        assertEquals(mapOf(Field.WEIGHT_KG to "81"), CompositionPreview(draft, same).accepted)
    }

    @Test
    fun arbitraryRatiosScoresAndBodyMassIndexAreNotDayHeadings() {
        val draft = MeasurementDraft(date)
        for (part in listOf("1/2", "3/4", "IMC 23/05", "IMC\n23/05", "BMI 21,4 kg/m²", "Amostras 06/10", "5/10 kg", "75/80")) {
            val read = readCompositionText("$part\nPeso 81 kg")
            assertEquals(part, mapOf(Field.WEIGHT_KG to "81"), CompositionPreview(draft, read).accepted)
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
