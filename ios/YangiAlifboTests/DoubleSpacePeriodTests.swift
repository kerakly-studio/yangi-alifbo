import UIKit
import XCTest

/// Double space types a period: the rules, and the tracker against a fake editor
/// (ported from `DoubleSpacePeriodTest.kt`).
final class DoubleSpacePeriodTests: XCTestCase {

    // MARK: rules

    func testOnlyPlainTextFieldsAllowIt() {
        for type in [UIKeyboardType.default, .asciiCapable, .twitter, .namePhonePad] {
            XCTAssertTrue(DoubleSpacePeriod.isFieldAllowed(keyboardType: type, isSecure: false), "\(type)")
        }
        for type in [UIKeyboardType.numberPad, .phonePad, .decimalPad, .numbersAndPunctuation, .URL,
                     .emailAddress, .webSearch, .asciiCapableNumberPad] {
            XCTAssertFalse(DoubleSpacePeriod.isFieldAllowed(keyboardType: type, isSecure: false), "\(type)")
        }
    }

    func testPasswordFieldsAreOff() {
        XCTAssertFalse(DoubleSpacePeriod.isFieldAllowed(keyboardType: .default, isSecure: true))
    }

    func testLettersDigitsAndClosingMarksCanEndASentence() {
        for c in "aZöğʼя5)]}\"'»\u{201D}\u{2019}" {
            XCTAssertTrue(DoubleSpacePeriod.canEndSentence(c), "\(c)")
        }
    }

    func testSpacesPunctuationAndOpeningMarksCannot() {
        for c in " .,!?:;([-\n" {
            XCTAssertFalse(DoubleSpacePeriod.canEndSentence(c), "\(c)")
        }
    }

    // MARK: against a fake editor

    /// Mirrors what the controller does around the tracker.
    private final class Editor {
        var text = ""
        var tracker = DoubleSpacePeriod.Tracker()
        var now: TimeInterval = 10_000
        var enabled = true

        func type(_ string: String) {
            tracker.reset()
            text += string
        }

        func backspace() {
            tracker.reset()
            if !text.isEmpty { text.removeLast() }
        }

        func space() {
            if tracker.onSpace(at: now, contextBefore: text, enabled: enabled) {
                text.removeLast()
                text += ". "
            } else {
                text += " "
            }
        }
    }

    func testTwoQuickSpacesAfterAWordBecomeAPeriodAndASpace() {
        let editor = Editor()
        editor.type("salom")
        editor.space()
        editor.now += 0.2
        editor.space()
        XCTAssertEqual(editor.text, "salom. ")
    }

    func testASlowSecondSpaceIsJustASpace() {
        let editor = Editor()
        editor.type("salom")
        editor.space()
        editor.now += DoubleSpacePeriod.window + 0.001
        editor.space()
        XCTAssertEqual(editor.text, "salom  ")
    }

    func testTheWindowIncludesItsEdge() {
        let editor = Editor()
        editor.type("salom")
        editor.space()
        editor.now += DoubleSpacePeriod.window
        editor.space()
        XCTAssertEqual(editor.text, "salom. ")
    }

    func testAThirdSpaceDoesNotTypeAnotherPeriod() {
        let editor = Editor()
        editor.type("salom")
        editor.space()
        editor.now += 0.1
        editor.space()
        editor.now += 0.1
        editor.space()
        XCTAssertEqual(editor.text, "salom.  ")
        editor.now += 0.1
        editor.space()
        XCTAssertEqual(editor.text, "salom.   ")
    }

    func testDigitsAndClosingBracketsAndQuotesWork() {
        for (word, expected) in [("5", "5. "), ("(ok)", "(ok). "), ("\"hi\"", "\"hi\". ")] {
            let editor = Editor()
            editor.type(word)
            editor.space()
            editor.now += 0.1
            editor.space()
            XCTAssertEqual(editor.text, expected, word)
        }
    }

    func testAPunctuationMarkInFrontOfTheSpaceBlocksIt() {
        for word in ["ha,", "ha.", "ha!", "ha?", "ha:", "("] {
            let editor = Editor()
            editor.type(word)
            editor.space()
            editor.now += 0.1
            editor.space()
            XCTAssertEqual(editor.text, word + "  ", word)
        }
    }

    func testASpaceAtTheStartOfTheFieldIsNotTurnedIntoAPeriod() {
        let editor = Editor()
        editor.space()
        editor.now += 0.1
        editor.space()
        XCTAssertEqual(editor.text, "  ")
    }

    func testAnyOtherInputBetweenTheTwoSpacesResetsIt() {
        let editor = Editor()
        editor.type("ab")
        editor.space()
        editor.type("c")
        editor.now += 0.1
        editor.space()
        XCTAssertEqual(editor.text, "ab c ")
    }

    func testBackspaceBetweenTheTwoSpacesResetsIt() {
        let editor = Editor()
        editor.type("ab")
        editor.space()
        editor.backspace()
        editor.now += 0.1
        editor.space()
        XCTAssertEqual(editor.text, "ab ")
    }

    func testTheSwitchTurnsItOff() {
        let editor = Editor()
        editor.enabled = false
        editor.type("ab")
        editor.space()
        editor.now += 0.1
        editor.space()
        XCTAssertEqual(editor.text, "ab  ")
    }
}
