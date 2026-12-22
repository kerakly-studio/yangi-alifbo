package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.model.LayerState

/** Space on a symbol page: back to the letters only after a symbol was typed. */
class SymbolPageMemoryTest {

    private val letters = LayerState.LETTERS
    private val page1 = LayerState.SYMBOLS1
    private val page2 = LayerState.SYMBOLS2

    @Test
    fun aPageOpenedAndLeftUntouchedKeepsTheSpaceOnThePage() {
        val memory = SymbolPageMemory()
        memory.onLayerChanged(letters, page1)
        assertFalse(memory.returnsToLettersAfterSpace(page1))
    }

    @Test
    fun afterASymbolTheSpaceGoesBackToTheLetters() {
        val memory = SymbolPageMemory()
        memory.onLayerChanged(letters, page1)
        memory.onTextTyped(page1)
        assertTrue(memory.returnsToLettersAfterSpace(page1))
    }

    /** Enter asks the same question as the space bar and types nothing itself. */
    @Test
    fun enterOnAnUntouchedPageStaysAndAfterASymbolGoesBack() {
        val memory = SymbolPageMemory()
        memory.onLayerChanged(letters, page1)
        assertFalse(memory.returnsToLettersAfterSpace(page1))
        assertFalse(memory.returnsToLettersAfterSpace(page1))
        memory.onTextTyped(page1)
        assertTrue(memory.returnsToLettersAfterSpace(page1))
    }

    @Test
    fun theLettersLayerNeverReturnsAnywhere() {
        val memory = SymbolPageMemory()
        memory.onTextTyped(letters)
        assertFalse(memory.returnsToLettersAfterSpace(letters))
        // Text typed on the letters does not count for a later visit to the symbols.
        memory.onLayerChanged(letters, page1)
        assertFalse(memory.returnsToLettersAfterSpace(page1))
    }

    @Test
    fun movingBetweenTheTwoSymbolPagesKeepsTheMemory() {
        val memory = SymbolPageMemory()
        memory.onLayerChanged(letters, page1)
        memory.onTextTyped(page1)
        memory.onLayerChanged(page1, page2)
        assertTrue(memory.returnsToLettersAfterSpace(page2))
        // And an untouched second page after an untouched first one stays untouched.
        val fresh = SymbolPageMemory()
        fresh.onLayerChanged(letters, page1)
        fresh.onLayerChanged(page1, page2)
        assertFalse(fresh.returnsToLettersAfterSpace(page2))
    }

    @Test
    fun goingBackToTheLettersForgetsTheVisit() {
        val memory = SymbolPageMemory()
        memory.onLayerChanged(letters, page1)
        memory.onTextTyped(page1)
        memory.onLayerChanged(page1, letters)
        memory.onLayerChanged(letters, page1)
        assertFalse(memory.returnsToLettersAfterSpace(page1))
    }

    @Test
    fun aNewVisitStartsUntouchedEvenAfterATypedOne() {
        val memory = SymbolPageMemory()
        memory.onLayerChanged(letters, page1)
        memory.onTextTyped(page1)
        // Returned by the space: the layer change resets it.
        memory.onLayerChanged(page1, letters)
        memory.onLayerChanged(letters, page2)
        assertFalse(memory.returnsToLettersAfterSpace(page2))
    }

    @Test
    fun theSlideToASymbolLeavesNothingBehind() {
        // ?123 slide: the symbol page opens, the symbol is typed, the letters come back.
        val memory = SymbolPageMemory()
        memory.onLayerChanged(letters, page1)
        memory.onTextTyped(page1)
        memory.onLayerChanged(page1, letters)
        assertFalse(memory.returnsToLettersAfterSpace(letters))
        memory.onLayerChanged(letters, page1)
        assertFalse(memory.returnsToLettersAfterSpace(page1))
    }

    @Test
    fun aNewEditorForgetsTheOldVisit() {
        val memory = SymbolPageMemory()
        memory.onLayerChanged(letters, page1)
        memory.onTextTyped(page1)
        memory.reset()
        assertFalse(memory.returnsToLettersAfterSpace(page1))
    }
}
