package uz.yangialifbo.keyboard.adaptive

import org.junit.Assert.assertEquals
import org.junit.Test
import uz.yangialifbo.keyboard.adaptive.CaretTracker.Update.EXTERNAL
import uz.yangialifbo.keyboard.adaptive.CaretTracker.Update.OWN

class CaretTrackerTest {

    private fun tracker(caret: Int = 10) = CaretTracker().also { it.reset(caret) }

    @Test
    fun anUpdateThatMatchesOurEditIsOurs() {
        val t = tracker()
        t.ownEdit(1)
        assertEquals(OWN, t.onUpdate(11, 11))
    }

    @Test
    fun severalQuickEditsAreMatchedInOrder() {
        val t = tracker()
        t.ownEdit(1)
        t.ownEdit(1)
        t.ownEdit(1)
        assertEquals(OWN, t.onUpdate(11, 11))
        assertEquals(OWN, t.onUpdate(12, 12))
        assertEquals(OWN, t.onUpdate(13, 13))
    }

    @Test
    fun coalescedUpdatesConsumeSeveralEdits() {
        val t = tracker()
        repeat(4) { t.ownEdit(1) }
        assertEquals(OWN, t.onUpdate(14, 14))
        t.ownEdit(1)
        assertEquals(OWN, t.onUpdate(15, 15))
    }

    @Test
    fun aCaretThatWentSomewhereElseIsExternal() {
        val t = tracker()
        t.ownEdit(1)
        assertEquals(EXTERNAL, t.onUpdate(3, 3))
        t.ownEdit(1)
        assertEquals(OWN, t.onUpdate(4, 4))
    }

    @Test
    fun aMoveWithoutAnEditOfOursIsExternalButARepeatIsNot() {
        val t = tracker()
        assertEquals(OWN, t.onUpdate(10, 10))
        assertEquals(EXTERNAL, t.onUpdate(2, 2))
        assertEquals(OWN, t.onUpdate(2, 2))
    }

    @Test
    fun aSelectionIsExternal() {
        val t = tracker()
        assertEquals(EXTERNAL, t.onUpdate(4, 9))
        t.ownEdit(0)
        // The selection was replaced by a letter: the caret ends where the selection began, plus one; here deleted: stays.
        assertEquals(OWN, t.onUpdate(4, 4))
    }

    @Test
    fun backspaceAndATextAfterItFollowTheCaret() {
        val t = tracker()
        t.ownEdit(-1)
        t.ownEdit(2)
        assertEquals(OWN, t.onUpdate(9, 9))
        assertEquals(OWN, t.onUpdate(11, 11))
    }

    @Test
    fun anEditWithAnUnknownResultAcceptsAnyCaret() {
        val t = tracker()
        t.ownEditUnknown()
        t.ownEdit(1)
        assertEquals(OWN, t.onUpdate(0, 0))
        assertEquals(OWN, t.onUpdate(1, 1))
    }

    @Test
    fun withoutAKnownCaretEverythingIsOurs() {
        val t = tracker(-1)
        t.ownEdit(1)
        assertEquals(OWN, t.onUpdate(7, 7))
        t.ownEdit(1)
        assertEquals(OWN, t.onUpdate(8, 8))
    }

    @Test
    fun anEditorThatNeverReportsDoesNotGrowItWithoutEnd() {
        val t = tracker()
        repeat(1000) { t.ownEdit(1) }
        // Only the newest 16 expectations remain; a far later caret is external, a near one ours.
        assertEquals(EXTERNAL, t.onUpdate(5, 5))
    }

    @Test
    fun resetForgetsPendingEdits() {
        val t = tracker()
        t.ownEdit(1)
        t.reset(0)
        assertEquals(OWN, t.onUpdate(0, 0))
        assertEquals(EXTERNAL, t.onUpdate(1, 1))
    }

    @Test
    fun fiveEmojiPickedInARowAreOurs() {
        val t = tracker()
        var caret = 10
        for (emoji in listOf("😀", "👍🏽", "🇺🇿", "👨‍👩‍👧", "❤️")) {
            t.ownEdit(emoji.length)
            caret += emoji.length
            assertEquals(OWN, t.onUpdate(caret, caret))
        }
        // Then a tap elsewhere in the editor.
        assertEquals(EXTERNAL, t.onUpdate(3, 3))
    }

    @Test
    fun aWholeEmojiDeletedIsOurs() {
        val t = tracker()
        t.ownEditUnknown()
        assertEquals(OWN, t.onUpdate(8, 8))
    }

    @Test
    fun settleDropsEditsThatWereNeverReported() {
        val t = tracker()
        t.ownEdit(1)
        t.settle()
        t.ownEdit(2)
        assertEquals(OWN, t.onUpdate(12, 12))
    }
}
