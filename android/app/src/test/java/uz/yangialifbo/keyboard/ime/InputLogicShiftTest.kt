package uz.yangialifbo.keyboard.ime

import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.model.ShiftState
import java.lang.reflect.Proxy

/** Which shift states turn a two-symbol key into its upper symbol (tablet layouts), and the Caps Lock key. */
class InputLogicShiftTest {

    private var capsMode = 0

    private val connection: InputConnection = Proxy.newProxyInstance(
        InputConnection::class.java.classLoader,
        arrayOf(InputConnection::class.java),
    ) { _, method, _ ->
        when (method.name) {
            "getCursorCapsMode" -> capsMode
            else -> when (method.returnType) {
                java.lang.Boolean.TYPE -> true
                Integer.TYPE -> 0
                else -> null
            }
        }
    } as InputConnection

    private var now = 10_000L

    private val logic = InputLogic(
        object : InputLogic.Host {
            override val inputConnection: InputConnection? = connection
            override val editorInfo: EditorInfo? = null
            override fun onInputStateChanged() = Unit
            override fun sendKey(keyCode: Int) = Unit
        },
        clock = { now },
    )

    @Test
    fun shiftPressedByHandMakesTheNextKeyAnUpperSymbolAndThenEnds() {
        logic.onShiftPressed()
        assertEquals(ShiftState.SHIFTED, logic.shiftState)
        assertTrue(logic.upperSymbols)
        logic.commitText("!")
        assertEquals(ShiftState.OFF, logic.shiftState)
        assertFalse(logic.upperSymbols)
    }

    @Test
    fun theAutomaticCapitalAtTheStartOfASentenceDoesNotMakeSymbols() {
        capsMode = 1
        logic.refreshAutoCapitalize()
        assertEquals(ShiftState.SHIFTED, logic.shiftState)
        assertFalse(logic.upperSymbols) // typing "1" at the start of a sentence gives "1", not "!"
    }

    @Test
    fun pressingShiftOnTheAutomaticCapitalSwitchesItOff() {
        capsMode = 1
        logic.refreshAutoCapitalize()
        logic.onShiftPressed()
        assertEquals(ShiftState.OFF, logic.shiftState)
        assertFalse(logic.upperSymbols)
    }

    @Test
    fun capsLockNeverMakesSymbols() {
        logic.onCapsLockPressed()
        assertEquals(ShiftState.CAPS_LOCKED, logic.shiftState)
        assertFalse(logic.upperSymbols)
        logic.commitText("1")
        assertEquals(ShiftState.CAPS_LOCKED, logic.shiftState)
    }

    @Test
    fun theCapsLockKeyReleasesCapsLockAndTwoShiftTapsStillEngageIt() {
        logic.onCapsLockPressed()
        logic.onCapsLockPressed()
        assertEquals(ShiftState.OFF, logic.shiftState)
        logic.onShiftPressed()
        now += 100
        logic.onShiftPressed()
        assertEquals(ShiftState.CAPS_LOCKED, logic.shiftState)
        assertFalse(logic.upperSymbols)
    }
}
