import XCTest

/// Overlapping presses: nothing is lost, order is the order the fingers landed.
final class TouchTrackerTests: XCTestCase {

    /// A tiny keyboard: feeds events, returns what was typed.
    private struct Rig {
        var tracker = TouchTracker<String>()
        var typed: [String] = []

        mutating func down(_ id: Int, _ key: String, early: Bool = true, special: Bool = false) {
            run(tracker.began(id: id, key: key, early: early, special: special))
        }
        mutating func up(_ id: Int) { run(tracker.ended(id: id)) }
        mutating func special(_ id: Int) { tracker.markSpecial(id: id) }
        mutating func cancel(_ id: Int) { tracker.cancelled(id: id) }
        private mutating func run(_ outputs: [TouchTracker<String>.Output]) {
            for case .commit(_, let key) in outputs { typed.append(key) }
        }
    }

    func testAThenBOverlappingTypesInOrderOfLanding() {
        var rig = Rig()
        rig.down(1, "A"); rig.down(2, "B"); rig.up(1); rig.up(2)
        XCTAssertEqual(rig.typed, ["A", "B"])
    }

    func testBLiftsBeforeA() {
        var rig = Rig()
        rig.down(1, "A"); rig.down(2, "B"); rig.up(2); rig.up(1)
        XCTAssertEqual(rig.typed, ["A", "B"])
    }

    func testThreeFingersOneAfterAnother() {
        var rig = Rig()
        rig.down(1, "A"); rig.down(2, "B"); rig.down(3, "C")
        rig.up(2); rig.up(3); rig.up(1)
        XCTAssertEqual(rig.typed, ["A", "B", "C"])
    }

    func testTwentyOverlappingPressesLoseNothing() {
        var rig = Rig()
        let letters = (0..<20).map { String(UnicodeScalar(UInt8(97 + $0))) }
        // Every finger lands before the previous one lifts: a chain of overlaps.
        for (index, letter) in letters.enumerated() {
            rig.down(index, letter)
            if index > 0 { rig.up(index - 1) }
        }
        rig.up(19)
        XCTAssertEqual(rig.typed, letters)
    }

    func testTwentyQuickPressesOneByOne() {
        var rig = Rig()
        for index in 0..<20 { rig.down(index, "k\(index)"); rig.up(index) }
        XCTAssertEqual(rig.typed, (0..<20).map { "k\($0)" })
    }

    func testASpecialTouchIsNotTypedEarlyNorCancelled() {
        var rig = Rig()
        rig.down(1, "a")
        rig.special(1)              // the long-press palette opened under finger 1
        rig.down(2, "B"); rig.up(2)
        XCTAssertEqual(rig.typed, ["B"])
        XCTAssertTrue(rig.tracker.isTracking(1))
        rig.up(1)                   // the view picks the palette entry itself
        XCTAssertEqual(rig.typed, ["B"])
    }

    func testLongPressOnTheFirstFingerStopsWhenTheSecondOneLandsEarly() {
        var rig = Rig()
        rig.down(1, "q")            // still pending: the palette timer has not fired
        rig.down(2, "w")
        XCTAssertEqual(rig.typed, ["q"])   // typed at once, as the system keyboard does
        rig.up(2); rig.up(1)
        XCTAssertEqual(rig.typed, ["q", "w"])
    }

    func testShiftHeldWhileALetterIsTyped() {
        var rig = Rig()
        rig.down(1, "shift")        // left thumb
        rig.down(2, "a")            // right hand: shift is applied before the letter
        rig.up(2); rig.up(1)
        XCTAssertEqual(rig.typed, ["shift", "a"])
    }

    func testANonEarlyKeyIsTypedOnItsOwnLift() {
        var rig = Rig()
        rig.down(1, "globe", early: false)
        rig.down(2, "a")
        rig.up(2)
        XCTAssertEqual(rig.typed, ["a"])
        rig.up(1)
        XCTAssertEqual(rig.typed, ["a", "globe"])
    }

    func testACancelledTouchTypesNothingAndLeavesTheOthersAlone() {
        var rig = Rig()
        rig.down(1, "a"); rig.down(2, "b")   // "a" is typed early
        rig.cancel(2)
        rig.up(1)
        XCTAssertEqual(rig.typed, ["a"])
        XCTAssertTrue(rig.tracker.isEmpty)
    }

    func testSlidingChangesTheKeyOfAPendingTouchOnly() {
        var rig = Rig()
        rig.down(1, "a")
        rig.tracker.moved(id: 1, to: "s", early: true)
        rig.up(1)
        XCTAssertEqual(rig.typed, ["s"])
    }

    func testAnEarlyTypedTouchIgnoresItsOwnLiftAndSlides() {
        var rig = Rig()
        rig.down(1, "a"); rig.down(2, "b")
        XCTAssertTrue(rig.tracker.isDone(1))
        rig.tracker.moved(id: 1, to: "z", early: true)
        rig.up(1); rig.up(2)
        XCTAssertEqual(rig.typed, ["a", "b"])
    }

    func testTheSameKeyTwiceByTwoFingers() {
        var rig = Rig()
        rig.down(1, "a"); rig.down(2, "a"); rig.up(1); rig.up(2)
        XCTAssertEqual(rig.typed, ["a", "a"])
    }

    func testALiftOfAnUnknownTouchIsHarmless() {
        var rig = Rig()
        rig.up(9)
        XCTAssertTrue(rig.typed.isEmpty)
    }

    func testAKeylessTouchNeverTypes() {
        var tracker = TouchTracker<String>()
        _ = tracker.began(id: 1, key: nil, early: true)
        XCTAssertTrue(tracker.ended(id: 1).isEmpty)
    }
}
