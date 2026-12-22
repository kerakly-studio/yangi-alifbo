package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.ime.SymbolPeek.Release

/** Press ?123, slide onto a symbol, lift: type it and go back to the letters. */
class SymbolPeekTest {

    private val minTravel = 28f

    private fun peek(eligible: Boolean = true) = SymbolPeek().apply { begin(eligible) }

    @Test
    fun aPlainTapIsNotAPeekSoTheSymbolPageStaysOpen() {
        val peek = peek()
        assertFalse(peek.isPeeking)
        assertEquals(Release.NONE, peek.onRelease(overSymbol = false))
    }

    @Test
    fun slidingOntoAnotherKeyFarEnoughOpensTheSymbolPageOnce() {
        val peek = peek()
        assertTrue(peek.onMove(travelled = 60f, minTravel = minTravel, overOtherKey = true))
        assertTrue(peek.isPeeking)
        // Further moves do not ask for the page again.
        assertFalse(peek.onMove(travelled = 90f, minTravel = minTravel, overOtherKey = true))
    }

    @Test
    fun aSmallDriftIsStillATap() {
        val peek = peek()
        assertFalse(peek.onMove(travelled = 10f, minTravel = minTravel, overOtherKey = true))
        assertFalse(peek.isPeeking)
        assertEquals(Release.NONE, peek.onRelease(overSymbol = false))
    }

    @Test
    fun movingFarButStayingOnTheSameKeyIsNotAPeek() {
        val peek = peek()
        assertFalse(peek.onMove(travelled = 60f, minTravel = minTravel, overOtherKey = false))
        assertFalse(peek.isPeeking)
    }

    @Test
    fun liftingOverASymbolTypesItAndReturns() {
        val peek = peek()
        peek.onMove(60f, minTravel, overOtherKey = true)
        assertEquals(Release.TYPE_AND_RETURN, peek.onRelease(overSymbol = true))
        assertFalse(peek.isPeeking)
    }

    @Test
    fun liftingOverAFunctionKeyOrNothingJustReturns() {
        val peek = peek()
        peek.onMove(60f, minTravel, overOtherKey = true)
        assertEquals(Release.RETURN, peek.onRelease(overSymbol = false))
    }

    @Test
    fun onlyTheLetterLayersSymbolsKeyCanStartAPeek() {
        val peek = peek(eligible = false)
        assertFalse(peek.isCandidate)
        assertFalse(peek.onMove(60f, minTravel, overOtherKey = true))
        assertEquals(Release.NONE, peek.onRelease(overSymbol = true))
    }

    @Test
    fun aCancelledPeekPutsTheLettersBack() {
        val peek = peek()
        peek.onMove(60f, minTravel, overOtherKey = true)
        assertTrue(peek.cancel())
        assertFalse(peek.isPeeking)
    }

    @Test
    fun aCancelledTapNeedsNoUndo() {
        assertFalse(peek().cancel())
    }

    @Test
    fun theNextPressStartsFresh() {
        val peek = peek()
        peek.onMove(60f, minTravel, overOtherKey = true)
        peek.onRelease(overSymbol = true)
        peek.begin(eligible = true)
        assertTrue(peek.isCandidate)
        assertFalse(peek.isPeeking)
    }
}
