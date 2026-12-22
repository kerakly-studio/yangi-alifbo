package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The shrink-to-fit loop behind a key's label. [measure] simulates `Paint.measureText`
 * with a simple proportional model — each character costs `0.6 * size` px, close enough
 * to a real font to exercise the shrink behaviour without an Android runtime.
 */
class TextFitterTest {

    private fun measure(label: String, size: Float): Float = label.length * size * CHAR_WIDTH_FACTOR

    @Test
    fun aLabelThatAlreadyFitsKeepsItsStartingSize() {
        val size = TextFitter.fit("OK", 15f, availableWidth = 200f, minSize = 9f, step = 0.5f, measure = ::measure)
        assertEquals(15f, size, 0.01f)
    }

    @Test
    fun aWideLabelShrinksUntilItFits() {
        // "Keyingi" (7 chars) at 15sp would measure well past a narrow Enter key.
        val availableWidth = 60f
        val size = TextFitter.fit("Keyingi", 15f, availableWidth, minSize = 9f, step = 0.5f, measure = ::measure)
        assertTrue("shrunk below start", size < 15f)
        assertTrue("still within the floor", size >= 9f)
        assertTrue("now fits", measure("Keyingi", size) <= availableWidth + 0.01f)
    }

    @Test
    fun shrinkingStopsAtTheFloorEvenIfItStillDoesNotFit() {
        // An impossibly narrow key: the floor wins rather than looping forever.
        val size = TextFitter.fit("Confirmation", 15f, availableWidth = 1f, minSize = 9f, step = 0.5f, measure = ::measure)
        assertEquals(9f, size, 0.01f)
    }

    @Test
    fun everyKnownImeActionLabelFitsAWideEnoughKey() {
        // The Enter key is 1.5 units wide; this is a representative pixel budget for it
        // on a 360dp phone at the "normal" height preset.
        val enterKeyWidth = 140f
        for (label in listOf("Qidirish", "Keyingi", "Yubor", "Tayyor", "Boshlash", "Oldingi", "Search", "Done", "Next", "Send", "Go")) {
            val size = TextFitter.fit(label, 15f, enterKeyWidth, minSize = 9f, step = 0.5f, measure = ::measure)
            assertTrue("$label must fit", measure(label, size) <= enterKeyWidth + 0.01f)
            assertTrue("$label must stay legible", size >= 9f)
        }
    }

    @Test
    fun emptyLabelOrNonPositiveWidthReturnsTheStartingSizeUnchanged() {
        assertEquals(15f, TextFitter.fit("", 15f, 100f, 9f, 0.5f, ::measure), 0.01f)
        assertEquals(15f, TextFitter.fit("x", 15f, 0f, 9f, 0.5f, ::measure), 0.01f)
    }

    private companion object {
        const val CHAR_WIDTH_FACTOR = 0.6f
    }
}
