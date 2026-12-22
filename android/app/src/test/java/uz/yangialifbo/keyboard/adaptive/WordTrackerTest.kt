package uz.yangialifbo.keyboard.adaptive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class WordTrackerTest {

    private val words = ArrayList<String>()
    private val undone = ArrayList<String>()
    private var now = 1_000L
    private lateinit var tracker: WordTracker

    @Before
    fun setUp() {
        tracker = WordTracker(
            object : WordTracker.Listener {
                override fun onWord(word: String) { words += word }
                override fun onWordUndone(word: String) { undone += word }
            },
            clock = { now },
        )
        tracker.resync("", "")
    }

    private fun type(text: String) = text.forEach { tracker.onText(it.toString()) }

    @Test
    fun aWordIsReportedWhenASpaceCloses() {
        type("yaxshi")
        assertEquals("yaxshi", tracker.prefix)
        assertEquals(emptyList<String>(), words)
        tracker.onSpace()
        assertEquals(listOf("yaxshi"), words)
        assertEquals("", tracker.prefix)
    }

    @Test
    fun prefixGrowsLetterByLetter() {
        assertEquals("", tracker.prefix)
        tracker.onText("y")
        assertEquals("y", tracker.prefix)
        tracker.onText("a")
        assertEquals("ya", tracker.prefix)
    }

    @Test
    fun capitalsAreLowered() {
        type("Özbek")
        tracker.onSpace()
        type("ŞİR")
        tracker.onSeparator()
        assertEquals(listOf("özbek", "şir"), words)
    }

    @Test
    fun apostropheFamilyBecomesTutukAndTrailingOnesAreDropped() {
        type("a'lo")
        tracker.onSpace()
        type("sanʻat")
        tracker.onSpace()
        type("ma’no")
        tracker.onSpace()
        type("salom'")
        tracker.onSpace()
        assertEquals(listOf("aʼlo", "sanʼat", "maʼno", "salom"), words)
    }

    @Test
    fun anApostropheBeforeALetterIsAQuoteNotPartOfTheWord() {
        tracker.onText("'")
        type("salom")
        tracker.onSpace()
        assertEquals(listOf("salom"), words)
    }

    @Test
    fun punctuationHyphenAndEmojiEndWords() {
        type("salom")
        tracker.onText(",")
        type("ona")
        tracker.onText("-")
        type("bola")
        tracker.onText("😀")
        type("kitob")
        tracker.onText("!")
        assertEquals(listOf("salom", "ona", "bola", "kitob"), words)
    }

    @Test
    fun aDigitInsideAWordKeepsItOut() {
        type("ab1")
        assertNull(tracker.prefix)
        type("cd")
        tracker.onSpace()
        assertEquals(emptyList<String>(), words)
        type("salom")
        tracker.onSpace()
        assertEquals(listOf("salom"), words)
    }

    @Test
    fun backspaceLeavesOnlyTheFinalForm() {
        type("yaxsz")
        tracker.onBackspace()
        type("hi")
        assertEquals("yaxshi", tracker.prefix)
        tracker.onSpace()
        assertEquals(listOf("yaxshi"), words)
    }

    @Test
    fun nothingIsKnownBeforeTheFirstSeparator() {
        val fresh = WordTracker(object : WordTracker.Listener {
            override fun onWord(word: String) { words += word }
            override fun onWordUndone(word: String) { undone += word }
        }, clock = { now })
        fresh.onText("a")
        assertNull(fresh.prefix)
        fresh.onText("b")
        fresh.onSpace()
        assertEquals(emptyList<String>(), words)
        assertEquals("", fresh.prefix)
        fresh.onText("x")
        fresh.onText("y")
        fresh.onSpace()
        assertEquals(listOf("xy"), words)
    }

    @Test
    fun backspaceOverAnotherSeparatorMakesTheStateUnknown() {
        type("salom")
        tracker.onText(",")
        tracker.onBackspace()
        assertNull(tracker.prefix)
        type("abc")
        tracker.onSpace()
        assertEquals(listOf("salom"), words)
        assertEquals("", tracker.prefix)
    }

    @Test
    fun backspaceOverTheSpaceReopensTheWord() {
        type("salom")
        tracker.onSpace()
        tracker.onBackspace()
        assertEquals("salom", tracker.prefix)
        type("lar")
        tracker.onSpace()
        assertEquals(listOf("salom", "salomlar"), words)
        assertEquals(listOf("salom"), undone)
    }

    @Test
    fun aReopenedWordTypedAgainUnchangedIsNotCountedTwice() {
        type("salom")
        tracker.onSpace()
        tracker.onBackspace()
        tracker.onSpace()
        assertEquals(listOf("salom"), words)
        assertEquals(emptyList<String>(), undone)
    }

    @Test
    fun deletingTheWholeWordSoonAfterTakesItBack() {
        type("salom")
        tracker.onSpace()
        repeat(6) { tracker.onBackspace() }
        assertEquals(listOf("salom"), undone)
        assertEquals("", tracker.prefix)
    }

    @Test
    fun theSpaceBackspaceWindowExpires() {
        type("salom")
        tracker.onSpace()
        now += WordTracker.UNDO_WINDOW_MS + 1
        tracker.onBackspace()
        assertNull(tracker.prefix)
        type("abc")
        tracker.onSpace()
        assertEquals(listOf("salom"), words)
        assertEquals(emptyList<String>(), undone)
    }

    @Test
    fun deleteWordSoonAfterTakesTheWordBack() {
        type("salom")
        tracker.onSpace()
        tracker.onDeleteWord()
        assertEquals(listOf("salom"), undone)
        assertEquals("", tracker.prefix)
        type("dunyo")
        tracker.onSpace()
        assertEquals(listOf("salom", "dunyo"), words)
    }

    @Test
    fun deleteWordLaterOrAfterSeveralSpacesInvalidates() {
        type("salom")
        tracker.onSpace()
        now += WordTracker.UNDO_WINDOW_MS + 1
        tracker.onDeleteWord()
        assertNull(tracker.prefix)
        assertEquals(emptyList<String>(), undone)
    }

    @Test
    fun deleteWordInTheMiddleOfTypingStartsFresh() {
        type("sal")
        tracker.onDeleteWord()
        assertEquals("", tracker.prefix)
        type("kitob")
        tracker.onSpace()
        assertEquals(listOf("kitob"), words)
    }

    @Test
    fun aSecondSpaceCannotBeReopened() {
        type("salom")
        tracker.onSpace()
        tracker.onSpace()
        tracker.onBackspace()
        assertNull(tracker.prefix)
    }

    @Test
    fun invalidateDropsThePrefix() {
        type("sal")
        tracker.invalidate()
        assertNull(tracker.prefix)
        type("om")
        tracker.onSpace()
        assertEquals(emptyList<String>(), words)
    }

    @Test
    fun resyncGivesAPrefixButNeverLearnsThatWord() {
        tracker.resync("Men yax", "")
        assertEquals("yax", tracker.prefix)
        type("shi")
        tracker.onSpace()
        assertEquals(emptyList<String>(), words)
        type("kitob")
        tracker.onSpace()
        assertEquals(listOf("kitob"), words)
    }

    @Test
    fun resyncAtASentenceStartIsAFreshWord() {
        tracker.resync("Salom. ", "")
        assertEquals("", tracker.prefix)
        type("dunyo")
        tracker.onSpace()
        assertEquals(listOf("dunyo"), words)
    }

    @Test
    fun resyncInsideAWordOrAfterDigitsIsUnknown() {
        tracker.resync("yax", "shi")
        assertNull(tracker.prefix)
        tracker.resync("abc123", "")
        assertNull(tracker.prefix)
        tracker.resync("a", "'b")
        assertNull(tracker.prefix)
    }

    @Test
    fun resyncKeepsAnApostropheBetweenLetters() {
        tracker.resync("ma'", "")
        assertEquals("maʼ", tracker.prefix)
        tracker.resync("ma'n", "")
        assertEquals("maʼn", tracker.prefix)
    }

    @Test
    fun whenDisabledNothingIsTrackedOrLearned() {
        tracker.enabled = false
        type("salom")
        tracker.onSpace()
        assertNull(tracker.prefix)
        assertEquals(emptyList<String>(), words)
        tracker.enabled = true
        assertNull(tracker.prefix)
    }

    @Test
    fun otherScriptsAreNeverLearned() {
        type("салом")
        tracker.onSpace()
        type("مرحبا")
        tracker.onSpace()
        assertEquals(emptyList<String>(), words)
    }

    @Test
    fun shortLongAndMashedWordsAreSkipped() {
        type("a")
        tracker.onSpace()
        type("kkkk")
        tracker.onSpace()
        type("ab".repeat(13))
        tracker.onSpace()
        assertEquals(emptyList<String>(), words)
    }

    @Test
    fun aVeryLongRunLosesTheState() {
        type("a".repeat(40))
        assertNull(tracker.prefix)
        tracker.onSpace()
        assertEquals(emptyList<String>(), words)
    }

    @Test
    fun theSameWordIsCountedAtMostFiveTimesAMinute() {
        repeat(8) {
            type("salom")
            tracker.onSpace()
        }
        assertEquals(5, words.size)
        now += 61_000
        type("salom")
        tracker.onSpace()
        assertEquals(6, words.size)
    }
}
