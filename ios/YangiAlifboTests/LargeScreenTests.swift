import XCTest

/// The screen classes and the plate width, with the real devices of IPAD_PLAN.md, section 3
/// (the same cases as `LargeScreenTest.kt`).
final class LargeScreenTests: XCTestCase {

    private func classify(_ width: CGFloat, _ shortest: CGFloat) -> ScreenClass {
        LargeScreen.classify(width: width, shortest: shortest)
    }

    func testPhonesStayPhonesInBothOrientations() {
        XCTAssertEqual(classify(411, 411), .phone)
        XCTAssertEqual(classify(914, 411), .phone) // landscape: wide, but short
        XCTAssertEqual(classify(640, 360), .phone)
    }

    func testAFloatingOrNarrowKeyboardIsAPhoneOnAnyDevice() {
        XCTAssertEqual(classify(360, 1032), .phone) // floating keyboard on a 13 inch iPad
        XCTAssertEqual(classify(599, 834), .phone)
    }

    func testElevenInchClassIPadsAreMedium() {
        XCTAssertEqual(classify(800, 800), .medium)
        XCTAssertEqual(classify(1280, 800), .medium)
        XCTAssertEqual(classify(834, 834), .medium) // iPad Pro 11, portrait
        XCTAssertEqual(classify(1194, 834), .medium) // iPad Pro 11, landscape
        XCTAssertEqual(classify(744, 744), .medium) // iPad mini
        XCTAssertEqual(classify(600, 600), .medium)
    }

    func testThirteenInchClassIPadsAreLarge() {
        XCTAssertEqual(classify(1032, 1032), .large) // iPad Pro 13, portrait
        XCTAssertEqual(classify(1376, 1032), .large) // iPad Pro 13, landscape
        XCTAssertEqual(classify(900, 900), .large)
    }

    func testANarrowWindowOnALargeIPadStepsDown() {
        XCTAssertEqual(classify(899, 1032), .medium) // Stage Manager window
        XCTAssertEqual(classify(700, 1032), .medium)
        XCTAssertEqual(classify(500, 1032), .phone)
    }

    func testAPhoneIsNeverNarrowed() {
        XCTAssertEqual(LargeScreen.plateWidth(width: 500, shortest: 360), 500)
        XCTAssertEqual(LargeScreen.plateWidth(width: 914, shortest: 411), 914)
    }

    func testThePlateIsNarrowedToTheClassMaximum() {
        XCTAssertEqual(LargeScreen.plateWidth(width: 1280, shortest: 800), 900)
        XCTAssertEqual(LargeScreen.plateWidth(width: 1376, shortest: 1032), 1040)
        XCTAssertEqual(LargeScreen.plateWidth(width: 1194, shortest: 834), 900)
    }

    func testAViewNarrowerThanTheMaximumIsUsedWhole() {
        XCTAssertEqual(LargeScreen.plateWidth(width: 800, shortest: 800), 800)
        XCTAssertEqual(LargeScreen.plateWidth(width: 1032, shortest: 1032), 1032)
    }

    func testAnUnmeasuredViewStaysAsItIs() {
        XCTAssertEqual(LargeScreen.plateWidth(width: 0, shortest: 800), 0)
        XCTAssertEqual(LargeScreen.plateWidth(width: 500, shortest: 0), 500)
        XCTAssertEqual(LargeScreen.classOf(width: 0, shortest: 800), .phone)
    }

    func testTheFlickRatioIsTheTangentOfTheFlickAngle() {
        let expected = CGFloat(tan(Double(TouchTuning.flickMaxAngleDeg) * .pi / 180))
        XCTAssertEqual(TouchTuning.flickMaxSidewaysRatio, expected, accuracy: 0.001)
    }

    func testTheTuningIsInOrder() {
        XCTAssertLessThan(TouchTuning.flickReleaseDistance, TouchTuning.flickMinDistance)
        XCTAssertLessThan(TouchTuning.plateMedium, TouchTuning.plateLarge)
        XCTAssertGreaterThanOrEqual(TouchTuning.plateMedium, LargeScreen.minTabletWidth)
    }
}

/// The panels on an iPad (the same cases as `PanelMetricsTest.kt`).
final class PanelMetricsTests: XCTestCase {

    func testAPhoneKeepsItsOldCellSizes() {
        XCTAssertEqual(PanelMetrics.emojiCellWidth(tablet: false), 42)
        XCTAssertEqual(PanelMetrics.emojiCellHeight(tablet: false), 44)
        XCTAssertEqual(PanelMetrics.emojiFont(tablet: false), 28)
        XCTAssertEqual(PanelMetrics.clipboardColumns(tablet: false), 1)
    }

    func testAnIPadHasBiggerCellsAndTwoClipboardColumns() {
        XCTAssertGreaterThan(PanelMetrics.emojiCellWidth(tablet: true), PanelMetrics.emojiCellWidth(tablet: false))
        XCTAssertGreaterThan(PanelMetrics.emojiFont(tablet: true), PanelMetrics.emojiFont(tablet: false))
        XCTAssertEqual(PanelMetrics.clipboardColumns(tablet: true), 2)
    }

    func testTheColumnsFollowThePlateNotTheWholeView() {
        // 900pt plate in a 1210pt view: 16 columns of 54, not 22.
        XCTAssertEqual(PanelMetrics.emojiColumns(width: 900, cellWidth: 54, minimum: 6), 16)
        XCTAssertEqual(PanelMetrics.emojiColumns(width: 100, cellWidth: 54, minimum: 6), 6)
    }
}
