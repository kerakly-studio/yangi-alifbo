package uz.yangialifbo.keyboard.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards the alphabet itself and the rules shared by every arrangement. */
class UzAlphabetTest {

    @Test
    fun alphabetHas28LettersAndNoOldGlyphs() {
        assertEquals(28, UzAlphabet.LETTERS.size)
        assertTrue(UzAlphabet.LETTERS.containsAll(listOf("ç", "ğ", "ö", "ş")))
        // Official collation: Ç follows Ş, it does not take C's old place.
        assertEquals(UzAlphabet.LETTERS.indexOf("ş") + 1, UzAlphabet.LETTERS.indexOf("ç"))
        assertEquals(UzAlphabet.LETTERS.indexOf("ç") + 1, UzAlphabet.LETTERS.indexOf("t"))
        assertTrue(UzAlphabet.LETTERS.none { it == "w" || it == "c" })
    }

    @Test
    fun foreignLettersAreExactlyCAndW() {
        assertEquals(listOf("c", "w"), UzAlphabet.FOREIGN_LETTERS)
    }

    @Test
    fun thereAreEightVariantsAndQwertyUzIsTheDefault() {
        assertEquals(8, LayoutVariant.entries.size)
        assertEquals(LayoutVariant.QWERTY_UZ, LayoutVariant.DEFAULT)
        assertEquals(LayoutVariant.QWERTY_UZ, LayoutVariant.fromId(null))
        assertEquals(LayoutVariant.QWERTY_UZ, LayoutVariant.fromId("nonsense"))
        for (variant in LayoutVariant.entries) {
            assertEquals(variant, LayoutVariant.fromId(variant.id))
        }
    }

    @Test
    fun pickerOrderMatchesTheSpec() {
        assertEquals(
            listOf("qwerty_uz", "qwerty_en", "classic_uz", "alphabet_wc", "qwerty_wc", "alphabet_uz", "abc_uz", "abc_wc"),
            LayoutVariant.entries.map { it.id },
        )
    }

    @Test
    fun classicRowsMatchTheSpec() {
        val rows = UzAlphabet.rowsOf(LayoutVariant.CLASSIC_UZ)
        assertEquals(listOf("q", "ş", "e", "r", "t", "y", "u", "i", "o", "p", "ö"), rows[0])
        assertEquals(listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ğ", UzAlphabet.TUTUQ), rows[1])
        assertEquals(listOf("z", "x", "ç", "v", "b", "n", "m"), rows[2])
    }

    @Test
    fun tutuqBelgisiOffersTheGboardQuoteFamily() {
        val keys = UzAlphabet.lettersLayout(LayoutVariant.CLASSIC_UZ, numberRow = false).rows[1].keys
        assertEquals(UzAlphabet.TUTUQ, keys.last().label)
        // Slide-to-select, tutuq first so a straight lift repeats the default tap.
        assertEquals(
            listOf(UzAlphabet.TUTUQ, "'", "‘", "’", "\"", "“", "”", "„"),
            keys.last().longPress,
        )
        assertEquals(7, keys.last().longPress.size - 1)
    }

    @Test
    fun thirdRowIsFramedByWideShiftAndBackspace() {
        for (variant in LayoutVariant.entries) {
            val keys = UzAlphabet.lettersLayout(variant, numberRow = false).rows[2].keys
            assertEquals(KeyType.SHIFT, keys.first().type)
            assertEquals(KeyType.BACKSPACE, keys.last().type)
            assertEquals(Key.WEIGHT_WIDE, keys.first().weight, 0f)
            assertEquals(Key.WEIGHT_WIDE, keys.last().weight, 0f)
        }
    }

    @Test
    fun bottomRowIsIdenticalInEveryVariant() {
        val expected = listOf(
            KeyType.SYMBOLS,
            KeyType.COMMA,
            KeyType.GLOBE,
            KeyType.SPACE,
            KeyType.PUNCTUATION,
            KeyType.ENTER,
        )
        for (variant in LayoutVariant.entries) {
            val bottom = UzAlphabet.lettersLayout(variant, numberRow = false).rows[3]
            assertEquals(expected, bottom.keys.map { it.type })
            assertEquals("?123", bottom.keys.first().label)
        }
    }

    @Test
    fun theNumberRowIsAFullRowOfDigitsInEveryVariant() {
        for (variant in LayoutVariant.entries) {
            val rows = UzAlphabet.lettersLayout(variant, numberRow = true).rows
            assertEquals(5, rows.size)
            assertEquals(listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"), rows[0].keys.map { it.label })
        }
    }

    @Test
    fun cornerHintsDisappearWhileTheNumberRowIsOnButLongPressStillTypesTheDigit() {
        for (variant in LayoutVariant.entries) {
            val withRow = UzAlphabet.lettersLayout(variant, numberRow = true).rows[1].keys
            val overrides = UzAlphabet.layoutFor(variant).hints
            withRow.take(10).forEachIndexed { index, key ->
                // Only a hint that replaces the digit on purpose (`ö` on qwerty_uz's `o`) stays.
                assertEquals("${variant.id} hint $index", overrides[key.label], key.hint)
                // Still reachable; only a mandatory `c` / `w` escape hatch gets ahead of it.
                assertTrue(
                    "${variant.id} digit $index",
                    key.longPress.contains(CommonKeys.DIGIT_HINTS[index]),
                )
            }
            val withoutRow = UzAlphabet.lettersLayout(variant, numberRow = false).rows[0].keys
            val expectedHints = CommonKeys.DIGIT_HINTS.mapIndexed { index, digit ->
                UzAlphabet.layoutFor(variant).hints[withoutRow[index].label] ?: digit
            }
            assertEquals("${variant.id} hints", expectedHints, withoutRow.take(10).map { it.hint })
        }
    }

    @Test
    fun commaKeyOffersThePeriodFirstAndTheSecondaryPunctuation() {
        val comma = UzAlphabet.lettersLayout(LayoutVariant.CLASSIC_UZ, numberRow = false)
            .rows[3].keys.first { it.type == KeyType.PUNCTUATION }
        // Top row ": ; -" over the bottom row "! ? . ʼ", the period above the key.
        assertEquals(listOf(":", ";", "-", "!", "?", ".", "ʼ"), comma.longPress)
    }

    @Test
    fun everyVariantMapsBackToItsOwnRows() {
        val seen = LayoutVariant.entries.map { UzAlphabet.rowsOf(it) }
        assertEquals(seen.size, seen.distinct().size)
        assertFalse(seen.any { it.size != LanguageLayout.ROW_COUNT })
    }
}
