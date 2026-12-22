import XCTest

/// Which palette entry is under the finger, strictly and with snapping
/// (ported from `PaletteGridTest.kt`).
final class PaletteGridTests: XCTestCase {

    // 15 entries in 6 columns: three rows, the last holding only three entries.
    private let grid = PaletteGrid(count: 15, columns: 6, cellWidth: 100, cellHeight: 50, padding: 6)

    func testATouchInsideACellPicksIt() {
        XCTAssertEqual(grid.indexAt(x: 10, y: 10), 0)
        XCTAssertEqual(grid.indexAt(x: 6 + 599, y: 10), 5)
        XCTAssertEqual(grid.indexAt(x: 10, y: 6 + 50), 6)
        XCTAssertEqual(grid.indexAt(x: 6 + 250, y: 6 + 120), 14)
    }

    func testATouchOutsideEveryCellPicksNothing() {
        XCTAssertEqual(grid.indexAt(x: 3, y: 20), -1)
        XCTAssertEqual(grid.indexAt(x: 20, y: 3), -1)
        XCTAssertEqual(grid.indexAt(x: 6 + 600, y: 20), -1)
        XCTAssertEqual(grid.indexAt(x: 20, y: 6 + 150), -1)
        XCTAssertEqual(grid.indexAt(x: 6 + 450, y: 6 + 120), -1)
    }

    func testTheNearestLookupSnapsBackIntoTheGrid() {
        XCTAssertEqual(grid.nearestIndex(x: -40, y: -40), 0)
        XCTAssertEqual(grid.nearestIndex(x: 900, y: 10), 5)
        XCTAssertEqual(grid.nearestIndex(x: 10, y: 900), 12)
        XCTAssertEqual(grid.nearestIndex(x: 6 + 450, y: 6 + 120), -1)
    }

    func testRowsRoundUp() {
        XCTAssertEqual(grid.rows, 3)
        XCTAssertEqual(PaletteGrid(count: 3, columns: 6, cellWidth: 100, cellHeight: 50, padding: 6).rows, 1)
    }

    // A 4-entry palette (ō ô 9 ö) as it sits near the right screen edge.
    private let oPalette = PaletteGrid(count: 4, columns: 4, cellWidth: 100, cellHeight: 50, padding: 6)

    private func originX(_ keyCenterX: CGFloat, screen: CGFloat, anchor: Int = 0) -> CGFloat {
        oPalette.originX(keyCenterX: keyCenterX, anchorIndex: anchor, containerWidth: screen)
    }

    func testAFingerAboveTheFirstCellStillSelectsTheFirstEntry() {
        let origin = originX(400, screen: 1080)
        XCTAssertEqual(oPalette.initialIndex(atX: 400 - origin), 0)
        XCTAssertEqual(oPalette.initialIndex(atX: 430 - origin), 0)
        XCTAssertEqual(oPalette.initialIndex(atX: 370 - origin), 0)
    }

    func testNearTheRightEdgeTheEntryAboveTheFingerIsSelected() {
        let origin = originX(1030, screen: 1080)
        XCTAssertEqual(origin, 668) // pushed in from 974
        XCTAssertEqual(oPalette.initialIndex(atX: 1030 - origin), 3)
        XCTAssertEqual(oPalette.initialIndex(atX: 930 - origin), 2)
    }

    func testTheAnchorCellSitsAboveTheKeyAndIsSelectedForAStillFinger() {
        // ō ô 9 ö on the o key at x = 906: the 9 (cell 2) is right above the key.
        let origin = originX(906, screen: 1080, anchor: 2)
        XCTAssertEqual(origin, 906 - (6 + 2 * 100 + 50))
        XCTAssertEqual(oPalette.initialIndex(atX: 906 - origin), 2)
        XCTAssertTrue(origin + 4 * 100 + 12 <= 1080)
        XCTAssertEqual(oPalette.initialIndex(atX: 906 + 100 - origin), 3)
        XCTAssertEqual(oPalette.initialIndex(atX: 906 - 100 - origin), 1)
    }

    func testAnAnchorFarFromTheEdgeStillGetsPushedInwards() {
        let origin = originX(1030, screen: 1080, anchor: 2)
        XCTAssertEqual(origin, 668)
        XCTAssertEqual(oPalette.initialIndex(atX: 1030 - origin), 3)
    }

    func testTheColumnIsClampedIntoThePalette() {
        XCTAssertEqual(oPalette.initialIndex(atX: -50), 0)
        XCTAssertEqual(oPalette.initialIndex(atX: 5000), 3)
    }

    func testTheFirstRowOfAManyRowPaletteGivesAColumnIndex() {
        XCTAssertEqual(grid.initialIndex(atX: 6 + 250), 2)
    }

    func testAColumnPastTheLastEntryOfAShortPaletteSelectsTheLastEntry() {
        let three = PaletteGrid(count: 3, columns: 6, cellWidth: 100, cellHeight: 50, padding: 6)
        XCTAssertEqual(three.initialIndex(atX: 6 + 500), 2)
    }

    func testAnEmptyPaletteSelectsNothing() {
        XCTAssertEqual(PaletteGrid(count: 0, columns: 0, cellWidth: 100, cellHeight: 50, padding: 6)
            .initialIndex(atX: 10), -1)
    }

    // MARK: bottom-aligned grid: ": ; -" over "! ? . ʼ"

    private let comma = PaletteGrid(count: 7, columns: 4, cellWidth: 80, cellHeight: 50,
                                    padding: 6, bottomAligned: true)

    func testTheTopRowIsTheRemainderPushedToTheRight() {
        XCTAssertEqual(comma.indexAtCell(row: 0, column: 0), -1)
        XCTAssertEqual(comma.indexAtCell(row: 0, column: 1), 0)
        XCTAssertEqual(comma.indexAtCell(row: 0, column: 2), 1)
        XCTAssertEqual(comma.indexAtCell(row: 0, column: 3), 2)
        XCTAssertEqual(comma.indexAtCell(row: 1, column: 0), 3)
        XCTAssertEqual(comma.indexAtCell(row: 1, column: 2), 5)
        XCTAssertEqual(comma.indexAtCell(row: 1, column: 3), 6)
    }

    func testCellOfIsTheInverseOfIndexAtCell() {
        for index in 0..<comma.count {
            let cell = comma.cellOf(index)
            XCTAssertEqual(comma.indexAtCell(row: cell.row, column: cell.column), index)
        }
    }

    func testTheTouchLookupFollowsTheCells() {
        XCTAssertEqual(comma.indexAt(x: 6 + 80 + 10, y: 6 + 10), 0)
        XCTAssertEqual(comma.indexAt(x: 6 + 10, y: 6 + 10), -1)
        XCTAssertEqual(comma.indexAt(x: 6 + 160 + 10, y: 6 + 50 + 10), 5)
    }

    func testAFingerBelowThePaletteSelectsTheColumnOfTheBottomRow() {
        XCTAssertEqual(comma.initialIndex(atX: 6 + 160 + 10), 5)
        XCTAssertEqual(comma.initialIndex(atX: -30), 3)
        XCTAssertEqual(comma.initialIndex(atX: 900), 6)
    }

    func testTheNearestLookupFromBelowSnapsToTheBottomRowAndSkipsTheEmptyCorner() {
        XCTAssertEqual(comma.nearestIndex(x: 6 + 170, y: 900), 5)
        XCTAssertEqual(comma.nearestIndex(x: 6 + 10, y: -40), -1)
        XCTAssertEqual(comma.nearestIndex(x: 6 + 170, y: -40), 1)
    }

    func testThePeriodIsAboveTheKeyAndAWholePaletteIsPushedInwardsWithoutReordering() {
        let origin = comma.originX(keyCenterX: 840, anchorIndex: 5, containerWidth: 1080)
        XCTAssertEqual(origin, 840 - (6 + 2 * 80 + 40))
        XCTAssertEqual(comma.initialIndex(atX: 840 - origin), 5)
        let pushed = comma.originX(keyCenterX: 1060, anchorIndex: 5, containerWidth: 1080)
        XCTAssertEqual(pushed, 1080 - (4 * 80 + 12))
        XCTAssertEqual(comma.cellOf(5).row, 1)
        XCTAssertEqual(comma.cellOf(5).column, 2)
        XCTAssertEqual(comma.cellOf(6).column, 3)
    }

    func testAFullBottomAlignedGridHasAFullTopRow() {
        let twelve = PaletteGrid(count: 12, columns: 4, cellWidth: 80, cellHeight: 50,
                                 padding: 6, bottomAligned: true)
        XCTAssertEqual(twelve.rows, 3)
        XCTAssertEqual(twelve.indexAtCell(row: 0, column: 0), 0)
        XCTAssertEqual(twelve.indexAtCell(row: 2, column: 3), 11)
        XCTAssertEqual(twelve.initialIndex(atX: 6 + 160 + 10), 10)
    }

    func testASingleRowBottomAlignedGridBehavesLikeAPlainRow() {
        let one = PaletteGrid(count: 5, columns: 5, cellWidth: 80, cellHeight: 50,
                              padding: 6, bottomAligned: true)
        XCTAssertEqual(one.rows, 1)
        XCTAssertEqual(one.indexAtCell(row: 0, column: 0), 0)
        XCTAssertEqual(one.indexAtCell(row: 0, column: 4), 4)
        XCTAssertEqual(one.initialIndex(atX: 10), 0)
    }

    func testTheSizeCoversTheCellsAndThePadding() {
        XCTAssertEqual(comma.size, CGSize(width: 4 * 80 + 12, height: 2 * 50 + 12))
    }
}
