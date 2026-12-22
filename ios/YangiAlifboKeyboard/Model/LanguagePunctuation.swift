import Foundation

/// Per-language overrides for the bottom row's punctuation palette (spec §5d).
///
/// Keyed by raw language id rather than tied to `KeyboardLanguage`, so a
/// language can declare its punctuation before it has a seat in the picker:
/// Arabic and Persian have no letter layout in `LanguageCatalog` yet. The lookup
/// is a no-op for any other id.
enum LanguagePunctuation {

    /// Fatha, damma, kasra, sukun, shadda, tanwin fath/damm/kasr, spec §5d.
    private static let harakat: [String] = [
        "\u{64E}", "\u{64F}", "\u{650}", "\u{652}", "\u{651}",
        "\u{64B}", "\u{64C}", "\u{64D}"
    ]

    /// Arabic comma (primary, first), Arabic semicolon, Arabic question mark.
    private static let arabicPunctuation: [String] = ["\u{60C}", "\u{61B}", "\u{61F}"]

    /// `ar` and `fa` share the same overrides.
    private static let overrides: [String: (tashkil: [String], comma: [String])] = [
        "ar": (tashkil: harakat, comma: arabicPunctuation),
        "fa": (tashkil: harakat, comma: arabicPunctuation)
    ]

    /// The punctuation key of a language in a field kind.
    static func key(for id: String, field: FieldKind) -> PunctuationKey {
        PunctuationKey.make(field: field,
                            commaOverride: overrides[id]?.comma ?? [],
                            periodOverride: overrides[id]?.tashkil ?? [])
    }
}
