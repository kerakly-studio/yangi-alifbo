import Foundation

/// Rewrites a word typed in the old Latin habits into the new Uzbek alphabet: `o'`→`ö`, `g'`→`ğ`,
/// `sh`→`ş`, `ch`→`ç`, any other apostrophe → the tutuq belgisi (`ʼ`). `ng` stays. The case follows the
/// first letter of each pair (`Sh`, `SH` → `Ş`). Mirrors `UzTransliterator.kt`; whether the result may
/// replace what was typed is decided by `SuggestionEngine.correction`.
enum UzTransliterator {

    static func convert(_ word: String) -> String {
        let scalars = Array(word.unicodeScalars)
        var out: [Unicode.Scalar] = []
        out.reserveCapacity(scalars.count)
        var i = 0
        while i < scalars.count {
            let c = scalars[i]
            if i + 1 < scalars.count, let pair = pair(c, scalars[i + 1]) {
                out.append(pair)
                i += 2
            } else if WordRules.isApostrophe(c), i > 0, WordRules.isLetter(scalars[i - 1]) {
                // An apostrophe is a tutuq belgisi only behind a letter; in front of a word it is a quote.
                out.append(WordRules.tutuq)
                i += 1
            } else {
                out.append(c)
                i += 1
            }
        }
        return String(scalars: out)
    }

    private static func pair(_ c: Unicode.Scalar, _ next: Unicode.Scalar) -> Unicode.Scalar? {
        if WordRules.isApostrophe(next) {
            switch c {
            case "o": return "ö"
            case "O": return "Ö"
            case "g": return "ğ"
            case "G": return "Ğ"
            default: return nil
            }
        }
        if next == "h" || next == "H" {
            switch c {
            case "s": return "ş"
            case "S": return "Ş"
            case "c": return "ç"
            case "C": return "Ç"
            default: return nil
            }
        }
        return nil
    }
}
