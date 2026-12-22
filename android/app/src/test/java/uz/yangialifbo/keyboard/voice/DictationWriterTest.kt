package uz.yangialifbo.keyboard.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DictationWriterTest {

    /** A field with a caret at its end: frozen text plus the composing text behind it. */
    private class FakeField(var frozen: String = "") : DictationField {
        var underlined = ""
        var finishes = 0
        val text get() = frozen + underlined
        override fun charBeforeCaret(): Char? = text.lastOrNull()
        override fun setComposing(text: String) { underlined = text }
        override fun finishComposing() { frozen += underlined; underlined = ""; finishes++ }
    }

    private fun w(text: String, join: Boolean = false) = VoiceRecognizer.Word(text, join)
    private fun words(vararg t: String) = t.map { w(it) }

    @Test fun openWordsAreComposingAndReplacedOnEveryUpdate() {
        val f = FakeField()
        val d = DictationWriter(f)
        d.update(emptyList(), words("Salom"))
        assertEquals("Salom", f.underlined)
        d.update(emptyList(), words("Salom", "dunyo"))
        assertEquals("Salom dunyo", f.underlined)
        assertEquals("", f.frozen)
        assertTrue(d.isOpen)
    }

    @Test fun aClosedSentenceIsFrozenAndTheNextOneStartsNewAfterASpace() {
        val f = FakeField()
        val d = DictationWriter(f)
        d.update(emptyList(), words("Salom", "dunyo"))
        d.update(words("Salom", "dunyo."), emptyList())
        assertEquals("Salom dunyo.", f.frozen)
        assertEquals("", f.underlined)
        assertFalse(d.isOpen)
        d.update(emptyList(), words("Men"))
        assertEquals("Salom dunyo. Men", f.text)
        d.update(words("Men", "yozaman."), emptyList())
        assertEquals("Salom dunyo. Men yozaman.", f.frozen)
        assertEquals(2, f.finishes)
    }

    @Test fun commitAndNewOpenWordsInOneUpdate() {
        val f = FakeField()
        val d = DictationWriter(f)
        d.update(words("Bir", "gap."), words("Ikkinchi"))
        assertEquals("Bir gap.", f.frozen)
        assertEquals(" Ikkinchi", f.underlined)
    }

    @Test fun spaceBeforeOnlyAfterALetterDigitOrClauseEnd() {
        fun typedThen(before: String): String {
            val f = FakeField(before)
            DictationWriter(f).update(emptyList(), words("so'z"))
            return f.text
        }
        assertEquals("salom so'z", typedThen("salom"))
        assertEquals("5 so'z", typedThen("5"))
        assertEquals("Salom, so'z", typedThen("Salom,"))
        assertEquals("salom so'z", typedThen("salom "))
        assertEquals("a\nso'z", typedThen("a\n"))
        assertEquals("so'z", typedThen(""))
        assertEquals("(so'z", typedThen("("))
    }

    @Test fun aJoinedWordGetsNoSpace() {
        val f = FakeField("salom")
        DictationWriter(f).update(emptyList(), listOf(w(",", join = true)))
        assertEquals("salom,", f.text)
    }

    @Test fun freezeKeepsWhatIsComposing() {
        val f = FakeField()
        val d = DictationWriter(f)
        d.update(emptyList(), words("yarim", "gap"))
        d.freeze()
        assertEquals("yarim gap", f.frozen)
        assertEquals("", f.underlined)
        assertFalse(d.isOpen)
        // Nothing open: freezing again does nothing.
        d.freeze()
        assertEquals(1, f.finishes)
    }

    @Test fun unchangedOpenWordsLeaveTheFieldAlone() {
        val f = FakeField()
        val d = DictationWriter(f)
        d.update(emptyList(), words("a"))
        f.underlined = "a"
        d.update(emptyList(), null)
        assertEquals("a", f.underlined)
    }

    @Test fun openWordsThatVanishClearTheComposingText() {
        val f = FakeField("x")
        val d = DictationWriter(f)
        d.update(emptyList(), words("a"))
        d.update(emptyList(), emptyList())
        assertEquals("x", f.text)
        assertFalse(d.isOpen)
    }

    @Test fun theLastWordsCommittedAtFinishReplaceTheOpenOnes() {
        val f = FakeField()
        val d = DictationWriter(f)
        d.update(emptyList(), words("tugatilmagan", "gap"))
        d.update(words("tugatilmagan", "gap."), null)
        assertEquals("tugatilmagan gap.", f.frozen)
        d.freeze()
        assertEquals(1, f.finishes)
    }
}
