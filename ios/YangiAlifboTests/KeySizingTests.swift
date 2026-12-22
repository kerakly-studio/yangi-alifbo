import XCTest

/// The key geometry copied from the iPhone's own keyboard (see `KeySizing`).
final class KeySizingTests: XCTestCase {

    private let accuracy: CGFloat = 0.01

    // MARK: - Heights

    func testNormalIsTheSystemKeyHeight() {
        XCTAssertEqual(KeyboardHeight.normal.baseRowHeight, 42)
    }

    func testTheOtherHeightsArePercentagesOfNormal() {
        XCTAssertEqual(KeyboardHeight.compact.baseRowHeight, (42 * 0.86).rounded())
        XCTAssertEqual(KeyboardHeight.tall.baseRowHeight, (42 * 1.12).rounded())
        XCTAssertEqual(KeyboardHeight.xtall.baseRowHeight, (42 * 1.22).rounded())
        let ordered = KeyboardHeight.allCases.map { $0.baseRowHeight }
        XCTAssertEqual(ordered, ordered.sorted())
        XCTAssertEqual(Set(ordered).count, 4)
    }

    func testLandscapeKeysAreShorterAndNeverBelowTheMinimum() {
        let portrait = KeySizing.rowHeight(base: 42, landscape: false, screen: .phone, minimum: 26)
        let landscape = KeySizing.rowHeight(base: 42, landscape: true, screen: .phone, minimum: 26)
        XCTAssertEqual(portrait, 42)
        XCTAssertEqual(landscape, 29)
        // Between the SE's 32 and the 17 Pro's 27, the two measured system keyboards.
        XCTAssertTrue((27...32).contains(landscape))
        XCTAssertEqual(KeySizing.rowHeight(base: 20, landscape: true, screen: .phone, minimum: 26), 26)
    }

    // MARK: - Gaps and margins

    func testTheGapsAreTheSystemOnes() {
        XCTAssertEqual(KeySizing.rowGap(landscape: false), 12)
        XCTAssertEqual(KeySizing.rowGap(landscape: true), 8)
        XCTAssertEqual(KeySizing.keyGap(landscape: false), 6.67, accuracy: accuracy)
        XCTAssertEqual(KeySizing.keyGap(landscape: true), 8)
    }

    func testPortraitSideMarginIsSevenPoints() {
        XCTAssertEqual(KeySizing.sidePadding(landscape: false, screen: .phone, width: 402, safeInset: 0), 7)
    }

    func testLandscapeLeavesATenthOfTheWidthOnEachSide() {
        let padding = KeySizing.sidePadding(landscape: true, screen: .phone, width: 667, safeInset: 0)
        XCTAssertEqual(padding, 66.7, accuracy: 0.1)
        // A notch's safe area always wins when it is wider than that.
        XCTAssertEqual(KeySizing.sidePadding(landscape: true, screen: .phone, width: 300, safeInset: 59), 71)
    }

    func testTenKeysFillTheSystemWidth() {
        // 17 Pro portrait: 10 keys of the system's 32.83pt, 9 gaps, 2 margins = 402.
        let usable = 402 - 2 * KeySizing.sidePadding(landscape: false, screen: .phone, width: 402, safeInset: 0)
        let keyWidth = (usable - 9 * KeySizing.keyGap(landscape: false)) / 10
        XCTAssertEqual(keyWidth, 32.83, accuracy: 0.2)
    }

    // MARK: - Fonts

    func testTheLetterIsTwentyTwoOnTheNormalKey() {
        XCTAssertEqual(KeySizing.letterFont(keyHeight: 42), 22)
    }

    func testFontsFollowTheKeyHeightWithinLimits() {
        XCTAssertLessThan(KeySizing.letterFont(keyHeight: 36), KeySizing.letterFont(keyHeight: 42))
        XCTAssertGreaterThan(KeySizing.letterFont(keyHeight: 51), KeySizing.letterFont(keyHeight: 42))
        // Landscape: about 19pt on the 29pt key, like the system keyboard.
        XCTAssertEqual(KeySizing.letterFont(keyHeight: 29), 19)
        XCTAssertEqual(KeySizing.letterFont(keyHeight: 10), 16)
        XCTAssertEqual(KeySizing.letterFont(keyHeight: 200), 26)
        XCTAssertEqual(KeySizing.functionalFont(keyHeight: 42), 15)
    }

    func testTheHintStaysSmallAndClearOfTheLetter() {
        // 29 is the landscape key; the 26pt floor is an extreme case not checked here.
        for height in [29.0, 36, 42, 47, 51] {
            let key = CGFloat(height)
            let hint = KeySizing.hintFont(keyHeight: key)
            let letter = KeySizing.letterFont(keyHeight: key)
            XCTAssertLessThanOrEqual(hint, 11)
            XCTAssertLessThan(hint, letter / 2 + 1, "hint \(hint) vs letter \(letter) at \(key)")
            // The hint hangs from the top (1pt + its line); the letter's cap top is below it.
            let hintBottom = 1 + hint
            let capTop = (key - letter * 0.7) / 2
            XCTAssertLessThanOrEqual(hintBottom, capTop + 3, "key \(key)")
        }
    }

    // MARK: - Total height

    func testTheToolbarIsAsTallAsTheSystemPredictiveBar() {
        XCTAssertEqual(KeySizing.toolbarHeight, 45)
        XCTAssertEqual(KeySizing.toolbarGap, 7)
    }

    func testTotalHeightWithoutTheNumberRowEqualsTheSystemKeyboard() {
        // Toolbar + 3 letter rows + bottom row, 42pt keys: 45 + 7 + 4*42 + 3*12 = 256, which is
        // what the system keyboard measures on the iPhone 17 Pro simulator (keyboard top to the
        // bottom of the last key row: 256.3).
        let total = KeySizing.totalHeight(keyRowUnits: 4, rowCount: 5, keyHeight: 42,
                                          rowGap: 12, toolbarGap: KeySizing.toolbarGap, top: 0, bottom: 0)
        XCTAssertEqual(total, 256, accuracy: 0.001)
    }

    func testTheToolbarDoesNotFollowTheKeyHeightSetting() {
        let compact = KeySizing.totalHeight(keyRowUnits: 4, rowCount: 5, keyHeight: 36,
                                            rowGap: 12, toolbarGap: 7, top: 0, bottom: 0)
        let xtall = KeySizing.totalHeight(keyRowUnits: 4, rowCount: 5, keyHeight: 51,
                                          rowGap: 12, toolbarGap: 7, top: 0, bottom: 0)
        XCTAssertEqual(xtall - compact, 4 * (51 - 36), accuracy: 0.001)
    }
}

/// The iPad sizes are the system keyboard's, measured on the 13 and 11 inch simulators (IPAD_PLAN.md).
final class KeySizingTabletTests: XCTestCase {

    func testAnIPadRowIsAsTallAsTheSystemsAndLandscapeDoesNotShrinkIt() {
        XCTAssertEqual(KeySizing.rowHeight(base: 42, landscape: false, screen: .large, minimum: 26), 61)
        XCTAssertEqual(KeySizing.rowHeight(base: 42, landscape: true, screen: .large, minimum: 26), 61)
        XCTAssertEqual(KeySizing.rowHeight(base: 42, landscape: false, screen: .medium, minimum: 26), 56, accuracy: 0.5)
        // A phone keeps its own numbers.
        XCTAssertEqual(KeySizing.rowHeight(base: 42, landscape: false, screen: .phone, minimum: 26), 42)
        // The number row of the 13 inch keyboard is 45.5pt.
        XCTAssertEqual(61 * KeySizing.numberRowFactor, 45.5, accuracy: 0.01)
    }

    func testTheGapsAndFontsOfAnIPadMatchTheSystem() {
        XCTAssertEqual(KeySizing.keyGap(landscape: false, screen: .large), 7)
        XCTAssertEqual(KeySizing.rowGap(landscape: true, screen: .large), 7)
        XCTAssertEqual(KeySizing.keyGap(landscape: false, screen: .medium), 10)
        XCTAssertEqual(KeySizing.rowGap(landscape: false, screen: .medium), 9)
        XCTAssertEqual(KeySizing.letterFont(keyHeight: 61, screen: .large), 22)
        XCTAssertEqual(KeySizing.functionalFont(keyHeight: 61, screen: .large), 17.5)
        XCTAssertEqual(KeySizing.functionalFont(keyHeight: 56, screen: .medium), 16)
        XCTAssertEqual(KeySizing.hintFont(keyHeight: 56, screen: .medium), 12)
        // Phone values are not touched.
        XCTAssertEqual(KeySizing.letterFont(keyHeight: 42), 22)
        XCTAssertEqual(KeySizing.keyGap(landscape: false), 6.67, accuracy: 0.01)
    }

    func testAnIPadSideMarginIsTheSystemsPlusTheSafeArea() {
        XCTAssertEqual(KeySizing.sidePadding(landscape: false, screen: .large, width: 1032, safeInset: 0), 3.5)
        XCTAssertEqual(KeySizing.sidePadding(landscape: false, screen: .medium, width: 834, safeInset: 0), 9)
    }

    func testTheNumberRowKeysAreRecognised() {
        XCTAssertTrue(Key(label: "5", output: "5", kind: .letter, top: "%").isNumberRowKey)
        XCTAssertTrue(Key(label: "-", output: "-", kind: .punctuation, top: "_").isNumberRowKey)
        XCTAssertFalse(Key(label: "/", output: "/", kind: .letter, top: "?").isNumberRowKey)
        XCTAssertFalse(Key.letter("q").isNumberRowKey)
    }

    func testTheTotalHeightWithoutAToolbarHasOneGapLessThanRows() {
        // Five rows of 50pt and four gaps of 12.
        let height = KeySizing.totalHeight(keyRowUnits: 5, rowCount: 5, keyHeight: 50, rowGap: 12,
                                           toolbarHeight: 0, toolbarGap: 12, top: 0, bottom: 0)
        XCTAssertEqual(height, 5 * 50 + 4 * 12)
    }
}
