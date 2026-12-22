import XCTest

/// "Every point belongs to the nearest key", plus the toolbar exception.
final class HitTesterTests: XCTestCase {

    private let gap: CGFloat = 4
    private let rowHeight: CGFloat = 56

    /// Three 100pt cells in a row, drawn inset by half the gap like the real layout.
    private func row(top: CGFloat = 0, toolbar: Bool = false, touchable: [Bool]? = nil) -> HitTester.Row {
        let frames = (0..<3).map { index -> CGRect in
            CGRect(x: CGFloat(index) * 100 + gap / 2, y: top + gap / 2,
                   width: 100 - gap, height: rowHeight - gap)
        }
        return HitTester.Row(frames: frames, touchable: touchable, isToolbar: toolbar)
    }

    private func hit(_ x: CGFloat, _ y: CGFloat, _ rows: [HitTester.Row]) -> HitTarget? {
        HitTester(rows: rows, viewWidth: 300).target(at: CGPoint(x: x, y: y))
    }

    func testATouchInsideTheVisibleKeyHitsIt() {
        XCTAssertEqual(hit(150, 28, [row()]), HitTarget(row: 0, index: 1))
    }

    func testATouchInTheGapHitsTheNearerKey() {
        XCTAssertEqual(hit(99, 28, [row()]), HitTarget(row: 0, index: 0))
        XCTAssertEqual(hit(101, 28, [row()]), HitTarget(row: 0, index: 1))
    }

    func testEveryCapCentreReturnsItself() {
        let rows = [row(), row(top: 60), row(top: 120)]
        for (r, rowValue) in rows.enumerated() {
            for (i, frame) in rowValue.frames.enumerated() {
                XCTAssertEqual(hit(frame.midX, frame.midY, rows), HitTarget(row: r, index: i))
            }
        }
    }

    func testTheSeamBetweenTwoRowsIsSplitInTheMiddle() {
        let rows = [row(), row(top: 60)]
        // Row 0 ends at 54, row 1 starts at 62: the seam is 54..62, the middle is 58.
        XCTAssertEqual(hit(150, 57, rows), HitTarget(row: 0, index: 1))
        XCTAssertEqual(hit(150, 59, rows), HitTarget(row: 1, index: 1))
    }

    func testAnIntersectionOfTwoGapsStillTypes() {
        let rows = [row(), row(top: 60)]
        XCTAssertNotNil(hit(100, 58, rows))
    }

    func testPointsFarAboveAndBelowBelongToTheEdgeRows() {
        let rows = [row(), row(top: 60)]
        XCTAssertEqual(hit(150, -30, rows), HitTarget(row: 0, index: 1))
        XCTAssertEqual(hit(250, 400, rows), HitTarget(row: 1, index: 2))
    }

    func testTheOutermostKeysOwnTheSidePadding() {
        let rows = [row()]
        XCTAssertEqual(hit(0, 28, rows), HitTarget(row: 0, index: 0))
        XCTAssertEqual(hit(299, 28, rows), HitTarget(row: 0, index: 2))
        XCTAssertEqual(hit(-20, 28, rows), HitTarget(row: 0, index: 0))
    }

    func testABlankIsNeverHitAndTheNextKeyOwnsTheEdge() {
        // The first cell is a blank (the indent of the second letter row).
        let rows = [row(touchable: [false, true, true])]
        XCTAssertEqual(hit(20, 28, rows), HitTarget(row: 0, index: 1))
        XCTAssertEqual(hit(0, 28, rows), HitTarget(row: 0, index: 1))
    }

    func testAToolbarKeyReachesHalfItsOwnWidthAndNoFurther() {
        // One 100pt wide key at the middle of a 300pt row.
        let toolbar = HitTester.Row(frames: [CGRect(x: 100, y: 0, width: 100, height: 40)],
                                    touchable: [true], isToolbar: true)
        XCTAssertEqual(hit(60, 20, [toolbar]), HitTarget(row: 0, index: 0))   // 40 left of the key
        XCTAssertEqual(hit(240, 20, [toolbar]), HitTarget(row: 0, index: 0))  // 40 right of it
        XCTAssertNil(hit(20, 20, [toolbar]))                                  // too far, no fallback
    }

    func testAPressBetweenToolbarKeysHitsNothingAndNeverFallsBack() {
        let toolbar = HitTester.Row(frames: [CGRect(x: 0, y: 0, width: 40, height: 40),
                                             CGRect(x: 260, y: 0, width: 40, height: 40)],
                                    touchable: [true, true], isToolbar: true)
        XCTAssertNil(hit(150, 20, [toolbar]))
        XCTAssertNil(hit(20, 90, [toolbar]))
    }

    func testEmptyToolbarSpaceDoesNothingEvenWithKeyRowsBelow() {
        let toolbar = HitTester.Row(frames: [CGRect(x: 0, y: 0, width: 40, height: 40),
                                             CGRect(x: 260, y: 0, width: 40, height: 40)],
                                    touchable: [true, true], isToolbar: true)
        let rows = [toolbar, row(top: 48)]
        XCTAssertNil(hit(150, 20, rows))
        XCTAssertNil(hit(150, -10, rows))
        // Above the middle of the 8pt gap between toolbar (ends 40) and keys (start 50).
        XCTAssertNil(hit(150, 44, rows))
        XCTAssertEqual(hit(150, 46, rows)?.row, 1)
        XCTAssertEqual(hit(20, 30, rows), HitTarget(row: 0, index: 0))
    }

    func testAToolbarNeverStealsAKeyRowsNearMiss() {
        let toolbar = HitTester.Row(frames: [CGRect(x: 100, y: 0, width: 100, height: 40)],
                                    touchable: [true], isToolbar: true)
        let keys = row(top: 44)
        XCTAssertEqual(hit(150, 80, [toolbar, keys]), HitTarget(row: 1, index: 1))
    }

    func testAnEmptyKeyboardResolvesToNothing() {
        XCTAssertNil(hit(10, 10, []))
    }

    // MARK: - Thumb shift

    /// Ten 30pt keys with 6pt gaps in a 360pt view, like a letter row.
    private func tenKeyRow(top: CGFloat = 0, height: CGFloat = 40) -> HitTester.Row {
        let frames = (0..<10).map { CGRect(x: CGFloat($0) * 36 + 3, y: top, width: 30, height: height) }
        return HitTester.Row(frames: frames)
    }

    private func shifted(_ rows: [HitTester.Row], horizontal: CGFloat = 0.15, vertical: CGFloat = 0.10) -> HitTester {
        HitTester(rows: rows, viewWidth: 360, horizontalShift: horizontal, verticalShift: vertical)
    }

    func testEveryKeyCentreStillReturnsItselfWithTheShiftOn() {
        let rows = [tenKeyRow(), tenKeyRow(top: 50), tenKeyRow(top: 100)]
        let tester = shifted(rows)
        for (r, row) in rows.enumerated() {
            for (i, frame) in row.frames.enumerated() {
                XCTAssertEqual(tester.target(at: CGPoint(x: frame.midX, y: frame.midY)),
                               HitTarget(row: r, index: i))
            }
        }
    }

    func testTheMiddleBoundaryStaysWhereItIs() {
        // T/Y: keys 4 and 5, boundary at x = 180.
        let tester = shifted([tenKeyRow()])
        XCTAssertEqual(tester.target(at: CGPoint(x: 179.5, y: 20))?.index, 4)
        XCTAssertEqual(tester.target(at: CGPoint(x: 180.5, y: 20))?.index, 5)
    }

    func testTheLeftHalfReachesLeftAndTheRightHalfReachesRight() {
        let plain = HitTester(rows: [tenKeyRow()], viewWidth: 360)
        let tester = shifted([tenKeyRow()])
        // R/T boundary (keys 3 and 4) sits at x = 144: a press at 142 is R without the shift
        // and T with it. The mirror boundary Y/U (keys 5 and 6) at x = 216: a press at 218.
        XCTAssertEqual(plain.target(at: CGPoint(x: 142, y: 20))?.index, 3)
        XCTAssertEqual(tester.target(at: CGPoint(x: 142, y: 20))?.index, 4)
        XCTAssertEqual(plain.target(at: CGPoint(x: 218, y: 20))?.index, 6)
        XCTAssertEqual(tester.target(at: CGPoint(x: 218, y: 20))?.index, 5)
    }

    func testTheShiftIsBiggerNearTheMiddleAndFadesAtTheEdges() {
        let boundaries = HitTester.boundaries(of: tenKeyRow().frames, viewWidth: 360,
                                              horizontalShift: 0.15, centerRamp: 0.2)
        let plain = HitTester.boundaries(of: tenKeyRow().frames, viewWidth: 360,
                                         horizontalShift: 0, centerRamp: 0.2)
        let moves = zip(boundaries, plain).map { $0 - $1 }
        // Left of the middle every boundary moved left, by less the further out it is.
        XCTAssertEqual(moves[4], 0, accuracy: 0.001)
        XCTAssertLessThan(moves[3], 0)
        XCTAssertLessThan(abs(moves[2]), abs(moves[3]))
        XCTAssertLessThan(abs(moves[1]), abs(moves[2]))
        XCTAssertLessThan(abs(moves[0]), abs(moves[3]))
        XCTAssertLessThan(abs(moves[0]), 1)
        // Right of the middle they moved right, mirror image.
        XCTAssertGreaterThan(moves[5], 0)
        XCTAssertEqual(moves[5], -moves[3], accuracy: 0.001)
        // Never more than the configured fraction of a key.
        XCTAssertLessThanOrEqual(moves.map(abs).max() ?? 0, 0.15 * 30 + 0.001)
    }

    func testBoundariesNeverCross() {
        let boundaries = HitTester.boundaries(of: tenKeyRow().frames, viewWidth: 360,
                                              horizontalShift: 5, centerRamp: 0.2)
        XCTAssertEqual(boundaries, boundaries.sorted())
    }

    func testTheTouchPointIsTakenAsLowerThanItIs() {
        // Row 0 is 0..40, row 1 is 50..90; the seam's middle is 45. A press at 47 lies in
        // the lower row, but with a 10% (4pt) shift it counts as 43: the upper row.
        let rows = [tenKeyRow(), tenKeyRow(top: 50)]
        XCTAssertEqual(HitTester(rows: rows, viewWidth: 360).target(at: CGPoint(x: 100, y: 47))?.row, 1)
        XCTAssertEqual(shifted(rows).target(at: CGPoint(x: 100, y: 47))?.row, 0)
        // And a press low in the upper row's zone that would have crossed the seam stays in it.
        XCTAssertEqual(shifted(rows).target(at: CGPoint(x: 100, y: 48))?.row, 0)
        XCTAssertEqual(shifted(rows).target(at: CGPoint(x: 100, y: 50))?.row, 1)
    }

    func testTheShiftDoesNotTouchTheToolbar() {
        let toolbar = HitTester.Row(frames: [CGRect(x: 0, y: 0, width: 40, height: 40)], isToolbar: true)
        let rows = [toolbar, tenKeyRow(top: 48)]
        XCTAssertEqual(shifted(rows).target(at: CGPoint(x: 20, y: 30)), HitTarget(row: 0, index: 0))
        XCTAssertNil(shifted(rows).target(at: CGPoint(x: 200, y: 30)))
    }

    func testPlainBoundariesAreTheMiddleOfEachGap() {
        let frames = tenKeyRow().frames
        let plain = HitTester.boundaries(of: frames, viewWidth: 360, horizontalShift: 0, centerRamp: 0.2)
        XCTAssertEqual(plain[0], 36, accuracy: 0.001)
        XCTAssertEqual(plain.count, 9)
    }

    func testZonesListEveryLetterRowWithItsBoundaries() {
        let rows = [tenKeyRow(), tenKeyRow(top: 50), tenKeyRow(top: 100)]
        let zones = shifted(rows).zones
        XCTAssertEqual(zones.count, 3)
        XCTAssertEqual(zones.map { $0.boundaries.count }, [9, 9, 9])
        XCTAssertEqual(zones.map { $0.row }, [0, 1, 2])
        // The zones follow each other: one row's bottom is the next row's top.
        XCTAssertEqual(zones[0].maxY, zones[1].minY, accuracy: 0.001)
        XCTAssertEqual(zones[1].maxY, zones[2].minY, accuracy: 0.001)
    }
}
