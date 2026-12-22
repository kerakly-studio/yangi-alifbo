import XCTest

/// A letter or digit never starts a sentence, so no document read is needed after it.
final class AutoCapsReadTests: XCTestCase {

    func testLettersAndDigitsLeaveCapsOffWithoutReading() {
        for typed in ["a", "Ö", "ş", "7", "ʻa"] {
            XCTAssertTrue(InputLogic.leavesCapsOff(typed), typed)
        }
    }

    func testSpaceNewlineAndTerminatorsNeedTheContext() {
        for typed in [" ", "\n", ".", "?", "!", ". ", "", nil] as [String?] {
            XCTAssertFalse(InputLogic.leavesCapsOff(typed), typed ?? "nil")
        }
    }

    func testTheShortcutAgreesWithTheFullRule() {
        // After a letter the full rule never asks for a capital, whatever precedes it.
        for context in ["", "Hello. ", "Hello.\n", "a", "Hi! "] {
            XCTAssertFalse(InputLogic.shouldAutoCapitalize(after: context + "x"), context)
        }
    }

    func testANewLineStartsASentence() {
        for context in ["salom\n", "salom\n  ", "salom\n\t", "salom\r\n", "salom. ", ""] {
            XCTAssertTrue(InputLogic.shouldAutoCapitalize(after: context), context.debugDescription)
        }
        XCTAssertFalse(InputLogic.shouldAutoCapitalize(after: "salom "))
        XCTAssertFalse(InputLogic.shouldAutoCapitalize(after: "salom\nbor "))
    }
}
