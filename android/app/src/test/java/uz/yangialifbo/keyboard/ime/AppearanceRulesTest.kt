package uz.yangialifbo.keyboard.ime

import android.view.inputmethod.EditorInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceRulesTest {

    @Test
    fun onlyGoSearchSendDoneAreAccent() {
        for (a in listOf(EditorInfo.IME_ACTION_GO, EditorInfo.IME_ACTION_SEARCH, EditorInfo.IME_ACTION_SEND, EditorInfo.IME_ACTION_DONE)) {
            assertTrue(a.toString(), InputLogic.isAccentAction(a))
        }
        for (a in listOf(EditorInfo.IME_ACTION_NONE, EditorInfo.IME_ACTION_UNSPECIFIED, EditorInfo.IME_ACTION_NEXT, EditorInfo.IME_ACTION_PREVIOUS)) {
            assertFalse(a.toString(), InputLogic.isAccentAction(a))
        }
        assertFalse(InputLogic.isAccentAction(EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_ENTER_ACTION))
    }

    @Test
    fun popupsAreTenPercentDarkerAndOpaque() {
        assertEquals(0xFFE5E5E5.toInt(), KeyboardTheme.darken(0xFFFFFFFF.toInt()))
        assertEquals(0x272A2E, KeyboardTheme.darken(0xFF2C2F34.toInt()) and 0xFFFFFF)
        // a translucent key (background photo) still gives a solid popup
        assertEquals(0xFF, KeyboardTheme.darken(0x20FFFFFF) ushr 24)
    }
}
