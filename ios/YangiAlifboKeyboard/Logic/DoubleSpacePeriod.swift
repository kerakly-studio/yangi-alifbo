import UIKit

/// The rules of "double space types a period" (mirrors `DoubleSpacePeriod.kt`): a
/// second space within `window` of the first turns the space after a word into
/// `. `. Pure rules, so they can be tested without a text field.
enum DoubleSpacePeriod {

    /// The second space must come this soon after the first.
    static let window: TimeInterval = 0.5

    /// Characters that may end a sentence besides a letter or a digit.
    private static let closers: Set<Character> = [")", "]", "}", "\"", "'", "»", "\u{201D}", "\u{2019}", "›"]

    /// Off where a period after a space would be wrong or harmful: passwords, URLs
    /// and e-mail addresses, and every field that is not plain text.
    static func isFieldAllowed(keyboardType: UIKeyboardType, isSecure: Bool) -> Bool {
        if isSecure { return false }
        switch keyboardType {
        case .default, .asciiCapable, .twitter, .namePhonePad:
            return true
        default:
            // URL, e-mail, web search, number and phone pads, decimal and so on.
            return false
        }
    }

    /// `true` when `before`, the character in front of the space, can end a sentence.
    static func canEndSentence(_ before: Character) -> Bool {
        before.isLetter || before.isNumber || closers.contains(before)
    }

    /// Whether `context` (the text before the caret) ends with `<sentence end><space>`.
    static func endsWithWordAndSpace(_ context: String?) -> Bool {
        guard let context, context.last == " " else { return false }
        let withoutSpace = context.dropLast()
        guard let before = withoutSpace.last else { return false }
        return canEndSentence(before)
    }
}

extension DoubleSpacePeriod {

    /// Remembers when the last space was typed and decides whether the next one
    /// turns the word's trailing space into `. `. Any other input must `reset()` it.
    struct Tracker {
        private var lastSpace: TimeInterval?

        mutating func reset() {
            lastSpace = nil
        }

        /// - Parameters:
        ///   - now: the time of this space.
        ///   - contextBefore: the text before the caret, before this space is typed.
        ///   - enabled: the setting and the field rule, already combined.
        /// - Returns: `true` when the trailing space must be replaced by `. ` instead of
        ///   typing another space. The third space in a row is an ordinary one.
        mutating func onSpace(at now: TimeInterval, contextBefore: String?, enabled: Bool) -> Bool {
            if enabled,
               let last = lastSpace,
               now - last <= DoubleSpacePeriod.window,
               DoubleSpacePeriod.endsWithWordAndSpace(contextBefore) {
                lastSpace = nil
                return true
            }
            lastSpace = now
            return false
        }
    }
}
