package uz.yangialifbo.keyboard.ime

import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import org.junit.Assert.assertEquals
import org.junit.Test
import uz.yangialifbo.keyboard.model.ShiftState
import java.lang.reflect.Proxy

/** The enter key in a field without an editor action: a newline, then a capital letter. */
class InputLogicEnterTest {

    /** An editor that capitalises at the start of a line, like a notes app. */
    private class FakeEditor(var text: String) {
        val calls = mutableListOf<String>()

        val connection: InputConnection = Proxy.newProxyInstance(
            InputConnection::class.java.classLoader,
            arrayOf(InputConnection::class.java),
        ) { _, method, args ->
            when (method.name) {
                "commitText" -> {
                    calls += "commit:${args[0]}"
                    text += args[0].toString()
                    true
                }
                "getCursorCapsMode" -> if (text.isEmpty() || text.endsWith("\n")) CAPS else 0
                else -> when (method.returnType) {
                    java.lang.Boolean.TYPE -> false
                    Integer.TYPE -> 0
                    else -> null
                }
            }
        } as InputConnection
    }

    private val sentKeys = mutableListOf<Int>()

    private fun logic(connection: InputConnection?): InputLogic {
        val host = object : InputLogic.Host {
            override val inputConnection: InputConnection? = connection
            override val editorInfo: EditorInfo? = null
            override fun onInputStateChanged() = Unit
            override fun sendKey(keyCode: Int) {
                sentKeys += keyCode
            }
        }
        return InputLogic(host)
    }

    @Test
    fun enterCommitsANewlineAsTextNotAsAKeyEvent() {
        val editor = FakeEditor("Salom")
        logic(editor.connection).performEnter()
        assertEquals("Salom\n", editor.text)
        assertEquals(listOf("commit:\n"), editor.calls)
        assertEquals(emptyList<Int>(), sentKeys)
    }

    @Test
    fun theNextLineStartsWithACapitalLetter() {
        val editor = FakeEditor("Salom")
        val logic = logic(editor.connection)
        logic.refreshAutoCapitalize()
        assertEquals(ShiftState.OFF, logic.shiftState)
        logic.performEnter()
        assertEquals(ShiftState.SHIFTED, logic.shiftState)
    }

    @Test
    fun withoutAnInputConnectionTheKeyEventIsTheFallback() {
        logic(null).performEnter()
        assertEquals(listOf(KeyEvent.KEYCODE_ENTER), sentKeys)
    }

    private companion object {
        /** `TextUtils.CAP_MODE_SENTENCES`. */
        const val CAPS = 0x4000
    }
}
