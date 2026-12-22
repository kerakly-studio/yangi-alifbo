package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.model.ScreenClass

/** The emoji and clipboard panels on a tablet (IPAD_PLAN.md, A5). */
class PanelMetricsTest {

    @Test
    fun aPhoneKeepsItsOldCellSizes() {
        assertEquals(42, PanelMetrics.emojiCellDp(ScreenClass.PHONE))
        assertEquals(44, PanelMetrics.emojiCellHeightDp(ScreenClass.PHONE))
        assertEquals(26f, PanelMetrics.emojiSizeSp(ScreenClass.PHONE), 0f)
        assertEquals(1, PanelMetrics.clipboardColumns(ScreenClass.PHONE))
    }

    @Test
    fun aTabletHasBiggerCellsAndTwoClipboardColumns() {
        for (screen in listOf(ScreenClass.MEDIUM, ScreenClass.LARGE)) {
            assertTrue(PanelMetrics.emojiCellDp(screen) > PanelMetrics.emojiCellDp(ScreenClass.PHONE))
            assertTrue(PanelMetrics.emojiSizeSp(screen) > PanelMetrics.emojiSizeSp(ScreenClass.PHONE))
            assertEquals(2, PanelMetrics.clipboardColumns(screen))
        }
    }

    @Test
    fun theColumnsFollowThePlateNotTheWholeView() {
        val density = 2f
        val cell = PanelMetrics.emojiCellDp(ScreenClass.MEDIUM) * density
        // 900 dp plate in a 1280 dp view: 16 columns, not 23.
        assertEquals(16, PanelMetrics.emojiColumns((900 * density).toInt(), cell, 6))
        assertEquals(6, PanelMetrics.emojiColumns(100, cell, 6))
    }

    @Test
    fun theInsetsAreTheEmptySidesOfThePlate() {
        assertEquals(Pair(190, 190), PanelMetrics.sideInsetPx(1280, 190f, 1090f))
        assertEquals(Pair(0, 0), PanelMetrics.sideInsetPx(411, 0f, 411f))
        assertEquals(Pair(0, 0), PanelMetrics.sideInsetPx(0, 0f, 0f))
    }

    @Test
    fun theEmojiPanelGrowsOnlyByWhatTheStripsCannotHold() {
        // No strip above the keys: one search field more.
        assertEquals(80, PanelMetrics.emojiExtraHeightPx(ScreenClass.PHONE, 0, 2f))
        // A toolbar already has the room.
        assertEquals(0, PanelMetrics.emojiExtraHeightPx(ScreenClass.PHONE, 96, 2f))
        assertEquals(0, PanelMetrics.emojiExtraHeightPx(ScreenClass.MEDIUM, 0, 2f))
    }
}
