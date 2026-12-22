import UIKit

/// Where words may be suggested, rewritten and learned (mirrors `LearningPolicy.kt` with the traits iOS
/// has). Off in passwords, one-time codes, user names, e-mail addresses, URLs, number fields and every
/// field that asks for no corrections. iOS has no "incognito" flag, so learning follows the same rule.
enum SuggestionPolicy {

    /// Whether the keyboard keeps room for the strip. It does not depend on the field, so the height stays put.
    /// A phone's Cyrillic keyboard has no suggestions: its toolbar is the top row.
    static func showsStrip(enabled: Bool, language: KeyboardLanguage, screen: ScreenClass) -> Bool {
        enabled && !(screen == .phone && language == .uzCyrl)
    }

    static func allows(keyboardType: UIKeyboardType,
                       isSecure: Bool,
                       autocorrectionOff: Bool,
                       contentType: UITextContentType?) -> Bool {
        if isSecure || autocorrectionOff { return false }
        switch keyboardType {
        case .default, .asciiCapable, .twitter, .namePhonePad, .numbersAndPunctuation: break
        default: return false
        }
        if let contentType {
            var blocked: [UITextContentType] = [.password, .username, .emailAddress, .URL, .oneTimeCode, .telephoneNumber]
            blocked.append(.newPassword)
            if blocked.contains(contentType) { return false }
        }
        return true
    }
}
