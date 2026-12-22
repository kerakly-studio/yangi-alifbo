import Foundation

/// What counts as a word (ADAPTIVE_TOUCH_PLAN.md, section 1). Pure rules, shared by the tracker (what to
/// learn) and the store (what a file may contain). Mirrors `WordRules.kt`.
enum WordRules {

    static let minLength = 2
    static let maxLength = 24

    /// The tutuq belgisi, U+02BC: the one apostrophe words are stored with.
    static let tutuq: Unicode.Scalar = "\u{02BC}"

    /// Every apostrophe-like character a word may be typed with; all are stored as `tutuq`.
    private static let apostrophes: Set<Unicode.Scalar> = ["'", "’", "‘", "ʻ", "ʼ", "ʽ", "ʹ", "´", "`"]

    static func isApostrophe(_ c: Unicode.Scalar) -> Bool { apostrophes.contains(c) }

    static func isLetter(_ c: Unicode.Scalar) -> Bool {
        switch c.properties.generalCategory {
        case .uppercaseLetter, .lowercaseLetter, .titlecaseLetter, .modifierLetter, .otherLetter: return true
        default: return false
        }
    }

    static func isDigit(_ c: Unicode.Scalar) -> Bool { c.properties.generalCategory == .decimalNumber }

    static func isLetterOrDigit(_ c: Unicode.Scalar) -> Bool { isLetter(c) || isDigit(c) }

    /// A letter of the Latin script (the new Uzbek alphabet, with diacritics): never Cyrillic or Arabic.
    static func isLatinLetter(_ c: Unicode.Scalar) -> Bool {
        switch c.value {
        case 0x41...0x5A, 0x61...0x7A: return true
        case 0xC0...0x24F, 0x1E00...0x1EFF: return isLetter(c)
        default: return false
        }
    }

    /// True for a word worth remembering: 2 to 24 characters, lower-case Latin letters and tutuq only,
    /// tutuq only inside the word, and no letter four times in a row (key mashing).
    static func isStorable(_ word: String) -> Bool {
        let scalars = Array(word.unicodeScalars)
        guard scalars.count >= minLength, scalars.count <= maxLength,
              scalars.first != tutuq, scalars.last != tutuq else { return false }
        var run = 1
        for (i, c) in scalars.enumerated() {
            if c == tutuq {
                if i > 0, scalars[i - 1] == tutuq { return false }
            } else if !isLatinLetter(c) || c.properties.isUppercase {
                return false
            }
            if i > 0, c == scalars[i - 1] {
                run += 1
                if run >= 4 { return false }
            } else {
                run = 1
            }
        }
        return true
    }
}

extension String {
    init<S: Sequence>(scalars: S) where S.Element == Unicode.Scalar {
        var view = String.UnicodeScalarView()
        view.append(contentsOf: scalars)
        self.init(view)
    }
}
