import XCTest

/// An iPad keeps the keyboard in a centred plate (`LargeScreen`); a touch beside it finds no key, so it types
/// nothing (the same cases as `KeyHitTesterPlateTest.kt`). On a phone, where the plate is the whole view,
/// nothing changes.
final class HitTesterPlateTests: XCTestCase {

    private let shift: CGFloat = 100
    private let plateWidth: CGFloat = 300
    private let keyWidth: CGFloat = 96
    private var viewWidth: CGFloat { plateWidth + 2 * shift }

    /// Three 100pt cells inside the plate, drawn inset by 2pt each side.
    private func row(top: CGFloat = 0) -> HitTester.Row {
        let frames = (0..<3).map { i in
            CGRect(x: shift + CGFloat(i) * 100 + 2, y: top + 2, width: keyWidth, height: 52)
        }
        return HitTester.Row(frames: frames)
    }

    private func plateTester() -> HitTester {
        HitTester(rows: [row()], viewWidth: viewWidth, plateLeft: shift, plateRight: shift + plateWidth)
    }

    private func hit(_ x: CGFloat, _ y: CGFloat = 28) -> HitTarget? {
        plateTester().target(at: CGPoint(x: x, y: y))
    }

    func testATouchFarBesideThePlateFindsNothing() {
        XCTAssertNil(hit(10))
        XCTAssertNil(hit(shift - 50))
        XCTAssertNil(hit(shift + plateWidth + 50))
        XCTAssertNil(hit(viewWidth))
    }

    func testTheSlopOutsideThePlateStillHitsTheOutermostKey() {
        let slop = TouchTuning.edgeSlop * keyWidth
        XCTAssertEqual(hit(shift - slop + 0.5), HitTarget(row: 0, index: 0))
        XCTAssertEqual(hit(shift + plateWidth + slop - 0.5), HitTarget(row: 0, index: 2))
        XCTAssertNil(hit(shift - slop - 0.5))
        XCTAssertNil(hit(shift + plateWidth + slop + 0.5))
    }

    func testThePaddingInsideThePlateBelongsToTheOutermostKey() {
        XCTAssertEqual(hit(shift + 0.5), HitTarget(row: 0, index: 0))
        XCTAssertEqual(hit(shift + plateWidth - 0.5), HitTarget(row: 0, index: 2))
    }

    func testTheSlopAppliesAtAnyHeight() {
        for y: CGFloat in [28, -20, 400] {
            XCTAssertNil(hit(10, y), "y=\(y)")
            XCTAssertNil(hit(viewWidth - 10, y), "y=\(y)")
        }
    }

    func testTheZonesAreTheSameAsOnAViewTheSizeOfThePlate() {
        let plainRow = HitTester.Row(frames: (0..<3).map { i in
            CGRect(x: CGFloat(i) * 100 + 2, y: 2, width: keyWidth, height: 52)
        })
        let plain = HitTester(rows: [plainRow], viewWidth: plateWidth,
                              horizontalShift: TouchTuning.horizontalShift,
                              verticalShift: TouchTuning.verticalShift,
                              centerRamp: TouchTuning.centerRamp)
        let centred = HitTester(rows: [row()], viewWidth: viewWidth,
                                horizontalShift: TouchTuning.horizontalShift,
                                verticalShift: TouchTuning.verticalShift,
                                centerRamp: TouchTuning.centerRamp,
                                plateLeft: shift, plateRight: shift + plateWidth)
        var x: CGFloat = 0.5
        while x < plateWidth {
            for y: CGFloat in [10, 28, 66] {
                XCTAssertEqual(plain.target(at: CGPoint(x: x, y: y)),
                               centred.target(at: CGPoint(x: x + shift, y: y)), "x=\(x) y=\(y)")
            }
            x += 1.7
        }
    }

    func testAViewTheSizeOfThePlateBehavesAsBefore() {
        // Phone: the plate is the whole view, so even a touch past the edge reaches the outermost key.
        let phoneRow = HitTester.Row(frames: (0..<3).map { i in
            CGRect(x: CGFloat(i) * 100 + 2, y: 2, width: keyWidth, height: 52)
        })
        let phone = HitTester(rows: [phoneRow], viewWidth: 300)
        XCTAssertEqual(phone.target(at: CGPoint(x: -3, y: 28)), HitTarget(row: 0, index: 0))
        XCTAssertEqual(phone.target(at: CGPoint(x: 303, y: 28)), HitTarget(row: 0, index: 2))
    }

    func testTheToolbarOnlyReachesInsideThePlate() {
        let toolbar = HitTester.Row(frames: [CGRect(x: shift + 2, y: 0, width: 40, height: 30),
                                             CGRect(x: shift + plateWidth - 42, y: 0, width: 40, height: 30)],
                                    isToolbar: true)
        let tester = HitTester(rows: [toolbar, row(top: 40)], viewWidth: viewWidth,
                               plateLeft: shift, plateRight: shift + plateWidth)
        XCTAssertEqual(tester.target(at: CGPoint(x: shift + 10, y: 10)), HitTarget(row: 0, index: 0))
        XCTAssertNil(tester.target(at: CGPoint(x: 10, y: 10)))
        XCTAssertNil(tester.target(at: CGPoint(x: viewWidth - 10, y: 10)))
    }

    func testBoundariesAreMeasuredAgainstThePlateMiddle() {
        let plainFrames = (0..<4).map { CGRect(x: CGFloat($0) * 75 + 2, y: 0, width: 71, height: 50) }
        let plain = HitTester.boundaries(of: plainFrames, viewWidth: 300, horizontalShift: 0.15, centerRamp: 0.2)
        let moved = plainFrames.map { $0.offsetBy(dx: shift, dy: 0) }
        let centred = HitTester.boundaries(of: moved, viewWidth: 300, horizontalShift: 0.15, centerRamp: 0.2, originX: shift)
        XCTAssertEqual(plain.count, centred.count)
        for i in plain.indices { XCTAssertEqual(plain[i] + shift, centred[i], accuracy: 0.001) }
    }
}
