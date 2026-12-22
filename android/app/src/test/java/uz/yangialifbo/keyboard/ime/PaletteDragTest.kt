package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.ime.PaletteDrag.Release

/** What lifting the finger does to a long-press palette. */
class PaletteDragTest {

    private val threshold = 4f

    private fun drag() = PaletteDrag().apply { start(100f, 100f) }

    @Test
    fun aStillFingerOnTheEmojiKeyPinsThePaletteInsteadOfTypingTheFirstEmoji() {
        val drag = drag()
        drag.update(101f, 99f, threshold) // finger jitter inside the threshold
        assertFalse(drag.moved)
        assertEquals(Release.PIN, drag.releaseAction(pinnable = true))
    }

    @Test
    fun aSlideOnTheEmojiKeyPicksTheSelectedEmoji() {
        val drag = drag()
        drag.update(160f, 70f, threshold)
        assertTrue(drag.moved)
        assertEquals(Release.COMMIT, drag.releaseAction(pinnable = true))
    }

    @Test
    fun aStillFingerOnAnOrdinaryKeyStillCommitsTheFirstVariant() {
        val drag = drag()
        assertEquals(Release.COMMIT, drag.releaseAction(pinnable = false))
    }

    @Test
    fun aSlideThatComesBackStillCountsAsAPick() {
        val drag = drag()
        drag.update(180f, 100f, threshold)
        drag.update(100f, 100f, threshold)
        assertTrue(drag.moved)
        assertEquals(Release.COMMIT, drag.releaseAction(pinnable = true))
    }

    @Test
    fun startingAgainForgetsAnEarlierSlide() {
        val drag = drag()
        drag.update(180f, 100f, threshold)
        drag.start(10f, 10f)
        assertFalse(drag.moved)
        assertEquals(Release.PIN, drag.releaseAction(pinnable = true))
    }

    @Test
    fun theThresholdIsMeasuredOnEitherAxis() {
        assertTrue(drag().apply { update(100f, 105f, threshold) }.moved)
        assertTrue(drag().apply { update(95f, 100f, threshold) }.moved)
        assertFalse(drag().apply { update(104f, 96f, threshold) }.moved)
    }
}
