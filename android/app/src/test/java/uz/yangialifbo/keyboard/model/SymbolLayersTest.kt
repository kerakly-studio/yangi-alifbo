package uz.yangialifbo.keyboard.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The two `?123` pages, laid out like the iPhone's. */
class SymbolLayersTest {

    private fun labels(row: KeyRow): List<String> = row.keys.map { it.label }

    @Test
    fun pageOneRows() {
        val rows = SymbolLayers.page1().rows
        assertEquals(listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"), labels(rows[0]))
        assertEquals(listOf("-", "/", ":", ";", "(", ")", "$", "&", "@", "\""), labels(rows[1]))
        assertEquals(listOf("#+=", ".", ",", "?", "!", "ʼ", ""), labels(rows[2]))
        assertEquals(4, rows.size)
    }

    @Test
    fun pageTwoRows() {
        val rows = SymbolLayers.page2().rows
        assertEquals(listOf("[", "]", "{", "}", "#", "%", "^", "*", "+", "="), labels(rows[0]))
        assertEquals(listOf("_", "\\", "|", "~", "<", ">", "€", "£", "¥", "•"), labels(rows[1]))
        assertEquals(listOf("123", ".", ",", "?", "!", "ʼ", ""), labels(rows[2]))
        assertEquals(4, rows.size)
    }

    @Test
    fun theApostropheIsTheTutuqAndTheFiveMarksAreWiderThanALetter() {
        for (page in listOf(SymbolLayers.page1(), SymbolLayers.page2())) {
            val row = page.rows[2]
            assertEquals(UzAlphabet.TUTUQ, row.keys[5].label)
            val marks = row.keys.subList(1, 6)
            assertTrue(marks.all { it.weight > Key.WEIGHT_NORMAL })
            assertEquals(10f, row.keys.sumOf { it.weight.toDouble() }.toFloat(), 0.001f)
        }
    }

    @Test
    fun longPressPalettesStartWithTheKeyItself() {
        val keys = (SymbolLayers.page1().rows + SymbolLayers.page2().rows).flatMap { it.keys }
        fun palette(label: String) = keys.first { it.label == label && it.type == KeyType.LETTER }.longPress
        assertEquals(listOf(".", "…"), palette("."))
        assertEquals(listOf("?", "¿"), palette("?"))
        assertEquals(listOf("!", "¡"), palette("!"))
        assertEquals(listOf("ʼ", "'", "‘", "’", "‚"), palette("ʼ"))
        assertEquals(listOf("\"", "“", "”", "„", "«", "»"), palette("\""))
        assertEquals(listOf("-", "–", "—", "•"), palette("-"))
        assertEquals(listOf("$", "€", "£", "¥", "₽", "₸", "₹", "¢"), palette("$"))
        assertEquals(listOf("0", "°"), palette("0"))
        for (key in keys.filter { it.type == KeyType.LETTER && it.longPress.isNotEmpty() }) assertEquals(key.label, key.longPress.first())
    }

    @Test
    fun theLetterLayersCommaPaletteIsUnchanged() {
        val comma = SymbolLayers.page1().rows.last().keys.first { it.type == KeyType.PUNCTUATION }
        assertEquals(CommonKeys.COMMA_VARIANTS, comma.longPress)
    }

    @Test
    fun rowCountMatchesTheLetterLayerWithAndWithoutTheNumberRow() {
        for (numberRow in listOf(false, true)) {
            val letters = KeyboardLayouts.of(LayerState.LETTERS, Languages.UZ_NEW, LayoutVariant.QWERTY_UZ, numberRow).rows.size
            assertEquals(letters, SymbolLayers.page1(numberRow = numberRow).rows.size)
            assertEquals(letters, SymbolLayers.page2(numberRow = numberRow).rows.size)
        }
    }

    @Test
    fun onlyApostrophesBringTheLettersBack() {
        for (a in listOf("ʼ", "'", "‘", "’", "‚")) assertTrue(a, SymbolLayers.returnsToLetters(a))
        for (a in listOf(".", ",", "\"", "1", "-")) assertTrue(a, !SymbolLayers.returnsToLetters(a))
    }
}
