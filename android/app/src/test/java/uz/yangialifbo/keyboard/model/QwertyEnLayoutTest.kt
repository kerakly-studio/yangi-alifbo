package uz.yangialifbo.keyboard.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** `qwerty_en`: Gboard's English rows, the new letters behind their old ones. */
class QwertyEnLayoutTest {

    private val layout = UzAlphabet.lettersLayout(LayoutVariant.QWERTY_EN, numberRow = false)

    private fun key(label: String): Key = layout.rows.flatMap { it.keys }.first { it.label == label }

    @Test
    fun theRowsArePlainQwertyAndTheSecondIsCentred() {
        assertEquals(
            listOf(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                listOf("z", "x", "c", "v", "b", "n", "m"),
            ),
            UzAlphabet.rowsOf(LayoutVariant.QWERTY_EN),
        )
        assertEquals(listOf(10, 11, 9, 6), layout.rows.map { it.keys.size })
        assertEquals(KeyType.SPACER, layout.rows[1].keys.first().type)
        assertEquals(KeyType.SPACER, layout.rows[1].keys.last().type)
    }

    @Test
    fun theNewLettersHideBehindTheirOldOnes() {
        for ((base, new) in listOf("s" to "ş", "c" to "ç", "g" to "ğ", "o" to "ö")) {
            assertEquals(base, new, key(base).hint)
            assertTrue(base, new in key(base).longPress)
        }
        // `o` keeps the variants and the digit it has on qwerty_uz.
        assertEquals(listOf("ō", "ô", "9", "ö"), key("o").longPress)
    }

    @Test
    fun thereIsNoApostropheKeyAndNoLettersInTheToolbar() {
        assertTrue(layout.rows.flatMap { it.keys }.none { it.label == UzAlphabet.APOSTROPHE || it.label == UzAlphabet.TUTUQ })
        val toolbar = ToolbarBuilder.build(UzAlphabet.layoutFor(LayoutVariant.QWERTY_EN))
        assertTrue(toolbar.keys.none { it.type == KeyType.LETTER })
        assertEquals(26, UzAlphabet.layoutFor(LayoutVariant.QWERTY_EN).letters.size)
    }

    @Test
    fun withSuggestionsOnThePhoneHasOneRowLikeGboard() {
        val page = KeyboardLayouts.of(
            LayerState.LETTERS, Languages.UZ_NEW, LayoutVariant.QWERTY_EN, suggestionsEnabled = true,
        )
        assertEquals(null, page.upperToolbar)
        val types = page.toolbar!!.keys.map { it.type }
        assertEquals(listOf(KeyType.EMOJI_PICKER, KeyType.CLIPBOARD), listOf(types.first(), types.last()))
        assertEquals(10f, page.toolbar!!.totalWeight, 0.01f)
        val pad = KeyboardLayouts.of(
            LayerState.LETTERS, Languages.UZ_NEW, LayoutVariant.QWERTY_EN, fieldKind = FieldKind.NUMBER, suggestionsEnabled = true,
        )
        assertEquals(page.heightUnits, pad.heightUnits, 0.001f)
        // The other layouts keep their strip above the toolbar.
        val uz = KeyboardLayouts.of(LayerState.LETTERS, Languages.UZ_NEW, LayoutVariant.QWERTY_UZ, suggestionsEnabled = true)
        assertTrue(uz.upperToolbar != null)
    }

    @Test
    fun theTabletPagesKeepTheNewLettersOnLongPress() {
        for (screen in listOf(ScreenClass.MEDIUM, ScreenClass.LARGE)) {
            val page = KeyboardLayouts.of(
                LayerState.LETTERS, Languages.UZ_NEW, LayoutVariant.QWERTY_EN, numberRowEnabled = false, screen = screen,
            )
            val keys = page.rows.flatMap { it.keys }
            for ((base, new) in listOf("s" to "ş", "c" to "ç", "g" to "ğ", "o" to "ö")) {
                assertTrue("$screen $base", new in keys.first { it.label == base }.longPress)
            }
            assertTrue("$screen weights", keys.all { it.weight > 0f })
        }
    }
}
