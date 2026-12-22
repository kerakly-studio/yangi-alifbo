package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.ime.hangul.HangulComposer

/** The Dubeolsik automaton: jamo in, syllable blocks out. */
class HangulComposerTest {

    private val composer = HangulComposer()

    /** Types every jamo and returns everything that was committed plus what is pending. */
    private fun type(vararg jamo: String): String {
        val committed = StringBuilder()
        for (key in jamo) committed.append(composer.input(key).committed)
        return committed.toString() + composer.composing
    }

    @Test
    fun aLoneConsonantStaysALoneConsonant() {
        assertEquals("ㄱ", type("ㄱ"))
    }

    @Test
    fun consonantPlusVowelFormsASyllable() {
        assertEquals("가", type("ㄱ", "ㅏ"))
    }

    @Test
    fun aTrailingConsonantClosesTheSyllable() {
        assertEquals("간", type("ㄱ", "ㅏ", "ㄴ"))
    }

    @Test
    fun theSpecExample() {
        // ㄱ + ㅏ -> 가, + ㄴ -> 간
        assertEquals("가", composer.input("ㄱ").let { composer.input("ㅏ") }.composing)
        assertEquals("간", composer.input("ㄴ").composing)
    }

    @Test
    fun twoConsonantsInARowAreTwoLetters() {
        assertEquals("ㄱㄴ", type("ㄱ", "ㄴ"))
    }

    @Test
    fun compoundVowelsMerge() {
        assertEquals("과", type("ㄱ", "ㅗ", "ㅏ"))
        composer.reset()
        assertEquals("위", type("ㅇ", "ㅜ", "ㅣ"))
    }

    @Test
    fun compoundFinalsMerge() {
        assertEquals("닭", type("ㄷ", "ㅏ", "ㄹ", "ㄱ"))
    }

    @Test
    fun aFinalMovesToTheNextSyllableWhenAVowelFollows() {
        // 간 + ㅏ -> 가나
        assertEquals("가나", type("ㄱ", "ㅏ", "ㄴ", "ㅏ"))
    }

    @Test
    fun aCompoundFinalSplitsWhenAVowelFollows() {
        // 닭 + ㅏ -> 달가
        assertEquals("달가", type("ㄷ", "ㅏ", "ㄹ", "ㄱ", "ㅏ"))
    }

    @Test
    fun aNewSyllableStartsWhenTheConsonantCannotClose() {
        // ㅃ is not a valid final, so it opens the next block.
        assertEquals("가빠", type("ㄱ", "ㅏ", "ㅃ", "ㅏ"))
    }

    @Test
    fun aVowelWithoutALeadConsonantStandsAlone() {
        assertEquals("ㅏ", type("ㅏ"))
    }

    @Test
    fun twoVowelsThatDoNotMergeSeparate() {
        assertEquals("가ㅓ", type("ㄱ", "ㅏ", "ㅓ"))
    }

    @Test
    fun backspacePeelsTheBlockApartOneJamoAtATime() {
        type("ㄱ", "ㅏ", "ㄴ")
        assertEquals("가", composer.backspace())
        assertEquals("ㄱ", composer.backspace())
        assertEquals("", composer.backspace())
        assertNull(composer.backspace())
    }

    @Test
    fun backspaceReducesACompoundFinalBeforeRemovingIt() {
        type("ㄷ", "ㅏ", "ㄹ", "ㄱ")
        assertEquals("달", composer.backspace())
        assertEquals("다", composer.backspace())
    }

    @Test
    fun backspaceReducesACompoundVowel() {
        type("ㄱ", "ㅗ", "ㅏ")
        assertEquals("고", composer.backspace())
    }

    @Test
    fun finishCommitsTheBlockAndClearsTheState() {
        type("ㅎ", "ㅏ", "ㄴ")
        assertTrue(composer.isComposing)
        assertEquals("한", composer.finish())
        assertFalse(composer.isComposing)
        assertEquals("", composer.composing)
    }

    @Test
    fun aWholeWordComposesCorrectly() {
        // 한국어
        assertEquals("한국어", type("ㅎ", "ㅏ", "ㄴ", "ㄱ", "ㅜ", "ㄱ", "ㅇ", "ㅓ"))
    }
}
