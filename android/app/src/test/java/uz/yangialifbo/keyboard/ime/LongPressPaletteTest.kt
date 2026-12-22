package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Test
import uz.yangialifbo.keyboard.model.Key
import uz.yangialifbo.keyboard.model.KeyType

/** The pressed letter is in the palette, above the finger and selected (LAYOUT_SPEC.md, long press). */
class LongPressPaletteTest {

    @Test
    fun aLettersOwnLetterLeadsItsPaletteAndSitsAboveTheKey() {
        val e = Key(label = "e", longPress = listOf("é", "è", "ê"))
        val r = LongPressPalette.of(e, e.longPress, "e")
        assertEquals(listOf("e", "é", "è", "ê"), r.entries)
        assertEquals(0, r.anchor)
    }

    @Test
    fun aPinnedPaletteKeepsItsOrderAndTheLetterTakesTheAnchoredPlace() {
        // `o` on the default layout: ō ô 9 ö with the 9 above the key: now ō ô [o] 9 ö.
        val o = Key(label = "o", longPress = listOf("ō", "ô", "9", "ö"), longPressAnchor = 2)
        val r = LongPressPalette.of(o, o.longPress, "o")
        assertEquals(listOf("ō", "ô", "o", "9", "ö"), r.entries)
        assertEquals(2, r.anchor)
        assertEquals("o", r.entries[r.anchor])
    }

    @Test
    fun aLetterAlreadyInItsListIsNotRepeated() {
        val tutuq = Key(label = "ʼ", longPress = listOf("ʼ", "'", "‘"))
        val r = LongPressPalette.of(tutuq, tutuq.longPress, "ʼ")
        assertEquals(listOf("ʼ", "'", "‘"), r.entries)
        assertEquals(0, r.anchor)
    }

    @Test
    fun theLetterFollowsTheCasing() {
        val e = Key(label = "e", longPress = listOf("é"))
        val r = LongPressPalette.of(e, listOf("É"), "E")
        assertEquals(listOf("E", "É"), r.entries)
    }

    @Test
    fun anythingButALetterKeepsItsListAndAnchor() {
        val comma = Key(label = ",", type = KeyType.COMMA, longPress = listOf(":", ";", "-", "."), longPressAnchor = 3)
        val r = LongPressPalette.of(comma, comma.longPress, ",")
        assertEquals(comma.longPress, r.entries)
        assertEquals(3, r.anchor)
        val digit = Key(label = "1", top = "!", longPress = listOf("¹"))
        assertEquals(listOf("¹"), LongPressPalette.of(digit, digit.longPress, "1").entries)
        val dollar = Key(label = "$", longPress = listOf("$", "€"))
        assertEquals(listOf("$", "€"), LongPressPalette.of(dollar, dollar.longPress, "$").entries)
    }

    @Test
    fun aKeyWithoutAlternativesOpensNothing() {
        val a = Key(label = "a")
        assertEquals(emptyList<String>(), LongPressPalette.of(a, emptyList(), "a").entries)
    }
}
