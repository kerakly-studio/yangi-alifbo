import XCTest

/// The flick rule (IPAD_PLAN.md, section 7): distance and direction, nothing else. The same cases as
/// `FlickDetectorTest.kt`.
final class FlickDetectorTests: XCTestCase {

    private let keyHeight: CGFloat = 60
    private let minAbs: CGFloat = 12
    private var minimum: CGFloat { TouchTuning.flickMinDistance * keyHeight }

    func testAStraightDragFarEnoughArms() {
        var d = FlickDetector()
        XCTAssertFalse(d.update(dx: 0, dy: minimum - 1, keyHeight: keyHeight, minAbs: minAbs))
        XCTAssertTrue(d.update(dx: 0, dy: minimum + 1, keyHeight: keyHeight, minAbs: minAbs))
    }

    func testAShortDragNeverArms() {
        var d = FlickDetector()
        for dy: CGFloat in [1, 5, 10, 15] { XCTAssertFalse(d.update(dx: 0, dy: dy, keyHeight: keyHeight, minAbs: minAbs)) }
    }

    func testTheAbsoluteFloorProtectsSmallKeys() {
        var d = FlickDetector()
        XCTAssertFalse(d.update(dx: 0, dy: 8, keyHeight: 20, minAbs: minAbs))
        XCTAssertTrue(d.update(dx: 0, dy: 13, keyHeight: 20, minAbs: minAbs))
    }

    func testTheAngleLimitIsThirtyFiveDegrees() {
        let dy: CGFloat = 40
        let limit = dy * CGFloat(tan(Double(TouchTuning.flickMaxAngleDeg) * .pi / 180))
        var a = FlickDetector(), b = FlickDetector(), c = FlickDetector(), e = FlickDetector()
        XCTAssertTrue(a.update(dx: limit - 0.5, dy: dy, keyHeight: keyHeight, minAbs: minAbs))
        XCTAssertTrue(b.update(dx: -(limit - 0.5), dy: dy, keyHeight: keyHeight, minAbs: minAbs))
        XCTAssertFalse(c.update(dx: limit + 0.5, dy: dy, keyHeight: keyHeight, minAbs: minAbs))
        XCTAssertFalse(e.update(dx: -(limit + 0.5), dy: dy, keyHeight: keyHeight, minAbs: minAbs))
    }

    func testASidewaysOrUpwardDragNeverArms() {
        var a = FlickDetector(), b = FlickDetector(), c = FlickDetector()
        XCTAssertFalse(a.update(dx: 60, dy: 2, keyHeight: keyHeight, minAbs: minAbs))
        XCTAssertFalse(b.update(dx: 0, dy: -40, keyHeight: keyHeight, minAbs: minAbs))
        XCTAssertFalse(c.update(dx: 40, dy: -40, keyHeight: keyHeight, minAbs: minAbs))
    }

    func testGoingBackUpDisarms() {
        var d = FlickDetector()
        XCTAssertTrue(d.update(dx: 0, dy: 40, keyHeight: keyHeight, minAbs: minAbs))
        // Between the release distance and the arm distance it stays armed (hysteresis).
        XCTAssertTrue(d.update(dx: 0, dy: TouchTuning.flickReleaseDistance * keyHeight + 1, keyHeight: keyHeight, minAbs: minAbs))
        XCTAssertFalse(d.update(dx: 0, dy: TouchTuning.flickReleaseDistance * keyHeight - 1, keyHeight: keyHeight, minAbs: minAbs))
    }

    func testDriftingOutOfTheConeDisarms() {
        var d = FlickDetector()
        XCTAssertTrue(d.update(dx: 0, dy: 40, keyHeight: keyHeight, minAbs: minAbs))
        XCTAssertFalse(d.update(dx: 60, dy: 40, keyHeight: keyHeight, minAbs: minAbs))
    }

    func testResetForgetsTheFlick() {
        var d = FlickDetector()
        d.update(dx: 0, dy: 40, keyHeight: keyHeight, minAbs: minAbs)
        d.reset()
        XCTAssertFalse(d.armed)
    }

    // MARK: Key.flickSymbol

    func testATwoSymbolKeyFlicksItsOtherSymbol() {
        let key = Key(label: "1", output: "1", kind: .letter, top: "!")
        XCTAssertEqual(key.flickSymbol(tablet: true, upperSymbols: false), "!")
        XCTAssertEqual(key.flickSymbol(tablet: true, upperSymbols: true), "1")
    }

    func testAnIPadLetterFlicksItsCornerSymbol() {
        let key = Key.letter("a", hint: "@")
        XCTAssertEqual(key.flickSymbol(tablet: true, upperSymbols: false), "@")
        XCTAssertNil(key.flickSymbol(tablet: false, upperSymbols: false))
    }

    func testOtherKeysDoNotFlick() {
        XCTAssertNil(Key.letter("q").flickSymbol(tablet: true, upperSymbols: false))
        XCTAssertNil(Key(label: "shift", output: nil, kind: .shift, hint: "x").flickSymbol(tablet: true, upperSymbols: false))
    }

    func testEveryTwoSymbolKeyAndEveryMediumCornerLetterHasAFlickSymbol() {
        let large = KeyboardLayout.make(language: .uzNew, variant: .qwertyUz, layer: .letters, numberRow: false,
                                        returnKeyTitle: "return", spaceTitle: "UZ", screen: .large, multiLanguage: true)
        for key in large.rows.flatMap({ $0.keys }) where key.top != nil {
            XCTAssertNotNil(key.flickSymbol(tablet: true, upperSymbols: false), key.label)
        }
        let medium = KeyboardLayout.make(language: .uzNew, variant: .qwertyUz, layer: .letters, numberRow: false,
                                         returnKeyTitle: "return", spaceTitle: "UZ", screen: .medium, multiLanguage: true)
        let a = medium.rows[1].keys.first { $0.label == "a" }!
        XCTAssertEqual(a.flickSymbol(tablet: true, upperSymbols: false), "@")
    }
}

/// Progress (drives the animation) and intent (cancels the long press), and the flick on the key heights of both
/// iPad classes (the cases of the Android tests).
final class FlickProgressTests: XCTestCase {

    private let minAbs: CGFloat = 12

    func testProgressGrowsWithTheDragAndIsOneOnceArmed() {
        let key: CGFloat = 60
        let min = FlickDetector.distance(keyHeight: key, minAbs: minAbs)
        XCTAssertEqual(FlickDetector.progress(dx: 0, dy: 0, keyHeight: key, minAbs: minAbs), 0)
        XCTAssertEqual(FlickDetector.progress(dx: 0, dy: min / 2, keyHeight: key, minAbs: minAbs), 0.5, accuracy: 0.001)
        XCTAssertEqual(FlickDetector.progress(dx: 0, dy: min, keyHeight: key, minAbs: minAbs), 1, accuracy: 0.001)
        XCTAssertEqual(FlickDetector.progress(dx: 0, dy: min * 3, keyHeight: key, minAbs: minAbs), 1)
    }

    func testProgressIsZeroOutsideTheCone() {
        XCTAssertEqual(FlickDetector.progress(dx: 60, dy: 10, keyHeight: 60, minAbs: minAbs), 0)
        XCTAssertEqual(FlickDetector.progress(dx: 0, dy: -10, keyHeight: 60, minAbs: minAbs), 0)
    }

    func testIntentComesBeforeTheLongPressCouldFireOnASlowDrag() {
        let key: CGFloat = 50 // the 13 inch number row
        let distance = FlickDetector.distance(keyHeight: key, minAbs: minAbs)
        let intentAt = TouchTuning.flickIntentFraction * distance
        XCTAssertGreaterThanOrEqual(FlickDetector.progress(dx: 0, dy: intentAt + 0.5, keyHeight: key, minAbs: minAbs),
                                    TouchTuning.flickIntentFraction)
        XCTAssertLessThan(FlickDetector.progress(dx: 0, dy: intentAt - 0.5, keyHeight: key, minAbs: minAbs),
                          TouchTuning.flickIntentFraction)
        XCTAssertLessThan(intentAt, distance)
    }

    func testTheFlickWorksOnTheKeyHeightsOfBothIPadClasses() {
        // 13 inch (A): number row 45.5 and rows 61 (the system's), the 50 of our first sizes; 11 inch (B): 55.5.
        for key: CGFloat in [45.5, 50, 55.5, 61] {
            var d = FlickDetector()
            let at = FlickDetector.distance(keyHeight: key, minAbs: minAbs)
            XCTAssertFalse(d.update(dx: 0, dy: at - 1, keyHeight: key, minAbs: minAbs))
            XCTAssertTrue(d.update(dx: 0, dy: at + 1, keyHeight: key, minAbs: minAbs))
        }
    }

    func testTheLargeLayoutsNumberRowKeysAllHaveAFlickSymbol() {
        let layout = KeyboardLayout.make(language: .uzNew, variant: .qwertyUz, layer: .letters, numberRow: false,
                                         returnKeyTitle: "return", spaceTitle: "UZ", screen: .large, multiLanguage: true)
        let pairs = layout.rows[0].keys.filter { $0.top != nil }
        XCTAssertEqual(pairs.count, 13)
        for key in pairs { XCTAssertEqual(key.flickSymbol(tablet: true, upperSymbols: false), key.top, key.label) }
    }
}
