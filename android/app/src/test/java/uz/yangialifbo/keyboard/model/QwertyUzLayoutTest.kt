package uz.yangialifbo.keyboard.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The `qwerty_uz` arrangement: 10 / 9 / 7 letters, equal keys, `ö ğ ʼ` in the toolbar. */
class QwertyUzLayoutTest {

    private fun letters(numberRow: Boolean = false): KeyboardLayout =
        KeyboardLayouts.of(LayerState.LETTERS, Languages.UZ_NEW, LayoutVariant.QWERTY_UZ, numberRow)

    private fun keyRow(index: Int, numberRow: Boolean = false): KeyRow =
        letters(numberRow).rows[index + if (numberRow) 1 else 0]

    private fun key(label: String, numberRow: Boolean = false): Key =
        (0..2).flatMap { keyRow(it, numberRow).keys }.first { it.label == label }

    @Test
    fun everyRowAddsUpToTenUnitsSoEveryLetterKeyIsEquallyWide() {
        for (index in 0..2) assertEquals("row $index", 10f, keyRow(index).totalWeight, 0.0001f)
        val letterWeights = (0..2).flatMap { keyRow(it).keys }.filter { it.type == KeyType.LETTER }.map { it.weight }
        assertEquals(26, letterWeights.size)
        assertTrue(letterWeights.all { it == 1f })
    }

    @Test
    fun theThreeRowsHoldTenNineAndSevenLetters() {
        val counts = (0..2).map { index -> keyRow(index).keys.count { it.type == KeyType.LETTER } }
        assertEquals(listOf(10, 9, 7), counts)
    }

    @Test
    fun theSecondRowIsCentredWithHalfAKeyOfBlankOnEachSide() {
        val keys = keyRow(1).keys
        assertEquals(KeyType.SPACER, keys.first().type)
        assertEquals(KeyType.SPACER, keys.last().type)
        assertEquals(0.5f, keys.first().weight, 0f)
        assertEquals(0.5f, keys.last().weight, 0f)
        assertEquals("a", keys[1].label)
        assertEquals("l", keys[keys.size - 2].label)
    }

    @Test
    fun theThirdRowIsFramedByShiftAndBackspaceAtOneAndAHalf() {
        val keys = keyRow(2).keys
        assertEquals(KeyType.SHIFT, keys.first().type)
        assertEquals(KeyType.BACKSPACE, keys.last().type)
        assertEquals(1.5f, keys.first().weight, 0f)
        assertEquals(1.5f, keys.last().weight, 0f)
    }

    @Test
    fun oOffersTheNineAboveTheKeyWithODiaeresisOnTheRightAndTheOthersOnTheLeft() {
        for (numberRow in listOf(false, true)) {
            val o = key("o", numberRow)
            assertEquals(listOf("ō", "ô", "9", "ö"), o.longPress)
            assertEquals("9", o.longPress[o.longPressAnchor])
            assertEquals("ö", o.longPress[o.longPressAnchor + 1])
            assertEquals(listOf("ō", "ô"), o.longPress.take(o.longPressAnchor))
        }
    }

    @Test
    fun otherKeysAnchorTheirFirstEntry() {
        assertEquals(0, key("g").longPressAnchor)
        assertEquals(0, key("ç").longPressAnchor)
        assertEquals(0, key("q").longPressAnchor)
    }

    @Test
    fun gOffersGBreveThenTheCedillaForm() {
        assertEquals(listOf("ğ", "ģ"), key("g").longPress)
    }

    @Test
    fun oAndGShowTheirDiacriticAsTheCornerHintWithOrWithoutTheNumberRow() {
        for (numberRow in listOf(false, true)) {
            assertEquals("ö", key("o", numberRow).hint)
            assertEquals("ğ", key("g", numberRow).hint)
        }
        // The other top-row keys keep the digit hint, and only while the number row is off.
        assertEquals("0", key("p").hint)
        assertEquals("1", key("q").hint)
        assertNull(key("p", numberRow = true).hint)
    }

    @Test
    fun cAndWStayBehindCedillaAndV() {
        assertEquals(listOf("c", "ć"), key("ç").longPress)
        assertEquals(listOf("w"), key("v").longPress)
    }

    @Test
    fun theTutuqIsInTheToolbarWithTheQuoteFamilyAndShiftDoesNotTouchIt() {
        val toolbar = requireNotNull(letters().toolbar).keys.filter { it.type == KeyType.LETTER }
        assertEquals(listOf("ö", "ğ", UzAlphabet.TUTUQ), toolbar.map { it.label })
        val tutuq = toolbar.last()
        assertEquals(CommonKeys.TUTUQ_QUOTE_FAMILY, tutuq.longPress)
        for (shift in ShiftState.entries) {
            assertEquals("$shift label", UzAlphabet.TUTUQ, tutuq.displayLabel(shift))
            assertEquals("$shift output", UzAlphabet.TUTUQ, tutuq.resolvedOutput(shift))
        }
        // The long-press row is re-cased on shift too; no quote glyph has a capital form.
        assertEquals(
            CommonKeys.TUTUQ_QUOTE_FAMILY,
            CommonKeys.TUTUQ_QUOTE_FAMILY.map { it.uppercase(Key.UZ_LOCALE) },
        )
    }

    @Test
    fun theOtherVariantsKeepTheirOwnRowsAndHints() {
        val others = LayoutVariant.entries - setOf(LayoutVariant.QWERTY_UZ, LayoutVariant.QWERTY_EN)
        for (variant in others) {
            val layout = UzAlphabet.layoutFor(variant)
            assertTrue("${variant.id} indents", layout.indents.isEmpty())
            assertTrue("${variant.id} hints", layout.hints.isEmpty())
            assertTrue("${variant.id} pinned", layout.pinnedLongPress.isEmpty())
            assertTrue("${variant.id} toolbar", layout.toolbarLetters.isEmpty())
        }
    }
}
