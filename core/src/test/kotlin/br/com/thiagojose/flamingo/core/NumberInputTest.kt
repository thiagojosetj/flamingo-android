package br.com.thiagojose.flamingo.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NumberInputTest {
    @Test
    fun acceptsBrazilianAndDecimalKeypadSeparators() {
        assertEquals(78.25, parseNumber(" 78,25 "))
        assertEquals(78.25, parseNumber("78.25"))
        assertEquals(78.0, parseNumber("78"))
        assertEquals(0.5, parseNumber("0,5"))
    }

    @Test
    fun rejectsAmbiguousOrIncompleteInputRatherThanChangingItsMeaning() {
        listOf(
            "", "   ", "1.750", "7,5,5", "1.234,56", "1,234.56", "80,", ".5", "72 kg",
            "+70", "-70", "7e1", "NaN", "Infinity", "70 9", "0".repeat(10_000),
        ).forEach { assertNull(parseNumber(it)) }
    }

    @Test
    fun detectsWrongHeightUnitAndOutOfRangeWeight() {
        assertNull(Field.HEIGHT_CM.parse("1,80"))
        assertEquals(180.5, Field.HEIGHT_CM.parse("180,5"))
        assertNull(Field.WEIGHT_KG.parse("9,99"))
        assertNull(Field.WEIGHT_KG.parse("1000,01"))
        assertEquals(1000.0, Field.WEIGHT_KG.parse("1000"))
    }

    @Test
    fun numericImportsKeepPrecisionButRejectNonFiniteValues() {
        for (field in Field.entries) {
            assertFalse(field.accepts(Double.NaN))
            assertFalse(field.accepts(Double.NEGATIVE_INFINITY))
            assertFalse(field.accepts(Double.POSITIVE_INFINITY))
            assertFalse(field.accepts(-0.001))
        }
        assertTrue(Field.WEIGHT_KG.accepts(71.23456))
        assertTrue(Field.FAT_PERCENT.accepts(100.0))
        assertFalse(Field.FAT_PERCENT.accepts(100.001))
        assertTrue(Field.HEIGHT_CM.accepts(50.0))
        assertTrue(Field.HEIGHT_CM.accepts(300.0))
        assertFalse(Field.HEIGHT_CM.accepts(49.999))
        assertFalse(Field.HEIGHT_CM.accepts(300.001))
    }

    @Test
    fun formatsBrazilianDecimalsWithSymmetricRoundingAndNoSignedZero() {
        assertEquals("72,0", number(72.0))
        assertEquals("1000,00", number(1000.0, 2))
        assertEquals("73", number(72.5, 0))
        assertEquals("+0,1", signedNumber(0.05))
        assertEquals("-0,1", signedNumber(-0.05))
        assertEquals("0,0", signedNumber(-0.04))
        assertEquals("0,0", signedNumber(0.01))
        assertEquals("0,0", number(-0.0))
        assertEquals("—", number(Double.NaN))
    }
}
