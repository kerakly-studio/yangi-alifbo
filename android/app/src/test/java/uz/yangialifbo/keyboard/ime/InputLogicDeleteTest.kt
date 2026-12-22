package uz.yangialifbo.keyboard.ime

import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

/**
 * Backspace against a fake editor: whole emoji, the selection and the Korean block in
 * progress keep working side by side.
 */
class InputLogicDeleteTest {

    /** An [InputConnection] over a plain string, recording what the logic asks of it. */
    private class FakeEditor(var text: String, var selected: String? = null) {
        val calls = ArrayList<String>()

        val connection: InputConnection = Proxy.newProxyInstance(
            InputConnection::class.java.classLoader,
            arrayOf(InputConnection::class.java),
        ) { _, method, args ->
            when (method.name) {
                "getTextBeforeCursor" -> text.takeLast(args[0] as Int)
                "getSelectedText" -> selected
                "deleteSurroundingText" -> {
                    val units = args[0] as Int
                    calls += "delete:$units"
                    text = text.dropLast(units)
                    true
                }
                "deleteSurroundingTextInCodePoints" -> {
                    calls += "deleteCodePoints"
                    true
                }
                "commitText" -> {
                    calls += "commit:${args[0]}"
                    true
                }
                "setComposingText" -> {
                    calls += "compose:${args[0]}"
                    true
                }
                "finishComposingText" -> {
                    calls += "finish"
                    true
                }
                else -> when (method.returnType) {
                    java.lang.Boolean.TYPE -> false
                    Integer.TYPE -> 0
                    else -> null
                }
            }
        } as InputConnection
    }

    private fun logic(editor: FakeEditor, hangul: Boolean = false): InputLogic {
        val host = object : InputLogic.Host {
            override val inputConnection: InputConnection = editor.connection
            override val editorInfo: EditorInfo? = null
            override fun onInputStateChanged() = Unit
            override fun sendKey(keyCode: Int) = Unit
        }
        return InputLogic(host).also { it.composesHangul = hangul }
    }

    @Test
    fun oneBackspaceRemovesAWholeFamilyEmoji() {
        val editor = FakeEditor("hi 👨‍👩‍👧‍👦")
        logic(editor).deleteBackward()
        assertEquals("hi ", editor.text)
        assertEquals(listOf("delete:11"), editor.calls)
    }

    @Test
    fun oneBackspaceRemovesAWholeFlag() {
        val editor = FakeEditor("🇺🇿🇺🇿")
        logic(editor).deleteBackward()
        assertEquals("🇺🇿", editor.text)
    }

    @Test
    fun oneBackspaceRemovesASkinToneEmoji() {
        val editor = FakeEditor("ok 👍🏽")
        logic(editor).deleteBackward()
        assertEquals("ok ", editor.text)
    }

    @Test
    fun anOrdinaryLetterIsStillOneUnit() {
        val editor = FakeEditor("salom")
        logic(editor).deleteBackward()
        assertEquals("salo", editor.text)
        assertEquals(listOf("delete:1"), editor.calls)
    }

    @Test
    fun aSelectionIsReplacedNotDeletedByGrapheme() {
        val editor = FakeEditor("hello", selected = "llo")
        logic(editor).deleteBackward()
        assertEquals(listOf("commit:"), editor.calls)
    }

    @Test
    fun anEditorThatHidesItsTextGetsAPlainCodePointDelete() {
        val editor = FakeEditor("")
        logic(editor).deleteBackward()
        assertEquals(listOf("deleteCodePoints"), editor.calls)
    }

    @Test
    fun aKoreanBlockInProgressIsPeeledBeforeTheEditorIsTouched() {
        val editor = FakeEditor("가")
        val logic = logic(editor, hangul = true)
        logic.commitText("ㅎ") // starts a block; the editor shows it as composing text
        editor.calls.clear()
        logic.deleteBackward()
        assertTrue(editor.calls.none { it.startsWith("delete") })
        assertTrue(editor.calls.any { it.startsWith("compose:") })
    }

    @Test
    fun deletingAWordLongerThanTheWindowNeverLeavesHalfAnEmoji() {
        // 80 units of emoji between two letters: the 64-unit window starts inside a pair.
        val editor = FakeEditor("a" + "😊".repeat(40) + "x")
        logic(editor).deleteWord()
        for (i in editor.text.indices) {
            val c = editor.text[i]
            if (Character.isHighSurrogate(c)) assertTrue("pair at $i", i + 1 < editor.text.length && Character.isLowSurrogate(editor.text[i + 1]))
        }
    }

    @Test
    fun anOrdinaryWordIsStillDeletedWithItsTrailingSpace() {
        val editor = FakeEditor("hello world  ")
        logic(editor).deleteWord()
        assertEquals("hello ", editor.text)
    }
}
