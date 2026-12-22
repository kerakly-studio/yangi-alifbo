package uz.yangialifbo.keyboard.ime

import android.text.InputType
import android.view.inputmethod.InputConnection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.model.ShiftState
import java.lang.reflect.Proxy

/** Double space types a period: the rules, and the behaviour against a fake editor. */
class DoubleSpacePeriodTest {

    // region rules

    @Test
    fun onlyPlainTextFieldsAllowIt() {
        assertTrue(DoubleSpacePeriod.isFieldAllowed(InputType.TYPE_CLASS_TEXT))
        assertTrue(DoubleSpacePeriod.isFieldAllowed(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES))
        assertTrue(DoubleSpacePeriod.isFieldAllowed(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE))
        assertFalse(DoubleSpacePeriod.isFieldAllowed(InputType.TYPE_NULL))
        assertFalse(DoubleSpacePeriod.isFieldAllowed(InputType.TYPE_CLASS_NUMBER))
        assertFalse(DoubleSpacePeriod.isFieldAllowed(InputType.TYPE_CLASS_PHONE))
    }

    @Test
    fun passwordUrlAndEmailFieldsAreOff() {
        for (variation in listOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_URI,
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
        )) {
            assertFalse("$variation", DoubleSpacePeriod.isFieldAllowed(InputType.TYPE_CLASS_TEXT or variation))
        }
    }

    @Test
    fun lettersDigitsAndClosingMarksCanEndASentence() {
        for (c in listOf('a', 'Z', 'ö', 'ğ', 'ʼ', 'я', '5', ')', ']', '}', '"', '\'', '»', '”', '’')) {
            assertTrue("$c", DoubleSpacePeriod.canEndSentence(c))
        }
    }

    @Test
    fun spacesPunctuationAndOpeningMarksCannot() {
        for (c in listOf(' ', '.', ',', '!', '?', ':', ';', '(', '[', '-', '\n')) {
            assertFalse("$c", DoubleSpacePeriod.canEndSentence(c))
        }
    }

    // endregion

    // region against a fake editor

    private class Editor(var text: String) {
        val connection: InputConnection = Proxy.newProxyInstance(
            InputConnection::class.java.classLoader,
            arrayOf(InputConnection::class.java),
        ) { _, method, args ->
            when (method.name) {
                "getTextBeforeCursor" -> text.takeLast(args[0] as Int)
                "commitText" -> {
                    text += args[0] as CharSequence
                    true
                }
                "deleteSurroundingText" -> {
                    text = text.dropLast(args[0] as Int)
                    true
                }
                // Sentence capitalisation, as a field with TYPE_TEXT_FLAG_CAP_SENTENCES asks for.
                "getCursorCapsMode" -> if (text.trimEnd().isEmpty() || text.endsWith(". ")) 1 else 0
                else -> when (method.returnType) {
                    java.lang.Boolean.TYPE -> true
                    Integer.TYPE -> 0
                    else -> null
                }
            }
        } as InputConnection
    }

    private var now = 10_000L

    private fun logic(
        editor: Editor,
        inputType: Int = InputType.TYPE_CLASS_TEXT,
        enabled: Boolean = true,
    ): InputLogic {
        val host = object : InputLogic.Host {
            override val inputConnection: InputConnection = editor.connection
            override val editorInfo = null
            override val inputType: Int = inputType
            override fun onInputStateChanged() = Unit
            override fun sendKey(keyCode: Int) = Unit
        }
        return InputLogic(host) { now }.also { it.doubleSpacePeriodEnabled = enabled }
    }

    private fun typeWord(logic: InputLogic, word: String) = word.forEach { logic.commitText(it.toString()) }

    @Test
    fun twoQuickSpacesAfterAWordBecomeAPeriodAndASpace() {
        val editor = Editor("")
        val logic = logic(editor)
        typeWord(logic, "salom")
        logic.commitSpace()
        now += 200
        logic.commitSpace()
        assertEquals("salom. ", editor.text)
    }

    @Test
    fun theNextLetterIsCapitalisedAfterTheReplacement() {
        val editor = Editor("")
        val logic = logic(editor)
        typeWord(logic, "salom")
        logic.commitSpace()
        // After a plain space mid-sentence nothing capitalises.
        assertEquals(ShiftState.OFF, logic.shiftState)
        now += 200
        logic.commitSpace()
        assertEquals(ShiftState.SHIFTED, logic.shiftState)
    }

    @Test
    fun aSlowSecondSpaceIsJustASpace() {
        val editor = Editor("")
        val logic = logic(editor)
        typeWord(logic, "salom")
        logic.commitSpace()
        now += DoubleSpacePeriod.WINDOW_MS + 1
        logic.commitSpace()
        assertEquals("salom  ", editor.text)
    }

    @Test
    fun theWindowIncludesItsEdge() {
        val editor = Editor("")
        val logic = logic(editor)
        typeWord(logic, "salom")
        logic.commitSpace()
        now += DoubleSpacePeriod.WINDOW_MS
        logic.commitSpace()
        assertEquals("salom. ", editor.text)
    }

    @Test
    fun aThirdSpaceDoesNotTypeAnotherPeriod() {
        val editor = Editor("")
        val logic = logic(editor)
        typeWord(logic, "salom")
        logic.commitSpace()
        now += 100
        logic.commitSpace()
        now += 100
        logic.commitSpace()
        assertEquals("salom.  ", editor.text)
        now += 100
        logic.commitSpace()
        assertEquals("salom.   ", editor.text)
    }

    @Test
    fun digitsAndClosingBracketsAndQuotesWork() {
        for ((word, expected) in listOf("5" to "5. ", "(ok)" to "(ok). ", "\"hi\"" to "\"hi\". ")) {
            val editor = Editor("")
            val logic = logic(editor)
            typeWord(logic, word)
            logic.commitSpace()
            now += 100
            logic.commitSpace()
            assertEquals(word, expected, editor.text)
        }
    }

    @Test
    fun aPunctuationMarkInFrontOfTheSpaceBlocksIt() {
        for (word in listOf("ha,", "ha.", "ha!", "ha?", "ha:", "(")) {
            val editor = Editor("")
            val logic = logic(editor)
            typeWord(logic, word)
            logic.commitSpace()
            now += 100
            logic.commitSpace()
            assertEquals(word, "$word  ", editor.text)
        }
    }

    @Test
    fun aSpaceAtTheStartOfTheFieldIsNotTurnedIntoAPeriod() {
        val editor = Editor("")
        val logic = logic(editor)
        logic.commitSpace()
        now += 100
        logic.commitSpace()
        assertEquals("  ", editor.text)
    }

    @Test
    fun anyOtherInputBetweenTheTwoSpacesResetsIt() {
        val editor = Editor("")
        val logic = logic(editor)
        typeWord(logic, "ab")
        logic.commitSpace()
        logic.commitText("c")
        now += 100
        logic.commitSpace()
        assertEquals("ab c ", editor.text)
    }

    @Test
    fun backspaceBetweenTheTwoSpacesResetsIt() {
        val editor = Editor("")
        val logic = logic(editor)
        typeWord(logic, "ab")
        logic.commitSpace()
        logic.deleteBackward() // removes the space
        now += 100
        logic.commitSpace()
        assertEquals("ab ", editor.text)
    }

    @Test
    fun passwordUrlAndEmailFieldsKeepTheTwoSpaces() {
        for (variation in listOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_URI,
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
        )) {
            val editor = Editor("")
            val logic = logic(editor, inputType = InputType.TYPE_CLASS_TEXT or variation)
            typeWord(logic, "ab")
            logic.commitSpace()
            now += 100
            logic.commitSpace()
            assertEquals("$variation", "ab  ", editor.text)
        }
    }

    @Test
    fun theSwitchTurnsItOff() {
        val editor = Editor("")
        val logic = logic(editor, enabled = false)
        typeWord(logic, "ab")
        logic.commitSpace()
        now += 100
        logic.commitSpace()
        assertEquals("ab  ", editor.text)
    }

    // endregion
}
