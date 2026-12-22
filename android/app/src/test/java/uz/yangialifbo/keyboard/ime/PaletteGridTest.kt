package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which palette entry is under the finger, strictly and with snapping. */
class PaletteGridTest {

    // 15 entries in 6 columns: three rows, the last holding only three entries.
    private val grid = PaletteGrid(count = 15, columns = 6, cellWidth = 100, cellHeight = 50, padding = 6)

    @Test
    fun aTouchInsideACellPicksIt() {
        assertEquals(0, grid.indexAt(10f, 10f))
        assertEquals(5, grid.indexAt(6f + 599f, 10f))
        assertEquals(6, grid.indexAt(10f, 6f + 50f))
        assertEquals(14, grid.indexAt(6f + 250f, 6f + 120f))
    }

    @Test
    fun aTouchOutsideEveryCellPicksNothing() {
        assertEquals(-1, grid.indexAt(3f, 20f)) // left padding
        assertEquals(-1, grid.indexAt(20f, 3f)) // top padding
        assertEquals(-1, grid.indexAt(6f + 600f, 20f)) // past the last column
        assertEquals(-1, grid.indexAt(20f, 6f + 150f)) // below the last row
        assertEquals(-1, grid.indexAt(6f + 450f, 6f + 120f)) // empty cell of the last row
    }

    @Test
    fun theNearestLookupSnapsBackIntoTheGrid() {
        assertEquals(0, grid.nearestIndex(-40f, -40f))
        assertEquals(5, grid.nearestIndex(900f, 10f))
        assertEquals(12, grid.nearestIndex(10f, 900f))
        // An empty trailing cell has no entry.
        assertEquals(-1, grid.nearestIndex(6f + 450f, 6f + 120f))
    }

    @Test
    fun rowsRoundUp() {
        assertEquals(3, grid.rows)
        assertEquals(1, PaletteGrid(3, 6, 100, 50, 6).rows)
    }

    // A 4-entry palette (ö 9 ō ô) as it sits near the right screen edge.
    private val oPalette = PaletteGrid(count = 4, columns = 4, cellWidth = 100, cellHeight = 50, padding = 6)

    /** Where the palette's left edge ends up for a key centred at [keyCenterX]. */
    private fun originX(keyCenterX: Float, screenWidth: Int, anchorIndex: Int = 0): Int =
        oPalette.originX(keyCenterX, anchorIndex, screenWidth)

    @Test
    fun aFingerAboveTheFirstCellStillSelectsTheFirstEntry() {
        // Mid-screen the palette is not pushed: the first cell is right above the key.
        val origin = originX(keyCenterX = 400f, screenWidth = 1080)
        assertEquals(0, oPalette.firstRowIndexAt(400f - origin))
        // Anywhere on a key that is as wide as a cell.
        assertEquals(0, oPalette.firstRowIndexAt(430f - origin))
        assertEquals(0, oPalette.firstRowIndexAt(370f - origin))
    }

    @Test
    fun nearTheRightEdgeTheEntryAboveTheFingerIsSelected() {
        val screen = 1080
        val keyCenter = 1030f // the o key at the right edge
        val origin = originX(keyCenter, screen)
        assertEquals(668, origin) // pushed in from 974
        // Finger on the key: its column is the 4th entry.
        assertEquals(3, oPalette.firstRowIndexAt(keyCenter - origin))
        // A finger a key to the left, over the third column.
        assertEquals(2, oPalette.firstRowIndexAt(930f - origin))
    }

    @Test
    fun theAnchorCellSitsAboveTheKeyAndIsTheOneSelectedForAStillFinger() {
        // ō ô 9 ö on the o key at x = 906: the 9 (cell 2) is right above the key.
        val origin = originX(keyCenterX = 906f, screenWidth = 1080, anchorIndex = 2)
        assertEquals(906 - (6 + 2 * 100 + 50), origin)
        assertEquals(2, oPalette.firstRowIndexAt(906f - origin))
        // The ö is on the right of the 9 and still on screen; the other two are on its left.
        assertTrue(origin + 4 * 100 + 12 <= 1080)
        assertEquals(3, oPalette.firstRowIndexAt(906f + 100f - origin))
        assertEquals(1, oPalette.firstRowIndexAt(906f - 100f - origin))
    }

    @Test
    fun anAnchorFarFromTheEdgeStillGetsPushedInwardsWhenThePaletteWouldOverflow() {
        val origin = originX(keyCenterX = 1030f, screenWidth = 1080, anchorIndex = 2)
        assertEquals(668, origin)
        // Pushed in, the finger is over the last cell, so that is what is selected.
        assertEquals(3, oPalette.firstRowIndexAt(1030f - origin))
    }

    @Test
    fun theColumnIsClampedIntoThePalette() {
        assertEquals(0, oPalette.firstRowIndexAt(-50f))
        assertEquals(3, oPalette.firstRowIndexAt(5000f))
    }

    @Test
    fun theFirstRowOfAManyRowPaletteStillGivesAColumnIndexNotTheLastRow() {
        // 15 emoji in 6 columns: a finger above column 2 selects entry 2 (row 0), never 14.
        val emoji = PaletteGrid(count = 15, columns = 6, cellWidth = 100, cellHeight = 50, padding = 6)
        assertEquals(2, emoji.firstRowIndexAt(6f + 250f))
    }

    @Test
    fun aColumnPastTheLastEntryOfAShortPaletteSelectsTheLastEntry() {
        val three = PaletteGrid(count = 3, columns = 6, cellWidth = 100, cellHeight = 50, padding = 6)
        assertEquals(2, three.firstRowIndexAt(6f + 500f))
    }

    @Test
    fun anEmptyPaletteSelectsNothing() {
        assertEquals(-1, PaletteGrid(0, 0, 100, 50, 6).firstRowIndexAt(10f))
    }

    // region bottom-aligned grid: ": ; -" over "! ? . ʼ"

    private val comma = PaletteGrid(count = 7, columns = 4, cellWidth = 80, cellHeight = 50, padding = 6, bottomAligned = true)

    @Test
    fun theTopRowIsTheRemainderPushedToTheRight() {
        assertEquals(-1, comma.indexAtCell(0, 0)) // empty corner
        assertEquals(0, comma.indexAtCell(0, 1)) // :
        assertEquals(1, comma.indexAtCell(0, 2)) // ;
        assertEquals(2, comma.indexAtCell(0, 3)) // -
        assertEquals(3, comma.indexAtCell(1, 0)) // !
        assertEquals(5, comma.indexAtCell(1, 2)) // .
        assertEquals(6, comma.indexAtCell(1, 3)) // ʼ
    }

    @Test
    fun cellOfIsTheInverseOfIndexAtCell() {
        for (index in 0 until comma.count) {
            val (row, column) = comma.cellOf(index)
            assertEquals(index, comma.indexAtCell(row, column))
        }
    }

    @Test
    fun theTouchLookupFollowsTheCells() {
        // Top row, column 1 starts at x = 6 + 80.
        assertEquals(0, comma.indexAt(6f + 80f + 10f, 6f + 10f))
        // The empty top-left corner selects nothing.
        assertEquals(-1, comma.indexAt(6f + 10f, 6f + 10f))
        assertEquals(5, comma.indexAt(6f + 160f + 10f, 6f + 50f + 10f))
    }

    @Test
    fun aFingerBelowThePaletteSelectsTheColumnOfTheBottomRow() {
        // Over the third column: the period, not the ";" above it.
        assertEquals(5, comma.initialIndexAt(6f + 160f + 10f))
        assertEquals(3, comma.initialIndexAt(-30f)) // clamped to the first column: "!"
        assertEquals(6, comma.initialIndexAt(900f)) // clamped to the last: "ʼ"
    }

    @Test
    fun theNearestLookupFromBelowSnapsToTheBottomRowAndSkipsTheEmptyCorner() {
        assertEquals(5, comma.nearestIndex(6f + 170f, 900f))
        assertEquals(-1, comma.nearestIndex(6f + 10f, -40f)) // top-left corner is empty
        assertEquals(1, comma.nearestIndex(6f + 170f, -40f)) // above the period column: ";"
    }

    @Test
    fun thePeriodIsAboveTheKeyAndAWholePaletteIsPushedInwardsWithoutReordering() {
        // Comma key centre at 840 on a 1080 screen: the period (column 2) is above it.
        val origin = comma.originX(keyCenterX = 840f, anchorIndex = 5, screenWidth = 1080)
        assertEquals(840 - (6 + 2 * 80 + 40), origin)
        assertEquals(5, comma.initialIndexAt(840f - origin))
        // A key so near the edge that the palette must move: it moves as a whole.
        val pushed = comma.originX(keyCenterX = 1060f, anchorIndex = 5, screenWidth = 1080)
        assertEquals(1080 - (4 * 80 + 12), pushed)
        // The order is unchanged: the period is still the third column, left of the "ʼ".
        assertEquals(1 to 2, comma.cellOf(5))
        assertEquals(1 to 3, comma.cellOf(6))
    }

    @Test
    fun aFullBottomAlignedGridHasAFullTopRow() {
        val twelve = PaletteGrid(count = 12, columns = 4, cellWidth = 80, cellHeight = 50, padding = 6, bottomAligned = true)
        assertEquals(3, twelve.rows)
        assertEquals(0, twelve.indexAtCell(0, 0))
        assertEquals(11, twelve.indexAtCell(2, 3))
        assertEquals(10, twelve.initialIndexAt(6f + 160f + 10f)) // bottom row, third column
    }

    @Test
    fun aSingleRowBottomAlignedGridBehavesLikeAPlainRow() {
        val one = PaletteGrid(count = 5, columns = 5, cellWidth = 80, cellHeight = 50, padding = 6, bottomAligned = true)
        assertEquals(1, one.rows)
        assertEquals(0, one.indexAtCell(0, 0))
        assertEquals(4, one.indexAtCell(0, 4))
        assertEquals(0, one.initialIndexAt(10f))
    }

    // endregion
}
