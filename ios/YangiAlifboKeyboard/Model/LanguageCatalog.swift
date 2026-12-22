import Foundation

/// The single place where every language's rows live (spec §5a).
///
/// `uz_new` forwards to `UzAlphabet` (five `layout_variant` layouts); the other
/// languages keep their rows here, copied verbatim from the spec. Row building
/// — number hints on the first ten keys, shift and backspace around row 3 — is
/// shared by all of them, so a new language only has to supply three rows.
enum LanguageCatalog {

    // MARK: - Rows (LAYOUT_SPEC.md §5a, copied verbatim)

    /// `uz_cyrl` — Uzbek Cyrillic ЙЦУКЕН.
    private static let uzbekCyrillicRows: [[String]] = [
        ["й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х"],
        ["ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж", "э"],
        ["я", "ч", "с", "м", "и", "т", "ь", "б", "ю"]
    ]

    /// The Uzbek letters the phone's `uz_cyrl` keeps in the toolbar.
    static let uzbekCyrillicToolbar = ["ў", "қ", "ғ", "ҳ", "ъ"]

    /// `ru` — standard Russian ЙЦУКЕН.
    private static let russianRows: [[String]] = [
        ["й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х", "ъ"],
        ["ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж", "э"],
        ["я", "ч", "с", "м", "и", "т", "ь", "б", "ю"]
    ]

    /// `en` — standard QWERTY.
    private static let englishRows: [[String]] = [
        ["q", "w", "e", "r", "t", "y", "u", "i", "o", "p"],
        ["a", "s", "d", "f", "g", "h", "j", "k", "l"],
        ["z", "x", "c", "v", "b", "n", "m"]
    ]

    /// `kaa` — same base as `en`; the extra letters live in the long-press
    /// popups and `ʼ` closes row 2 (spec §5a).
    private static let karakalpakRows: [[String]] = [
        englishRows[0],
        englishRows[1] + [UzAlphabet.tutuq],
        englishRows[2]
    ]

    /// The three letter rows of a language, top to bottom.
    static func rows(for language: KeyboardLanguage,
                     variant: LayoutVariant) -> [[String]] {
        switch language {
        case .uzNew:
            return UzAlphabet.rows(for: variant)
        case .uzCyrl:
            return uzbekCyrillicRows
        case .ru:
            return russianRows
        case .en:
            return englishRows
        case .kaa:
            return karakalpakRows
        }
    }

    // MARK: - Long press

    /// Long-press alternatives of one letter, for one language.
    static func longPressOptions(for letter: String,
                                 language: KeyboardLanguage,
                                 variant: LayoutVariant) -> [String] {
        switch language {
        case .uzNew:
            return UzAlphabet.longPressOptions(for: letter, variant: variant)
        case .uzCyrl:
            return LanguageVariants.uzbekCyrillic[letter] ?? []
        case .ru:
            return LanguageVariants.russian[letter] ?? []
        case .en:
            return LanguageVariants.english[letter] ?? []
        case .kaa:
            return LanguageVariants.karakalpak[letter] ?? []
        }
    }

    // MARK: - Toolbar letters and row building (shared by every language)

    /// `true` for the one layout that moves letters up to the toolbar.
    private static func usesQwertyUzExtras(language: KeyboardLanguage,
                                           variant: LayoutVariant) -> Bool {
        language == .uzNew && variant == .qwertyUz
    }

    /// Letters shown in the middle of the phone's toolbar (`ö ğ ʼ` on `qwerty_uz`, `ў қ ғ ҳ ъ` on `uz_cyrl`).
    static func toolbarKeys(language: KeyboardLanguage, variant: LayoutVariant) -> [Key] {
        toolbarLetters(language: language, variant: variant).map { letter in
            Key.letter(letter, longPress: longPressOptions(for: letter,
                                                           language: language,
                                                           variant: variant))
        }
    }

    /// The letters an iPad page needs extra keys for: only `qwerty_uz` has no other place for them.
    static func tabletExtraKeys(language: KeyboardLanguage, variant: LayoutVariant) -> [Key] {
        guard usesQwertyUzExtras(language: language, variant: variant) else { return [] }
        return toolbarKeys(language: language, variant: variant)
    }

    private static func toolbarLetters(language: KeyboardLanguage, variant: LayoutVariant) -> [String] {
        if language == .uzCyrl { return uzbekCyrillicToolbar }
        return usesQwertyUzExtras(language: language, variant: variant) ? UzAlphabet.qwertyUzToolbar : []
    }

    /// `qwerty_en` looks like the system's English keyboard: no toolbar of ours (the suggestion strip is
    /// the predictive bar), a centred nine-letter second row, and the system's bottom row.
    static func isSystemEnglish(language: KeyboardLanguage, variant: LayoutVariant) -> Bool {
        language == .uzNew && variant == .qwertyEn
    }

    /// `false` where the phone has no toolbar row: `uz_new` other than `qwerty_uz`. There is nothing to put in
    /// its middle, so the emoji key goes to the bottom row and there is no clipboard key.
    static func hasPhoneToolbar(language: KeyboardLanguage, variant: LayoutVariant) -> Bool {
        language != .uzNew || variant == .qwertyUz
    }

    /// Rows for the layout picker's miniature: the toolbar letters on top, when
    /// the layout has any, then the three letter rows.
    static func previewRows(for language: KeyboardLanguage,
                            variant: LayoutVariant) -> [[String]] {
        var result = rows(for: language, variant: variant)
        let toolbar = toolbarLetters(language: language, variant: variant)
        if !toolbar.isEmpty {
            result.insert(toolbar, at: 0)
        }
        return result
    }

    /// One letter key: digit hint and long press on row 1, and the `qwerty_uz`
    /// hints (`o` shows `ö`) with their complete pinned palettes.
    private static func letterKey(_ letter: String,
                                  digit: String?,
                                  showsHints: Bool,
                                  language: KeyboardLanguage,
                                  variant: LayoutVariant) -> Key {
        let pinnedRows = language == .uzNew ? UzAlphabet.pinned(for: variant) : [:]
        var options: [String] = []
        if let digit {
            options.append(digit)
        }
        options.append(contentsOf: longPressOptions(for: letter,
                                                    language: language,
                                                    variant: variant))
        var anchor = 0
        if let pinned = pinnedRows[letter] {
            options = pinned
            anchor = UzAlphabet.qwertyUzPinnedAnchors[letter] ?? 0
        }
        // The `ö` / `ğ` hint shows even with the number row on; digits do not.
        let hint: String? = (language == .uzNew ? UzAlphabet.phoneHints(for: variant)[letter] : nil)
            ?? (showsHints ? digit : nil)
        return Key.letter(letter, hint: hint, longPress: options, longPressAnchor: anchor)
    }

    /// A letter key of an iPad page (`LargeLayouts`): no corner hint of the phone layout (`ö` on `o`, there are
    /// keys for them), only the 11 inch system keyboard's corner symbol (`corner`) on the medium layout. The corner
    /// symbol is also the first long-press entry; a letter whose own alternative must lead (`ç` offers `c`, `v`
    /// offers `w`) keeps it first, like Android's `leadingLongPress`.
    static func tabletLetterKey(_ letter: String,
                                corner: String?,
                                language: KeyboardLanguage,
                                variant: LayoutVariant) -> Key {
        var options: [String]
        var anchor = 0
        if language == .uzNew, let pinned = UzAlphabet.pinned(for: variant)[letter] {
            options = pinned
            anchor = UzAlphabet.qwertyUzPinnedAnchors[letter] ?? 0
        } else {
            let base = longPressOptions(for: letter, language: language, variant: variant)
            let leading = language == .uzNew && !variant.hasWC && (letter == "ç" || letter == "v")
            let cornerList = corner.map { [$0] } ?? []
            options = leading ? base + cornerList : cornerList + base
        }
        // A pinned palette is used as is, so the corner symbol is added to it.
        if let corner, !options.contains(corner) {
            options.append(corner)
        }
        return Key.letter(letter, hint: corner, longPress: options, longPressAnchor: anchor)
    }

    /// The three letter rows as ready-to-render `KeyRow` values: shift and
    /// backspace around row 3, an indent around a short row 2, and the digits of
    /// row 1 reachable by long press.
    ///
    /// - Parameter showsHints: spec §2, the corner digits are drawn only when the
    ///   separate number row is **off**; the digit stays the first long-press
    ///   option either way.
    static func letterRows(language: KeyboardLanguage,
                           variant: LayoutVariant,
                           showsHints: Bool) -> [KeyRow] {
        let source = rows(for: language, variant: variant)
        guard source.count == 3 else { return [] }
        let extras = usesQwertyUzExtras(language: language, variant: variant)

        func keys(_ row: Int, digits: Bool) -> [Key] {
            source[row].enumerated().map { index, letter in
                let digit: String? = digits && index < UzAlphabet.row1Hints.count
                    ? UzAlphabet.row1Hints[index]
                    : nil
                return letterKey(letter, digit: digit, showsHints: showsHints,
                                 language: language, variant: variant)
            }
        }

        let top = KeyRow(keys(0, digits: true))
        let indent = extras || isSystemEnglish(language: language, variant: variant)
            ? UzAlphabet.qwertyUzIndents[1]
            : 0
        let middleKeys = keys(1, digits: false)
        let middle = indent > 0
            ? KeyRow([Key.spacer(indent)] + middleKeys + [Key.spacer(indent)])
            : KeyRow(middleKeys)
        let bottom = KeyRow(
            [Key(label: "shift", output: nil, weight: 1.5, kind: .shift)]
                + keys(2, digits: false)
                + [Key(label: "backspace", output: nil, weight: 1.5, kind: .backspace)]
        )
        return [top, middle, bottom]
    }
}
