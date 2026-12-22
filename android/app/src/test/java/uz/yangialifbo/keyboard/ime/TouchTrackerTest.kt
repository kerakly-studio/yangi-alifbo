package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Overlapping presses: nothing is lost, order is the order the fingers landed. (Same tests as iOS.) */
class TouchTrackerTest {

    private class Rig {
        val tracker = TouchTracker<String>()
        val typed = ArrayList<String>()

        fun down(id: Int, key: String, early: Boolean = true, special: Boolean = false) =
            run(tracker.began(id, key, early, special))

        fun up(id: Int) = run(tracker.ended(id))
        fun special(id: Int) = tracker.markSpecial(id)
        fun cancel(id: Int) = tracker.cancelled(id)
        private fun run(commits: List<TouchTracker.Commit<String>>) {
            for (c in commits) typed += c.key
        }
    }

    @Test
    fun aThenBOverlappingTypesInOrderOfLanding() {
        val rig = Rig()
        rig.down(1, "A"); rig.down(2, "B"); rig.up(1); rig.up(2)
        assertEquals(listOf("A", "B"), rig.typed)
    }

    @Test
    fun bLiftsBeforeA() {
        val rig = Rig()
        rig.down(1, "A"); rig.down(2, "B"); rig.up(2); rig.up(1)
        assertEquals(listOf("A", "B"), rig.typed)
    }

    @Test
    fun threeFingersOneAfterAnother() {
        val rig = Rig()
        rig.down(1, "A"); rig.down(2, "B"); rig.down(3, "C")
        rig.up(2); rig.up(3); rig.up(1)
        assertEquals(listOf("A", "B", "C"), rig.typed)
    }

    @Test
    fun twentyOverlappingPressesLoseNothing() {
        val rig = Rig()
        val letters = (0 until 20).map { ('a' + it).toString() }
        letters.forEachIndexed { index, letter ->
            rig.down(index, letter)
            if (index > 0) rig.up(index - 1)
        }
        rig.up(19)
        assertEquals(letters, rig.typed)
    }

    @Test
    fun twentyQuickPressesOneByOne() {
        val rig = Rig()
        for (index in 0 until 20) { rig.down(index, "k$index"); rig.up(index) }
        assertEquals((0 until 20).map { "k$it" }, rig.typed)
    }

    @Test
    fun aSpecialTouchIsNotTypedEarlyNorCancelled() {
        val rig = Rig()
        rig.down(1, "a")
        rig.special(1) // the long-press palette opened under finger 1
        rig.down(2, "B"); rig.up(2)
        assertEquals(listOf("B"), rig.typed)
        assertTrue(rig.tracker.isTracking(1))
        rig.up(1)
        assertEquals(listOf("B"), rig.typed)
    }

    @Test
    fun longPressOnTheFirstFingerStopsWhenTheSecondOneLandsEarly() {
        val rig = Rig()
        rig.down(1, "q")
        rig.down(2, "w")
        assertEquals(listOf("q"), rig.typed)
        rig.up(2); rig.up(1)
        assertEquals(listOf("q", "w"), rig.typed)
    }

    @Test
    fun shiftHeldWhileALetterIsTyped() {
        val rig = Rig()
        rig.down(1, "shift")
        rig.down(2, "a")
        rig.up(2); rig.up(1)
        assertEquals(listOf("shift", "a"), rig.typed)
    }

    @Test
    fun aNonEarlyKeyIsTypedOnItsOwnLift() {
        val rig = Rig()
        rig.down(1, "globe", early = false)
        rig.down(2, "a")
        rig.up(2)
        assertEquals(listOf("a"), rig.typed)
        rig.up(1)
        assertEquals(listOf("a", "globe"), rig.typed)
    }

    @Test
    fun aCancelledTouchTypesNothingAndLeavesTheOthersAlone() {
        val rig = Rig()
        rig.down(1, "a"); rig.down(2, "b")
        rig.cancel(2)
        rig.up(1)
        assertEquals(listOf("a"), rig.typed)
        assertTrue(rig.tracker.isEmpty)
    }

    @Test
    fun slidingChangesTheKeyOfAPendingTouchOnly() {
        val rig = Rig()
        rig.down(1, "a")
        rig.tracker.moved(1, "s", true)
        rig.up(1)
        assertEquals(listOf("s"), rig.typed)
    }

    @Test
    fun anEarlyTypedTouchIgnoresItsOwnLiftAndSlides() {
        val rig = Rig()
        rig.down(1, "a"); rig.down(2, "b")
        assertTrue(rig.tracker.isDone(1))
        rig.tracker.moved(1, "z", true)
        rig.up(1); rig.up(2)
        assertEquals(listOf("a", "b"), rig.typed)
    }

    @Test
    fun theSameKeyTwiceByTwoFingers() {
        val rig = Rig()
        rig.down(1, "a"); rig.down(2, "a"); rig.up(1); rig.up(2)
        assertEquals(listOf("a", "a"), rig.typed)
    }

    @Test
    fun aLiftOfAnUnknownTouchIsHarmless() {
        val rig = Rig()
        rig.up(9)
        assertTrue(rig.typed.isEmpty())
    }

    @Test
    fun aKeylessTouchNeverTypes() {
        val tracker = TouchTracker<String>()
        tracker.began(1, null, true)
        assertFalse(tracker.ended(1).isNotEmpty())
    }
}
