package uz.yangialifbo.keyboard.adaptive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the suggestions read from the tracker: the spelling, the word before it, the pairs. */
class TypedWordTest {

    private val words = ArrayList<String>()
    private val pairs = ArrayList<String>()
    private val tracker = WordTracker(
        object : WordTracker.Listener {
            override fun onWord(word: String) {
                words += word
            }

            override fun onWordUndone(word: String) {
                words -= word
            }

            override fun onPair(previous: String, word: String) {
                pairs += "$previous $word"
            }
        },
    )

    private fun type(text: String) {
        for (c in text) if (c == ' ') tracker.onSpace() else tracker.onText(c.toString())
    }

    private fun start() = tracker.resync("", "")

    @Test
    fun theSpellingKeepsCaseAndApostrophes() {
        start()
        type("O'zbek")
        assertEquals("O'zbek", tracker.typed)
        assertEquals("oʼzbek", tracker.prefix)
        assertTrue(tracker.typedFromStart)
        tracker.onBackspace()
        assertEquals("O'zbe", tracker.typed)
    }

    @Test
    fun theWordBeforeStaysOnlyAcrossSpaces() {
        start()
        type("men ")
        assertEquals("men", tracker.previous)
        type(" ")
        assertEquals("men", tracker.previous)
        type("ham, ")
        assertNull(tracker.previous)
        type("bor")
        tracker.onSeparator()
        assertNull(tracker.previous)
    }

    @Test
    fun neighbouringWordsAreAPair() {
        start()
        type("men ham bor. sen ")
        assertEquals(listOf("men ham", "ham bor"), pairs)
    }

    @Test
    fun theCaretBehindSpacesFindsTheWordBefore() {
        tracker.resync("salom men ", "")
        assertEquals("men", tracker.previous)
        assertEquals("", tracker.typed)
        tracker.resync("men Sa", "")
        assertEquals("men", tracker.previous)
        assertEquals("Sa", tracker.typed)
        assertFalse(tracker.typedFromStart)
        tracker.resync("salom. ", "")
        assertNull(tracker.previous)
    }

    @Test
    fun aReplacementIsWhatGetsLearned() {
        start()
        type("men yaxshi")
        tracker.replace("yaxşi")
        tracker.onSpace()
        assertEquals(listOf("men", "yaxşi"), words)
        assertEquals("yaxşi", tracker.previous)
    }

    @Test
    fun takingAReplacementBackForgetsItAndReopensTheWord() {
        start()
        type("men shahar")
        tracker.replace("şahar")
        tracker.onSpace()
        tracker.revert("shahar")
        assertEquals(listOf("men"), words)
        assertEquals("shahar", tracker.typed)
        assertEquals("men", tracker.previous)
        tracker.onSpace()
        assertEquals(listOf("men", "shahar"), words)
    }

    @Test
    fun takingBackBehindPunctuationClosesTheOriginalAtOnce() {
        start()
        type("shahar")
        tracker.replace("şahar")
        tracker.onText(",")
        tracker.revert("shahar")
        tracker.onText(",")
        assertEquals(listOf("shahar"), words)
        assertEquals("", tracker.typed)
        assertNull(tracker.previous)
    }

    @Test
    fun deletingBackOverTheSpaceBringsTheContextBack() {
        start()
        type("men ham ")
        tracker.onBackspace()
        assertEquals("ham", tracker.typed)
        assertEquals("men", tracker.previous)
    }

    @Test
    fun nothingIsKnownWhileDisabled() {
        start()
        type("men ")
        tracker.enabled = false
        assertNull(tracker.typed)
        assertNull(tracker.previous)
    }
}
