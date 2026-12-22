package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.model.Key

/** "Every point belongs to the nearest key", plus the toolbar exception. */
class KeyHitTesterTest {

    private val gap = 4f
    private val rowHeight = 56f

    /** Three 100px cells in a row, drawn inset by half the gap like the real layout. */
    private fun row(top: Float = 0f, firstCell: Int = 0): List<PlacedKey> =
        (firstCell until 3).map { index ->
            val left = index * 100f
            PlacedKey(
                key = Key(label = "k$index"),
                left = left + gap / 2f,
                top = top + gap / 2f,
                right = left + 100f - gap / 2f,
                bottom = top + rowHeight - gap / 2f,
            )
        }

    private fun tester(keys: List<PlacedKey>, width: Float = 300f) = KeyHitTester(keys, width)

    @Test
    fun aTouchInsideTheVisibleKeyHitsIt() {
        val keys = row()
        assertSame(keys[1], tester(keys).resolve(150f, 28f))
    }

    @Test
    fun aTouchInTheGapHitsTheNearerKey() {
        val keys = row()
        assertSame(keys[0], tester(keys).resolve(99f, 28f))
        assertSame(keys[1], tester(keys).resolve(101f, 28f))
    }

    @Test
    fun everyKeyCentreReturnsItself() {
        val keys = row() + row(top = 60f) + row(top = 120f)
        val tester = tester(keys)
        for (key in keys) assertSame(key, tester.resolve(key.centerX, key.centerY))
    }

    @Test
    fun theSeamBetweenTwoRowsIsSplitInTheMiddle() {
        val first = row()
        val second = row(top = 60f)
        val tester = tester(first + second)
        // Row 0 ends at 54, row 1 starts at 62: the middle of the seam is 58.
        assertSame(first[1], tester.resolve(150f, 57f))
        assertSame(second[1], tester.resolve(150f, 59f))
    }

    @Test
    fun anIntersectionOfTwoGapsStillTypes() {
        val first = row()
        val keys = first + row(top = 60f)
        assertSame(first[0], tester(keys).resolve(99f, 56f))
    }

    @Test
    fun pointsFarAboveAndBelowBelongToTheEdgeRows() {
        val first = row()
        val second = row(top = 60f)
        val tester = tester(first + second)
        assertSame(first[1], tester.resolve(150f, -30f))
        assertSame(second[2], tester.resolve(250f, 400f))
    }

    @Test
    fun theOutermostKeysOwnTheSidePadding() {
        // Keys inset by 18px so they clear a curved bevel.
        val keys = (0 until 3).map { index ->
            val left = 18f + index * 100f
            PlacedKey(Key(label = "k$index"), left + 2f, 2f, left + 98f, 54f)
        }
        val tester = tester(keys, width = 336f)
        assertSame(keys.first(), tester.resolve(0f, 28f))
        assertSame(keys.first(), tester.resolve(-20f, 28f))
        assertSame(keys.last(), tester.resolve(335f, 28f))
    }

    @Test
    fun aMissingCellNextToAnEdgeKeyIsPartOfItsTarget() {
        // The first cell is an unplaced spacer (the indent of the second letter row).
        val keys = row(firstCell = 1)
        val tester = tester(keys)
        assertSame(keys[0], tester.resolve(20f, 28f))
        assertSame(keys[0], tester.resolve(0f, 28f))
    }

    @Test
    fun aToolbarKeyReachesHalfItsOwnWidthAndNoFurther() {
        val key = PlacedKey(Key(label = "T"), 100f, 0f, 200f, 40f, inToolbar = true)
        val tester = tester(listOf(key))
        assertSame(key, tester.resolve(60f, 20f))
        assertSame(key, tester.resolve(240f, 20f))
        assertNull(tester.resolve(20f, 20f))
    }

    @Test
    fun aPressBetweenToolbarKeysHitsNothingAndNeverFallsBack() {
        val left = PlacedKey(Key(label = "L"), 0f, 0f, 40f, 40f, inToolbar = true)
        val right = PlacedKey(Key(label = "R"), 260f, 0f, 300f, 40f, inToolbar = true)
        val tester = tester(listOf(left, right))
        assertNull(tester.resolve(150f, 20f))
        assertNull(tester.resolve(20f, 90f))
    }

    @Test
    fun emptyToolbarSpaceDoesNothingEvenWithKeyRowsBelow() {
        val left = PlacedKey(Key(label = "L"), 0f, 0f, 40f, 40f, inToolbar = true)
        val right = PlacedKey(Key(label = "R"), 260f, 0f, 300f, 40f, inToolbar = true)
        val letters = row(top = 48f)
        val tester = tester(listOf(left, right) + letters)
        assertNull(tester.resolve(150f, 20f))
        assertNull(tester.resolve(150f, -10f))
        // The gap between toolbar (ends 40) and keys (starts 50) is split at 45.
        assertNull(tester.resolve(150f, 44f))
        assertSame(letters[1], tester.resolve(150f, 46f))
        assertSame(left, tester.resolve(20f, 30f))
    }

    @Test
    fun aToolbarNeverStealsAKeyRowsNearMiss() {
        val toolbar = PlacedKey(Key(label = "T"), 100f, 0f, 200f, 40f, inToolbar = true)
        val letters = row(top = 44f)
        assertSame(letters[1], tester(listOf(toolbar) + letters).resolve(150f, 80f))
    }

    @Test
    fun anEmptyKeyboardResolvesToNothing() {
        assertNull(tester(emptyList()).resolve(10f, 10f))
    }

    // ---- Thumb shift ----

    /** Ten 30px keys with 6px gaps in a 360px view, like a letter row. */
    private fun tenKeys(top: Float = 0f, height: Float = 40f): List<PlacedKey> = (0 until 10).map {
        PlacedKey(Key(label = "k$it"), it * 36f + 3f, top, it * 36f + 33f, top + height)
    }

    private fun shifted(keys: List<PlacedKey>, horizontal: Float = 0.15f, vertical: Float = 0.10f) =
        KeyHitTester(keys, 360f, horizontalShift = horizontal, verticalShift = vertical)

    @Test
    fun everyKeyCentreStillReturnsItselfWithTheShiftOn() {
        val keys = tenKeys() + tenKeys(top = 50f) + tenKeys(top = 100f)
        val tester = shifted(keys)
        for (key in keys) assertSame(key, tester.resolve(key.centerX, key.centerY))
    }

    @Test
    fun theMiddleBoundaryStaysWhereItIs() {
        val keys = tenKeys()
        val tester = shifted(keys)
        assertSame(keys[4], tester.resolve(179.5f, 20f))
        assertSame(keys[5], tester.resolve(180.5f, 20f))
    }

    @Test
    fun theLeftHalfReachesLeftAndTheRightHalfReachesRight() {
        val keys = tenKeys()
        val plain = KeyHitTester(keys, 360f)
        val tester = shifted(keys)
        assertSame(keys[3], plain.resolve(142f, 20f))
        assertSame(keys[4], tester.resolve(142f, 20f))
        assertSame(keys[6], plain.resolve(218f, 20f))
        assertSame(keys[5], tester.resolve(218f, 20f))
    }

    @Test
    fun theShiftIsBiggerNearTheMiddleAndFadesAtTheEdges() {
        val keys = tenKeys()
        val shiftedBoundaries = KeyHitTester.boundaries(keys, 360f, 0.15f, 0.2f)
        val plain = KeyHitTester.boundaries(keys, 360f, 0f, 0.2f)
        val moves = shiftedBoundaries.zip(plain) { a, b -> a - b }
        assertEquals(0f, moves[4], 0.001f)
        assertTrue(moves[3] < 0f)
        assertTrue(Math.abs(moves[2]) < Math.abs(moves[3]))
        assertTrue(Math.abs(moves[1]) < Math.abs(moves[2]))
        assertTrue(Math.abs(moves[0]) < 1f)
        assertEquals(-moves[3], moves[5], 0.001f)
        assertTrue(moves.maxOf { Math.abs(it) } <= 0.15f * 30f + 0.001f)
    }

    @Test
    fun boundariesNeverCross() {
        val boundaries = KeyHitTester.boundaries(tenKeys(), 360f, 5f, 0.2f)
        assertEquals(boundaries.sorted(), boundaries)
    }

    @Test
    fun theTouchPointIsTakenAsLowerThanItIs() {
        val first = tenKeys()
        val second = tenKeys(top = 50f)
        val keys = first + second
        assertSame(second[2], KeyHitTester(keys, 360f).resolve(100f, 47f))
        assertSame(first[2], shifted(keys).resolve(100f, 47f))
        assertSame(first[2], shifted(keys).resolve(100f, 48f))
        assertSame(second[2], shifted(keys).resolve(100f, 50f))
    }

    @Test
    fun theShiftDoesNotTouchTheToolbar() {
        val toolbar = PlacedKey(Key(label = "T"), 0f, 0f, 40f, 40f, inToolbar = true)
        val keys = listOf(toolbar) + tenKeys(top = 48f)
        assertSame(toolbar, shifted(keys).resolve(20f, 30f))
        assertNull(shifted(keys).resolve(200f, 30f))
    }
}
