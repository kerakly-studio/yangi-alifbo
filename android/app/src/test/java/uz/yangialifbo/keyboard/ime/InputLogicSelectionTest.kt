package uz.yangialifbo.keyboard.ime

import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

/**
 * A Korean block in progress must not survive the caret being moved somewhere else:
 * the next jamo would otherwise be glued onto a block the user has left behind.
 */
class InputLogicSelectionTest {

    private class Recorder {
        val calls = ArrayList<String>()
        val connection: InputConnection = Proxy.newProxyInstance(
            InputConnection::class.java.classLoader,
            arrayOf(InputConnection::class.java),
        ) { _, method, args ->
            when (method.name) {
                "commitText" -> calls += "commit:${args[0]}"
                "setComposingText" -> calls += "compose:${args[0]}"
                "finishComposingText" -> calls += "finish"
            }
            when (method.returnType) {
                java.lang.Boolean.TYPE -> true
                Integer.TYPE -> 0
                else -> null
            }
        } as InputConnection
    }

    private fun logic(recorder: Recorder): InputLogic {
        val host = object : InputLogic.Host {
            override val inputConnection: InputConnection = recorder.connection
            override val editorInfo: EditorInfo? = null
            override fun onInputStateChanged() = Unit
            override fun sendKey(keyCode: Int) = Unit
        }
        return InputLogic(host).also { it.composesHangul = true }
    }

    @Test
    fun movingTheCaretOutOfTheBlockEndsItSoTheNextJamoStartsANewOne() {
        val recorder = Recorder()
        val logic = logic(recorder)
        logic.commitText("ㅎ") // composing region 0..1, caret at 1
        logic.onSelectionChanged(newSelStart = 7, newSelEnd = 7, candidatesStart = 0, candidatesEnd = 1)
        assertTrue("finish", recorder.calls.contains("finish"))
        recorder.calls.clear()
        logic.commitText("ㅏ")
        // A lone vowel cannot start a block: it is typed as it is, not glued into 하.
        assertEquals(listOf("commit:ㅏ", "compose:"), recorder.calls)
    }

    @Test
    fun theCaretStayingAtTheEndOfTheBlockKeepsComposing() {
        val recorder = Recorder()
        val logic = logic(recorder)
        logic.commitText("ㅎ")
        logic.onSelectionChanged(newSelStart = 1, newSelEnd = 1, candidatesStart = 0, candidatesEnd = 1)
        assertTrue(recorder.calls.none { it == "finish" })
        recorder.calls.clear()
        logic.commitText("ㅏ")
        assertEquals(listOf("compose:하"), recorder.calls)
    }

    @Test
    fun aSelectionInsideTheBlockAlsoEndsIt() {
        val recorder = Recorder()
        val logic = logic(recorder)
        logic.commitText("ㅎ")
        logic.onSelectionChanged(newSelStart = 0, newSelEnd = 1, candidatesStart = 0, candidatesEnd = 1)
        assertTrue(recorder.calls.contains("finish"))
    }

    @Test
    fun anEditorThatReportsNoCompositionRegionIsLeftAlone() {
        // Some editors never report candidates; resetting on every update would break typing there.
        val recorder = Recorder()
        val logic = logic(recorder)
        logic.commitText("ㅎ")
        logic.onSelectionChanged(newSelStart = 1, newSelEnd = 1, candidatesStart = -1, candidatesEnd = -1)
        assertTrue(recorder.calls.none { it == "finish" })
    }

    @Test
    fun withNothingComposingAnySelectionChangeIsIgnored() {
        val recorder = Recorder()
        val logic = logic(recorder)
        logic.onSelectionChanged(newSelStart = 9, newSelEnd = 9, candidatesStart = 0, candidatesEnd = 1)
        assertTrue(recorder.calls.isEmpty())
    }

    @Test
    fun otherLanguagesNeverTouchTheEditorOnSelectionChanges() {
        val recorder = Recorder()
        val logic = logic(recorder).also { it.composesHangul = false }
        logic.onSelectionChanged(newSelStart = 9, newSelEnd = 9, candidatesStart = 0, candidatesEnd = 1)
        assertTrue(recorder.calls.isEmpty())
    }
}
