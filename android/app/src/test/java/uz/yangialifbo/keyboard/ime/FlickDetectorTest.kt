package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.model.Key
import uz.yangialifbo.keyboard.model.KeyType
import kotlin.math.tan

/** The flick rule (IPAD_PLAN.md, section 7): distance and direction, nothing else. */
class FlickDetectorTest {

    private val keyHeight = 60f
    private val minAbs = 12f
    private val min = TouchTuning.FLICK_MIN_DISTANCE * keyHeight // 19.8

    private fun fresh() = FlickDetector()

    @Test
    fun aStraightDragFarEnoughArms() {
        val d = fresh()
        assertFalse(d.update(0f, min - 1f, keyHeight, minAbs))
        assertTrue(d.update(0f, min + 1f, keyHeight, minAbs))
    }

    @Test
    fun aShortDragNeverArms() {
        val d = fresh()
        for (dy in listOf(1f, 5f, 10f, 15f)) assertFalse(d.update(0f, dy, keyHeight, minAbs))
    }

    @Test
    fun theAbsoluteFloorProtectsSmallKeys() {
        val d = fresh()
        // A 20 px high key: a third is 6.6 px, but the floor is 12.
        assertFalse(d.update(0f, 8f, 20f, minAbs))
        assertTrue(d.update(0f, 13f, 20f, minAbs))
    }

    @Test
    fun theAngleLimitIsThirtyFiveDegrees() {
        val dy = 40f
        val limit = dy * tan(Math.toRadians(TouchTuning.FLICK_MAX_ANGLE_DEG.toDouble())).toFloat()
        assertTrue(fresh().update(limit - 0.5f, dy, keyHeight, minAbs))
        assertTrue(fresh().update(-(limit - 0.5f), dy, keyHeight, minAbs))
        assertFalse(fresh().update(limit + 0.5f, dy, keyHeight, minAbs))
        assertFalse(fresh().update(-(limit + 0.5f), dy, keyHeight, minAbs))
    }

    @Test
    fun aSidewaysOrUpwardDragNeverArms() {
        assertFalse(fresh().update(60f, 2f, keyHeight, minAbs))
        assertFalse(fresh().update(0f, -40f, keyHeight, minAbs))
        assertFalse(fresh().update(40f, -40f, keyHeight, minAbs))
    }

    @Test
    fun goingBackUpDisarms() {
        val d = fresh()
        assertTrue(d.update(0f, 40f, keyHeight, minAbs))
        // Between the release distance and the arm distance it stays armed (hysteresis).
        assertTrue(d.update(0f, TouchTuning.FLICK_RELEASE_DISTANCE * keyHeight + 1f, keyHeight, minAbs))
        assertFalse(d.update(0f, TouchTuning.FLICK_RELEASE_DISTANCE * keyHeight - 1f, keyHeight, minAbs))
    }

    @Test
    fun driftingOutOfTheConeDisarms() {
        val d = fresh()
        assertTrue(d.update(0f, 40f, keyHeight, minAbs))
        assertFalse(d.update(60f, 40f, keyHeight, minAbs))
    }

    @Test
    fun resetForgetsTheFlick() {
        val d = fresh()
        d.update(0f, 40f, keyHeight, minAbs)
        d.reset()
        assertFalse(d.armed)
    }

    // region Key.flickSymbol

    @Test
    fun aTwoSymbolKeyFlicksItsOtherSymbol() {
        val key = Key(label = "1", top = "!")
        assertEquals("!", key.flickSymbol(tablet = true, upperSymbols = false))
        assertEquals("1", key.flickSymbol(tablet = true, upperSymbols = true))
    }

    @Test
    fun aTabletLetterFlicksItsCornerSymbol() {
        val key = Key(label = "a", hint = "@")
        assertEquals("@", key.flickSymbol(tablet = true, upperSymbols = false))
        assertNull(key.flickSymbol(tablet = false, upperSymbols = false))
    }

    @Test
    fun otherKeysDoNotFlick() {
        assertNull(Key(label = "q").flickSymbol(true, false))
        assertNull(Key(label = "", type = KeyType.SHIFT, hint = "x").flickSymbol(true, false))
    }

    // endregion

    // region Progress and intent (the animation and the long-press cancel)

    @Test
    fun progressGrowsWithTheDragAndIsOneOnceArmed() {
        val d = fresh()
        assertEquals(0f, d.progress(0f, 0f, keyHeight, minAbs), 0f)
        assertEquals(0.5f, d.progress(0f, min / 2f, keyHeight, minAbs), 0.001f)
        assertEquals(1f, d.progress(0f, min, keyHeight, minAbs), 0.001f)
        assertEquals(1f, d.progress(0f, min * 3f, keyHeight, minAbs), 0f)
    }

    @Test
    fun progressIsZeroOutsideTheCone() {
        val d = fresh()
        assertEquals(0f, d.progress(60f, 10f, keyHeight, minAbs), 0f)
        assertEquals(0f, d.progress(0f, -10f, keyHeight, minAbs), 0f)
    }

    @Test
    fun aSlowDragOnAKeyWithAPaletteShowsIntentBeforeTheLongPressFires() {
        // 13 inch class: 50 dp row, 3 dp is not yet intent, a quarter of the distance is.
        val key = 50f
        val d = fresh()
        val intentAt = TouchTuning.FLICK_INTENT_FRACTION * d.distance(key, minAbs)
        assertTrue(d.progress(0f, intentAt + 0.5f, key, minAbs) >= TouchTuning.FLICK_INTENT_FRACTION)
        assertTrue(d.progress(0f, intentAt - 0.5f, key, minAbs) < TouchTuning.FLICK_INTENT_FRACTION)
        assertTrue(intentAt < d.distance(key, minAbs))
    }

    @Test
    fun theFlickWorksOnTheKeyHeightsOfBothTabletClasses() {
        // 13 inch (A) number row 50 dp, 11 inch (B) letter rows 44 to 50 dp, a phone 42.
        for (key in listOf(44f, 50f, 56f, 61f)) {
            val d = fresh()
            val at = d.distance(key, minAbs)
            assertFalse(d.update(0f, at - 1f, key, minAbs))
            assertTrue(d.update(0f, at + 1f, key, minAbs))
        }
    }

    // endregion
}
