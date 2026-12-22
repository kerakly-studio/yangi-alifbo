import UIKit
import XCTest

final class SuggestionPolicyTests: XCTestCase {

    private func allows(_ type: UIKeyboardType = .default, secure: Bool = false, autocorrectionOff: Bool = false,
                        content: UITextContentType? = nil) -> Bool {
        SuggestionPolicy.allows(keyboardType: type, isSecure: secure, autocorrectionOff: autocorrectionOff,
                                contentType: content)
    }

    func testOnlyThePhoneCyrillicHasNoStrip() {
        for language in KeyboardLanguage.allCases {
            for screen: ScreenClass in [.phone, .medium, .large] {
                XCTAssertEqual(SuggestionPolicy.showsStrip(enabled: true, language: language, screen: screen),
                               !(language == .uzCyrl && screen == .phone), "\(language) \(screen)")
                XCTAssertFalse(SuggestionPolicy.showsStrip(enabled: false, language: language, screen: screen))
            }
        }
    }

    func testPlainTextFieldsGetSuggestions() {
        XCTAssertTrue(allows())
        XCTAssertTrue(allows(.asciiCapable))
        XCTAssertTrue(allows(.twitter))
    }

    func testSensitiveAndNonTextFieldsDoNot() {
        XCTAssertFalse(allows(secure: true))
        XCTAssertFalse(allows(autocorrectionOff: true))
        for type: UIKeyboardType in [.URL, .emailAddress, .numberPad, .phonePad, .decimalPad, .asciiCapableNumberPad] {
            XCTAssertFalse(allows(type), "\(type.rawValue)")
        }
        for content: UITextContentType in [.password, .username, .emailAddress, .URL, .oneTimeCode] {
            XCTAssertFalse(allows(content: content), content.rawValue)
        }
    }
}
