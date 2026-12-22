import CoreGraphics
import Foundation

/// The **only** place in the iOS target where the alphabet and the seven key
/// layouts are spelled out (DRY — mirrors `UzAlphabet.kt` on Android).
///
/// New Uzbek Latin alphabet, 28 letters + the tutuq belgisi `ʼ`:
/// `a b ç d e f g ğ h i j k l m n o ö p q r s ş t u v x y z` + `ʼ`
///
/// Old → new: `w → ş`, `c → ç`, `oʻ → ö`, `gʻ → ğ`. Two of the five layouts
/// (`alphabet_wc`, `qwerty_wc`) still carry W and C as real keys.
enum UzAlphabet {

    /// Every letter, in the **official** order (spec §1): `Ç` comes after `Ş`,
    /// not where `C` used to be.
    static let letters: [String] = [
        "a", "b", "d", "e", "f", "g", "ğ", "h", "i", "j",
        "k", "l", "m", "n", "o", "ö", "p", "q", "r", "s",
        "ş", "ç", "t", "u", "v", "x", "y", "z"
    ]

    /// Tutuq belgisi (modifier letter apostrophe, U+02BC).
    static let tutuq = "ʼ"

    /// The plain apostrophe of `qwerty_en`: English needs it as it is.
    static let apostrophe = "'"

    /// Number hints printed on the first ten keys of row 1 (spec §2).
    static let row1Hints: [String] = ["1", "2", "3", "4", "5", "6", "7", "8", "9", "0"]

    // MARK: - Letter rows (LAYOUT_SPEC.md §2, copied verbatim)

    /// The three letter rows of a layout, top to bottom. Row 3 holds only the
    /// letters; `LanguageCatalog.letterRows(language:variant:)` adds the hints,
    /// shift and backspace.
    static func rows(for variant: LayoutVariant) -> [[String]] {
        switch variant {
        case .classicUz:
            //  Q Ş E R T Y U I O P Ö / A S D F G H J K L Ğ ʼ / Z X Ç V B N M
            return [
                ["q", "ş", "e", "r", "t", "y", "u", "i", "o", "p", "ö"],
                ["a", "s", "d", "f", "g", "h", "j", "k", "l", "ğ", tutuq],
                ["z", "x", "ç", "v", "b", "n", "m"]
            ]
        case .alphabetWc:
            //  Q W E R T Y U I O Ö P / A S Ş D F G Ğ H J K L / Z X C Ç V B N M ʼ
            return [
                ["q", "w", "e", "r", "t", "y", "u", "i", "o", "ö", "p"],
                ["a", "s", "ş", "d", "f", "g", "ğ", "h", "j", "k", "l"],
                ["z", "x", "c", "ç", "v", "b", "n", "m", tutuq]
            ]
        case .qwertyWc:
            //  Q W E R T Y U I O P Ö / A S D F G H J K L Ğ ʼ / Z X C V B N M Ş Ç
            return [
                ["q", "w", "e", "r", "t", "y", "u", "i", "o", "p", "ö"],
                ["a", "s", "d", "f", "g", "h", "j", "k", "l", "ğ", tutuq],
                ["z", "x", "c", "v", "b", "n", "m", "ş", "ç"]
            ]
        case .alphabetUz:
            //  Q E R T Y U I O Ö P / A S Ş D F G Ğ H J K L / Z X Ç V B N M ʼ
            return [
                ["q", "e", "r", "t", "y", "u", "i", "o", "ö", "p"],
                ["a", "s", "ş", "d", "f", "g", "ğ", "h", "j", "k", "l"],
                ["z", "x", "ç", "v", "b", "n", "m", tutuq]
            ]
        case .qwertyUz:
            //  Q Ş E R T Y U I O P / A S D F G H J K L / Z X Ç V B N M
            //  `ö`, `ğ` and `ʼ` sit in the toolbar (`qwertyUzToolbar`), which keeps
            //  every letter key as wide as a key of a 10-letter row.
            return [
                ["q", "ş", "e", "r", "t", "y", "u", "i", "o", "p"],
                ["a", "s", "d", "f", "g", "h", "j", "k", "l"],
                ["z", "x", "ç", "v", "b", "n", "m"]
            ]
        case .abcUz:
            //  A B D E F G Ğ H I J / K L M N O Ö P Q R S / Ş Ç T U V X Y Z ʼ
            return [
                ["a", "b", "d", "e", "f", "g", "ğ", "h", "i", "j"],
                ["k", "l", "m", "n", "o", "ö", "p", "q", "r", "s"],
                ["ş", "ç", "t", "u", "v", "x", "y", "z", tutuq]
            ]
        case .qwertyEn:
            //  Q W E R T Y U I O P / A S D F G H J K L / Z X C V B N M
            //  Exactly the system's English rows: the apostrophe is on the symbol page, as on an iPhone.
            return [
                ["q", "w", "e", "r", "t", "y", "u", "i", "o", "p"],
                ["a", "s", "d", "f", "g", "h", "j", "k", "l"],
                ["z", "x", "c", "v", "b", "n", "m"]
            ]
        case .abcWc:
            //  A B D E F G Ğ H I J K / L M N O Ö P Q R S Ş Ç / C T U V W X Y Z ʼ
            //  C and W are not in the official alphabet — they sit next to Ç
            //  and V (spec §2).
            return [
                ["a", "b", "d", "e", "f", "g", "ğ", "h", "i", "j", "k"],
                ["l", "m", "n", "o", "ö", "p", "q", "r", "s", "ş", "ç"],
                ["c", "t", "u", "v", "w", "x", "y", "z", tutuq]
            ]
        }
    }

    // MARK: - Long press (spec §2, table)

    /// The tutuq key's Gboard-style quote family (spec §2, Long-press table):
    /// tutuq, ASCII apostrophe, single left/right, straight double, double
    /// left/right/low-9.
    ///
    /// The `"` symbol key (spec §2, same table) shares the same eight glyphs
    /// but in a **different** fixed order, not a rotation of this one — its
    /// own order moves the straight-double trio to the front and the
    /// apostrophe trio to the back, but keeps tutuq itself last rather than
    /// where a plain rotation would put it. The two lists are kept as two
    /// separate literals, each copied verbatim from the spec, rather than
    /// derived from one another, specifically because they are *not*
    /// interchangeable by rotation — a cute "DRY via rotation" helper here
    /// silently produced the wrong order for the `"` key and was removed.
    static let tutuqQuoteFamily: [String] = [
        tutuq, "'", "\u{2018}", "\u{2019}", "\"", "\u{201C}", "\u{201D}", "\u{201E}"
    ]

    /// The `"` symbol key's own long-press family (spec §2, Long-press
    /// table), copied verbatim: `" " " " ' ' ' ʼ`.
    static let quoteFamilyForDoubleQuoteKey: [String] = [
        "\"", "\u{201C}", "\u{201D}", "\u{201E}", "'", "\u{2018}", "\u{2019}", tutuq
    ]

    /// Variant-independent alternatives.
    ///
    /// `tutuq` is the exception to the "don't repeat the base character"
    /// rule: spec §2 "Long-press" has the Gboard-style quote family slide
    /// *starting* on the plain tutuq sign itself, so it is included here as
    /// the first entry — unlike every other letter, whose own glyph is never
    /// part of its own popup.
    private static let baseVariants: [String: [String]] = [
        "ö": ["o", "ō", "ô"],
        "ğ": ["g", "ģ"],
        "ş": ["s", "ś"],
        "ç": ["ć"],
        tutuq: tutuqQuoteFamily
    ]

    /// Long-press alternatives of one letter on one layout.
    ///
    /// On a layout without W and C (spec §2, mandatory rule) `Ç` offers `c`
    /// first and `V` offers `w`, so `www.` and e-mail addresses remain
    /// typeable. On `alphabet_wc` / `qwerty_wc` both letters have their own
    /// key, so the rule is not applied.
    static func longPressOptions(for letter: String, variant: LayoutVariant) -> [String] {
        if !variant.hasWC {
            if letter == "ç" {
                return ["c", "ć"]
            }
            if letter == "v" {
                return ["w"]
            }
        }
        return baseVariants[letter] ?? []
    }

    // MARK: - `qwerty_uz` extras (LAYOUT_SPEC.md §2)

    /// What `qwerty_uz` moves to the middle of the toolbar, left to right.
    static let qwertyUzToolbar: [String] = ["ö", "ğ", tutuq]

    /// The 9-letter second row is centred: half a key of blank on each side.
    static let qwertyUzIndents: [CGFloat] = [0, 0.5, 0]

    /// `o` and `g` carry `ö` and `ğ` as corner hints, always visible.
    static let qwertyUzHints: [String: String] = ["o": "ö", "g": "ğ"]

    /// Complete long-press rows, used as they are (no digit added).
    /// `o`: `ō ô 9 ö` with the `9` above the key and `ö` to its right.
    static let qwertyUzPinned: [String: [String]] = [
        "o": ["ō", "ô", "9", "ö"],
        "g": ["ğ", "ģ"]
    ]
    static let qwertyUzPinnedAnchors: [String: Int] = ["o": 2]

    // MARK: - `qwerty_en` extras

    /// The new letters hide behind their old ones, shown as hints.
    static let qwertyEnHints: [String: String] = ["o": "ö", "g": "ğ", "s": "ş", "c": "ç"]
    static let qwertyEnPinned: [String: [String]] = [
        "o": ["ō", "ô", "9", "ö"],
        "g": ["ğ", "ģ"],
        "s": ["ş", "ś"],
        "c": ["ç", "ć"]
    ]

    /// Complete long-press rows of the two QWERTY variants, and the entry above the key where that is
    /// not the first one (`o` is arranged the same on both).
    static func pinned(for variant: LayoutVariant) -> [String: [String]] {
        switch variant {
        case .qwertyUz: return qwertyUzPinned
        case .qwertyEn: return qwertyEnPinned
        default: return [:]
        }
    }

    static func phoneHints(for variant: LayoutVariant) -> [String: String] {
        switch variant {
        case .qwertyUz: return qwertyUzHints
        case .qwertyEn: return qwertyEnHints
        default: return [:]
        }
    }

    // MARK: - Old alphabet → new alphabet

    /// Reference table shown in the host app (spec §1).
    struct LegacyPair: Identifiable, Equatable {
        let legacy: String
        let modern: String
        var id: String { legacy }
    }

    static let legacyTable: [LegacyPair] = [
        LegacyPair(legacy: "w", modern: "ş"),
        LegacyPair(legacy: "c", modern: "ç"),
        LegacyPair(legacy: "oʻ", modern: "ö"),
        LegacyPair(legacy: "gʻ", modern: "ğ"),
        LegacyPair(legacy: "sh", modern: "ş"),
        LegacyPair(legacy: "ch", modern: "ç"),
        LegacyPair(legacy: "ʼ", modern: "ʼ")
    ]

    // MARK: - Layout construction
    //
    // Rows are turned into `KeyRow`s by `LanguageCatalog.letterRows(language:
    // variant:)`, which does the same job for every language.

    /// Optional always-visible digit row (`number_row_enabled`, spec §5).
    static func digitRow() -> KeyRow {
        KeyRow(row1Hints.map { Key.symbol($0) })
    }
}
