package br.com.thiagojose.flamingo.health

import br.com.thiagojose.flamingo.core.Field
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompositionTextTest {
    @Test
    fun readsAllPortugueseMonthsWithTheirCommonAbbreviations() {
        val names = listOf(
            "janeiro", "fevereiro", "março", "abril", "maio", "junho",
            "julho", "agosto", "setembro", "outubro", "novembro", "dezembro",
        )
        val abbreviations = listOf("jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez")
        names.forEachIndexed { index, name ->
            val day = LocalDate.of(2026, index + 1, 9)
            for (month in listOf(name, abbreviations[index], abbreviations[index] + ".")) {
                val read = readCompositionText("9 de $month de 2026\nPeso 82 kg")
                assertTrue(month, read.matchesDay(day))
                assertFalse(month, read.matchesDay(day.plusMonths(1)))
                assertFalse(month, read.matchesDay(day.plusYears(1)))
            }
        }
    }

    @Test
    fun yearlessMonthHeadingsCompareOnlyMonthAndDay() {
        val day = LocalDate.of(2026, 11, 9)
        for (heading in listOf("9 de novembro", "09 nov.", "9 nov", "Data: 9 de nov.", "9 de nov., às 07:35")) {
            val read = readCompositionText("Composição corporal\n$heading\nÁgua corporal 42 kg")
            assertTrue(heading, read.matchesDay(day))
            assertTrue(heading, read.matchesDay(day.minusYears(1)))
            assertFalse(heading, read.matchesDay(day.minusDays(1)))
            assertFalse(heading, read.matchesDay(day.minusMonths(1)))
        }
    }

    @Test
    fun shortPortugueseHeadingsAcceptWeekdayLabelsWithoutBroadeningNumericDates() {
        val day = LocalDate.of(2026, 11, 9)
        for (weekday in listOf("segunda-feira", "terça", "quarta-feira", "quinta", "sexta-feira", "sábado", "domingo")) {
            val read = readCompositionText("$weekday, 10 de nov.\nPeso 81 kg")
            assertFalse(weekday, read.matchesDay(day))
        }
        for (text in listOf(
            "14:03\n1/2", "14:03\n03/04", "seg., 3/4", "segunda-feira\n03/04",
            "IMC 14:03\n10 nov.", "25:99\n10 nov.", "Amostras de segunda-feira, 10 nov.",
        )) {
            assertTrue(text, readCompositionText("$text\nPeso 81 kg").matchesDay(day))
        }
    }

    @Test
    fun proseRatiosScoresAndPartialMonthNamesDoNotBecomeDates() {
        val day = LocalDate.of(2026, 3, 26)
        for (text in listOf(
            "9 novidades", "9 novatos 2026", "9 nov na lista", "Mês de novembro de 2026", "IMC 21,9 nov 2026",
            "IMC\n9 nov.", "Amostras 9 nov.", "Nota 2/9 nov 2026", "Peso 81 kg\nComparação com 9 nov 2026",
        )) {
            assertTrue(text, readCompositionText("$text\nPeso 81 kg").matchesDay(day))
        }
    }

    @Test
    fun readsOnlyExplicitMeasuresFromAPortugueseScreen() {
        val result = readCompositionText(
            """
                Composição corporal
                26/03/2026 07:44
                Peso 78,25 kg
                Músculo esquelético
                32,9 kg
                Massa de gordura 15,6 kg
                Gordura corporal 20,0 %
                IMC 23,1
                Água corporal 42,1 kg
                Taxa metabólica basal 1680 kcal
            """.trimIndent(),
        )
        assertEquals(
            mapOf(
                Field.WEIGHT_KG to 78.25,
                Field.MUSCLE_KG to 32.9,
                Field.FAT_PERCENT to 20.0,
                Field.WATER_KG to 42.1,
            ),
            result.values,
        )
        assertTrue(result.ambiguous.isEmpty())
        assertFalse(result.waterInLitres)
        assertFalse(result.toString().contains("78.25"))
    }

    @Test
    fun handlesBrokenLabelsAccentsAndUnicodeSpacingWithoutLosingUnits() {
        val text = "MASSA MUSCULAR\nesquelética:\n32,70\u202fKG\r\n" +
            "Percentual de gordura corporal： 21,5％\n" +
            "Agua corporal total\n41,2\nL\nMassa magra 59,8 ㎏"
        val result = readCompositionText(text)
        assertEquals(
            mapOf(
                Field.MUSCLE_KG to 32.7, Field.FAT_PERCENT to 21.5,
                Field.WATER_KG to 41.2, Field.LEAN_KG to 59.8,
            ),
            result.values,
        )
        assertTrue(result.waterInLitres)
    }

    @Test
    fun handlesEnglishAndMultipleMeasuresOnOneLine() {
        val result = readCompositionText(
            "Weight: 71.8kg Skeletal muscle 31 kg | Body fat 22.1% • Body water 40.55kg; Lean body mass: 56 kg",
        )
        assertEquals(
            mapOf(
                Field.WEIGHT_KG to 71.8, Field.FAT_PERCENT to 22.1, Field.MUSCLE_KG to 31.0,
                Field.WATER_KG to 40.55, Field.LEAN_KG to 56.0,
            ),
            result.values,
        )
    }

    @Test
    fun neverInfersPercentagesOrRepurposesMasses() {
        val text = """
            Massa muscular 28 kg
            Músculos 38 kg
            Massa de gordura 24 kg
            Gordura corporal 16 kg
            Músculo esquelético 29 %
            Gordura visceral 18 %
            Água corporal 55 %
            Massa magra 40 %
            Muscle mass 31 kg
            Body fat mass 18 kg
            Body fat 22 kg
            Body water 100 ml
            IMC 24 kg/m²
            85 kg
            21 %
        """.trimIndent()
        assertTrue(readCompositionText(text).values.isEmpty())
    }

    @Test
    fun readsCurrentValueAndIgnoresDeltasTargetsAndHistory() {
        val text = """
            Meta de peso 90 kg
            Diferença de gordura corporal 12 %
            Músculo esquelético −1,1 kg
            Peso - 12 kg
            Água corporal
            +0,5 kg
            Body water ↓ 0.2 kg
            Gordura corporal 23,6 % ↑ 1,2 %
            Peso 81,5 kg (-0,8 kg)
            Histórico
            Peso 63 kg
            Gordura corporal 31 %
            Água corporal 36,8 kg
        """.trimIndent()
        val result = readCompositionText(text)
        assertEquals(mapOf(Field.FAT_PERCENT to 23.6, Field.WEIGHT_KG to 81.5), result.values)
        assertTrue(result.ambiguous.isEmpty())
    }

    @Test
    fun ignoresUnsignedValuesUnderVariationAndGoalHeadings() {
        val headers = listOf(
            "Variações", "VARIACOES:", "Diferença desde ontem", "Diferenças", "Comparação com 25/03",
            "Metas", "Objetivo", "Changes", "Variations", "Difference since yesterday",
            "Comparison", "Targets", "Goal",
        )
        for (header in headers) {
            val read = readCompositionText(
                "Peso 78 kg\n$header\nMúsculo esquelético 0,3 kg\nÁgua corporal 0,5 kg\nGordura corporal 1,2 %",
            )
            assertEquals(header, mapOf(Field.WEIGHT_KG to 78.0), read.values)
        }
        assertTrue(readCompositionText("Metas\nPeso 70 kg").values.isEmpty())
    }

    @Test
    fun anInlineGoalOrDeltaDoesNotSuppressTheRealResultThatFollows() {
        val read = readCompositionText("Meta de peso 72 kg\nDifference 1%\nPeso 78 kg\nGordura corporal 23 %")
        assertEquals(mapOf(Field.WEIGHT_KG to 78.0, Field.FAT_PERCENT to 23.0), read.values)
    }

    @Test
    fun refusesTwoDifferentValuesWithoutPickingFirstOrLast() {
        val result = readCompositionText(
            "Peso 77 kg\nPeso 76.5 kg\nWeight 77 kg\nÁgua corporal 42 kg\nÁgua corporal 42,0kg",
        )
        assertEquals(setOf(Field.WEIGHT_KG), result.ambiguous)
        assertEquals(mapOf(Field.WATER_KG to 42.0), result.values)
        assertTrue(readCompositionText("Body fat 24% 25%").values.isEmpty())
    }

    @Test
    fun refusesUnmarkedOcrColumnsInEitherOrderEvenWhenTheUnitsWrap() {
        val layouts = listOf(
            "Músculo esquelético\n0,3 kg\n32,4 kg",
            "Músculo esquelético 32,4 kg 0,3 kg",
            "Skeletal muscle 0.3kg 32.4kg",
            "Músculo esquelético\n0,3\nkg\n32,4\nkg",
            "Músculo esquelético 32,4 kg | 0,3 kg",
        )
        for (layout in layouts) {
            val read = readCompositionText(layout + "\nPeso 78 kg")
            assertEquals(layout, setOf(Field.MUSCLE_KG), read.ambiguous)
            assertEquals(layout, mapOf(Field.WEIGHT_KG to 78.0), read.values)
        }
    }

    @Test
    fun flagsUnmarkedColumnsBeforeValidatingRangesAndConvertingLitres() {
        val read = readCompositionText("Peso 0,3kg 78kg\nBody fat 24% 25%\nÁgua corporal 41 L\n0,1 L")
        assertEquals(setOf(Field.WEIGHT_KG, Field.FAT_PERCENT, Field.WATER_KG), read.ambiguous)
        assertTrue(read.values.isEmpty())
        assertFalse(read.waterInLitres)
    }

    @Test
    fun ignoresSignedChangesAndOtherUnitsWithoutDiscardingTheResult() {
        val read = readCompositionText(
            "Músculo esquelético 32,4kg ↓ 0,3kg\nPeso 78kg\n+0,1kg\nGordura corporal 25%\n18,2kg",
        )
        assertTrue(read.ambiguous.isEmpty())
        assertEquals(
            mapOf(Field.MUSCLE_KG to 32.4, Field.WEIGHT_KG to 78.0, Field.FAT_PERCENT to 25.0),
            read.values,
        )
    }

    @Test
    fun rejectsMissingOrMalformedValuesAndOutOfBoundsNumbers() {
        val bad = listOf(
            "Peso 7,89 kg", "Gordura corporal 100,01%", "Água corporal 0 L",
            "Gordura corporal 0%", "Skeletal muscle 0.0kg", "Body water NaN kg",
            "Peso 76,123 kg", "Peso 7,9,6 kg", "Peso 7 6 kg", "Peso 70",
            "Peso 81kg/m²", "Músculo esquelético 351 lbs", "Peso 75kgabc",
            "Peso 98 kg a 102 kg", "Peso 72 kg – 89 kg", "Peso 72 kg - 89 kg", "Weight 1e2 kg",
            "Gordura corporal\nIMC\n24%", "Músculo esquelético\n−\n0,1kg",
            "Gordura corporal\n↓\n2,0%", "Peso 78kg\n" + "x".repeat(9000),
        )
        for (text in bad) assertTrue(readCompositionText(text).values.isEmpty())
    }

    @Test
    fun acceptsAPartialSelectionAndDoesNotInferLeanMass() {
        val result = readCompositionText("Porcentagem de gordura corporal: 18,75%\nÁgua corporal: 37 l")
        assertEquals(mapOf(Field.FAT_PERCENT to 18.75, Field.WATER_KG to 37.0), result.values)
        assertTrue(result.waterInLitres)
    }
}
