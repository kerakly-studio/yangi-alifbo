import CoreGraphics
import Foundation

/// The iPad letter and symbol pages (IPAD_PLAN.md, sections 4 and 5), with no toolbar. A port of
/// `LargeLayouts.kt` and the tablet part of `SymbolLayers.kt`: the same rows, keys, weights and symbols.
///
///     LARGE (13 inch class)                      MEDIUM (11 inch class)
///     ` 1 2 3 4 5 6 7 8 9 0 - =   ⌫              ⇥ Q Ş E R T Y U I O P  ⌫
///     ⇥ Q W E R T Y U I O P Ö Ğ \               ⇪/UZ A S D F G H J K L Ğ Ö ʼ  ⏎
///     ⇪/UZ A S D F G H J K L ; ʼ  ⏎             ⇧ Z X Ç V B N M  ⇧
///     ⇧ Z X Ç V B N M , . /  ⇧                  🌐 ?123 😀 📋 [  space  ] , !  . ?  ⌨↓
///     🌐 ?123 😀 📋 [   space   ] ?123 ⌨↓
///
/// The MEDIUM drawing is Uzbek (new alphabet); the other Latin and Russian pages keep the system keyboard's rows:
/// no Enter after the home row, `, !` `. ?` and Enter on the third row, `?123` on both sides of the space bar.
///
/// LARGE has a permanent number row of two-symbol keys: a tap types the bottom symbol, a manual Shift (and a
/// downward flick) the top one. The language's extra letters (`ö ğ ʼ` on the default layout) take the place of the
/// system keyboard's `[ ] \ ; '` keys; the symbols they push out move to the long-press palette of a neighbouring
/// key. MEDIUM has no number row, and each letter shows its digit or symbol in the corner.
enum LargeLayouts {

    /// The Uzbek MEDIUM home row: a narrow language key (the Enter behind the letters is at least `enterKey` wide).
    private static let mediumLanguageWeight: CGFloat = 1.2
    private static let mediumEnterWeight: CGFloat = 1.7
    /// Long press on these Latin letters offers the new letter first (Uzbek MEDIUM).
    private static let newForOld: [String: String] = ["s": "ş", "c": "ç"]

    /// Row width in key units: every row is stretched (by its wide keys) to the same total.
    static let unitsLarge: CGFloat = 14.6
    static let unitsMedium: CGFloat = 13.6
    /// The 11 inch system keyboard's Tab key over its 56pt letter key.
    static let mediumTabWeight: CGFloat = 1.295
    /// The system keyboard's rows of the 13 inch iPad add up to a little different totals (key width 64pt in all of
    /// them): the caps row 14.7, the shift row 14.8, the bottom row 15.4 with our extra emoji and clipboard keys.
    static let unitsLargeCapsRow: CGFloat = 14.7
    static let unitsLargeShiftRow: CGFloat = 14.8
    static let unitsLargeBottom: CGFloat = 15.4


    static func units(for screen: ScreenClass) -> CGFloat {
        screen == .large ? unitsLarge : unitsMedium
    }

    private static let numberPairs: [(String, String)] = [
        ("`", "~"), ("1", "!"), ("2", "@"), ("3", "#"), ("4", "$"), ("5", "%"), ("6", "^"),
        ("7", "&"), ("8", "*"), ("9", "("), ("0", ")"), ("-", "_"), ("=", "+")
    ]

    /// The system keyboard's `[ ] \ ; '` keys, bottom symbol first, in the order they sit on the rows.
    private static let slots: [(String, String)] = [
        ("[", "{"), ("]", "}"), ("\\", "|"), (";", ":"), ("'", "\"")
    ]

    /// The slots the language's extra letters take, in this order: after the first two, the `'` key.
    private static let slotOrder = [0, 1, 4, 2, 3]

    /// What the 11 inch system keyboard draws in the corner of each letter key, row by row.
    private static let cornerSymbols: [[String]] = [
        UzAlphabet.row1Hints,
        ["@", "#", "$", "&", "*", "(", ")", "'", "\""],
        ["%", "-", "+", "=", "/", ";", ":"]
    ]

    // MARK: - Letter pages

    /// - Parameters:
    ///   - multiLanguage: several languages are enabled: the key at the start of the second row is the
    ///     language switch; otherwise it is Caps Lock.
    ///   - showGlobe: the system keyboard switch (the globe) is shown; without it the space bar takes its width.
    static func letters(language: KeyboardLanguage,
                        variant: LayoutVariant,
                        screen: ScreenClass,
                        spaceTitle: String,
                        field: FieldKind,
                        returnKeyTitle: String,
                        returnKeyAccent: Bool,
                        multiLanguage: Bool,
                        showGlobe: Bool) -> [KeyRow] {
        precondition(screen.isTablet, "the phone has its own builder")
        if language.rawValue == "uz_cyrl" {
            return cyrillicTablet(spaceTitle: spaceTitle,
                                  returnKeyTitle: returnKeyTitle,
                                  returnKeyAccent: returnKeyAccent,
                                  multiLanguage: multiLanguage,
                                  showGlobe: showGlobe)
        }
        let source = LanguageCatalog.rows(for: language, variant: variant)
        let extras = LanguageCatalog.tabletExtraKeys(language: language, variant: variant).map { $0.label }
        let enter = enterKey(title: returnKeyTitle, accent: returnKeyAccent)
        let punctuation = LanguagePunctuation.key(for: language.rawValue, field: field)
        let comma = field == .url ? "/" : (field == .email ? "@" : ",")
        let bottom = bottomRow(layerKey: Key.layerSwitch(label: "?123", target: .symbols1),
                               spaceTitle: spaceTitle, units: screen == .large ? unitsLargeBottom : unitsMedium, showGlobe: showGlobe)

        if screen == .large {
            let rows = source.map { row in
                row.map { LanguageCatalog.tabletLetterKey($0, corner: nil, language: language, variant: variant) }
            }
            let slotKeys = self.slotKeys(extras: extras, language: language, variant: variant)
            let first = fit([tabKey()] + rows[0] + Array(slotKeys.prefix(3)), unitsLarge) { $0.kind == .tab }
            let second = fit([capsOrLanguageKey(spaceTitle: spaceTitle, multiLanguage: multiLanguage)]
                             + rows[1] + Array(slotKeys.dropFirst(3)) + [enter], unitsLargeCapsRow) { $0.kind == .enter }
            let third = fit([shiftKey()] + rows[2]
                            + [commaKey(comma, top: "<", punctuation: punctuation),
                               periodKey(top: ">", punctuation: punctuation),
                               Key(label: "/", output: "/", kind: .letter, top: "?"),
                               shiftKey()], unitsLargeShiftRow) { $0.kind == .shift }
            return [KeyRow(numberRowKeys(), heightFactor: KeySizing.numberRowFactor), KeyRow(first), KeyRow(second), KeyRow(third), bottom]
        }

        let rows = source.enumerated().map { r, row in
            row.enumerated().map { i, letter -> Key in
                let corner = cornerSymbols.indices.contains(r) && cornerSymbols[r].indices.contains(i)
                    ? cornerSymbols[r][i] : nil
                let key = LanguageCatalog.tabletLetterKey(letter, corner: corner, language: language, variant: variant)
                guard language == .uzNew, let new = newForOld[letter] else { return key }
                return withLongPress(key, [new] + key.longPress.filter { $0 != new }, anchor: 0)
            }
        }
        // The language's extra letters end the home row, `Ğ Ö ʼ` (the first two swapped from the toolbar's order).
        let ordered = extras.count >= 2 ? [extras[1], extras[0]] + extras.dropFirst(2) : extras
        let extraKeys = ordered.map { LanguageCatalog.tabletLetterKey($0, corner: nil, language: language, variant: variant) }
        let first = fit([tabKey(weight: mediumTabWeight)] + rows[0] + [backspaceKey()], unitsMedium) { $0.kind == .backspace }
        if language == .uzNew {
            let home = rows[1] + extraKeys
            // A home row of twelve letters (`qwerty_uz`) is wider than the page: its keys give a little.
            let homeUnits = max(unitsMedium, mediumLanguageWeight + CGFloat(home.count) + mediumEnterWeight)
            let second = fit([capsOrLanguageKey(spaceTitle: spaceTitle, multiLanguage: multiLanguage, weight: mediumLanguageWeight)]
                             + home + [enter], homeUnits) { $0.kind == .enter }
            let third = fit([shiftKey()] + rows[2] + [shiftKey()], unitsMedium) { $0.kind == .shift }
            let marks = [flickFirst(commaKey(comma, top: "!", punctuation: punctuation)),
                         flickFirst(periodKey(top: "?", punctuation: punctuation))]
            let marked = bottomRow(layerKey: Key.layerSwitch(label: "?123", target: .symbols1),
                                   spaceTitle: spaceTitle, units: unitsMedium, showGlobe: showGlobe, marks: marks)
            return [KeyRow(first), KeyRow(second), KeyRow(third), marked]
        }
        let second = fit([capsOrLanguageKey(spaceTitle: spaceTitle, multiLanguage: multiLanguage, weight: 1.6)]
                         + rows[1] + extraKeys, unitsMedium) { $0.kind == .capsLock || $0.kind == .language }
        // Enter takes the place of the right Shift (the 11 inch system keyboard has Return on the home row).
        let third = fit([shiftKey()] + rows[2]
                        + [commaKey(comma, top: "!", punctuation: punctuation),
                           periodKey(top: "?", punctuation: punctuation),
                           enter], unitsMedium) { $0.kind == .shift || $0.kind == .enter }
        return [KeyRow(first), KeyRow(second), KeyRow(third), bottom]
    }

    /// The five keys at the ends of the first two rows: the system keyboard's `[{ ]} \| ;: '"`, with the language's
    /// extra letters taking the first slots of `slotOrder`. The symbols a letter pushes out go to the long-press
    /// palette of the first of the slots `\|`, `;:`, `'"` that is left (dropped when none is).
    private static func slotKeys(extras: [String], language: KeyboardLanguage, variant: LayoutVariant) -> [Key] {
        var taken: [Int: String] = [:]
        for (index, letter) in extras.prefix(slotOrder.count).enumerated() {
            taken[slotOrder[index]] = letter
        }
        var pushedOut: [String] = []
        for slot in taken.keys.sorted() {
            if slot == 4 && taken[slot] == UzAlphabet.tutuq { continue } // the tutuq key keeps the `"` on top
            pushedOut.append(slots[slot].0)
            pushedOut.append(slots[slot].1)
        }
        // Bottom symbols first, then the top ones: `[ ] { }`.
        let ordered = pushedOut.enumerated().filter { $0.offset % 2 == 0 }.map { $0.element }
            + pushedOut.enumerated().filter { $0.offset % 2 == 1 }.map { $0.element }
        let target = [2, 3, 4].first { taken[$0] == nil }
        return slots.indices.map { slot -> Key in
            if let letter = taken[slot] {
                let key = LanguageCatalog.tabletLetterKey(letter, corner: nil, language: language, variant: variant)
                if slot == 4 && letter == UzAlphabet.tutuq {
                    return withTop(key, "\"")
                }
                return key
            }
            let (bottom, top) = slots[slot]
            let palette: [String]
            if slot == 4 {
                palette = UzAlphabet.quoteFamilyForDoubleQuoteKey
            } else if slot == target {
                palette = [bottom, top] + ordered
            } else {
                palette = []
            }
            return Key(label: bottom, output: bottom, kind: .letter, longPress: palette, top: top)
        }
    }

    private static func withLongPress(_ key: Key, _ longPress: [String], anchor: Int) -> Key {
        Key(label: key.label, output: key.output, weight: key.weight, kind: key.kind, hint: key.hint,
            longPress: longPress, longPressAnchor: anchor,
            longPressColumns: key.longPressColumns, longPressCellScale: key.longPressCellScale,
            flat: key.flat, accent: key.accent, top: key.top, mergeWithBelow: key.mergeWithBelow)
    }

    /// Long press, lifted without sliding, types the symbol a flick types; a field palette without it stays.
    private static func flickFirst(_ key: Key) -> Key {
        guard let top = key.top, let at = key.longPress.firstIndex(of: top) else { return key }
        return withLongPress(key, key.longPress, anchor: at)
    }

    private static func withTop(_ key: Key, _ top: String) -> Key {
        Key(label: key.label, output: key.output, weight: key.weight, kind: key.kind, hint: key.hint,
            longPress: key.longPress, longPressAnchor: key.longPressAnchor,
            longPressColumns: key.longPressColumns, longPressCellScale: key.longPressCellScale,
            flat: key.flat, accent: key.accent, top: top, mergeWithBelow: key.mergeWithBelow)
    }

    // MARK: - Symbol pages

    /// A symbol page on an iPad has the structure of the letter page, so switching never resizes it and the keys are
    /// as wide as the letters: the two-symbol number row (large only), then rows of 13 and 11 (large) or 12 and 10
    /// (medium) symbols, then the marks in the middle of the third row. Page one is the everyday punctuation, page
    /// two the brackets, maths and currencies.
    static func symbolPage(page: Int,
                           screen: ScreenClass,
                           spaceTitle: String,
                           returnKeyTitle: String,
                           returnKeyAccent: Bool,
                           showGlobe: Bool) -> [KeyRow] {
        let large = screen == .large
        let total = units(for: screen)
        let one = page == 0
        let pair: ([String], [String])
        switch (large, one) {
        case (true, true): pair = tablet1Large
        case (true, false): pair = tablet2Large
        case (false, true): pair = tablet1Medium
        case (false, false): pair = tablet2Medium
        }
        var rows: [KeyRow] = []
        if large {
            rows.append(KeyRow(numberRowKeys(), heightFactor: KeySizing.numberRowFactor))
            rows.append(KeyRow(fit([tabKey()] + pair.0.map(symbolKey), total) { $0.kind == .tab }))
        } else {
            rows.append(KeyRow(fit(pair.0.map(symbolKey) + [backspaceKey()], total) { $0.kind == .backspace }))
        }
        let framing = one ? Key.layerSwitch(label: "#+=", target: .symbols2, weight: large ? 1.9 : 1.6)
                          : Key.layerSwitch(label: "123", target: .symbols1, weight: large ? 1.9 : 1.6)
        rows.append(KeyRow(fit([framing] + pair.1.map(symbolKey)
                               + [enterKey(title: returnKeyTitle, accent: returnKeyAccent)], large ? unitsLargeCapsRow : total) { $0.kind == .enter }))
        let marks = (large ? tabletMarksLarge : tabletMarksMedium).map(symbolKey)
        let side = (total - CGFloat(marks.count)) / 2
        rows.append(KeyRow([Key.spacer(side)] + marks + [Key.spacer(side)]))
        rows.append(bottomRow(layerKey: Key.layerSwitch(label: "ABC", target: .letters),
                              spaceTitle: spaceTitle, units: large ? unitsLargeBottom : total, showGlobe: showGlobe))
        return rows
    }

    private static let tablet1Large: ([String], [String]) = (
        ["-", "/", ":", ";", "(", ")", "$", "&", "@", "\"", "#", "%", "*"],
        ["[", "]", "{", "}", "<", ">", "^", "+", "=", "_", "–"]
    )
    private static let tablet2Large: ([String], [String]) = (
        ["€", "£", "¥", "₽", "₸", "¢", "°", "‰", "©", "®", "™", "§", "¶"],
        ["\\", "|", "«", "»", "\u{201C}", "\u{201D}", "\u{201A}", "\u{201E}", "\u{2018}", "\u{2019}", "±"]
    )
    private static let tablet1Medium: ([String], [String]) = (
        ["1", "2", "3", "4", "5", "6", "7", "8", "9", "0", "-", "/"],
        [":", ";", "(", ")", "$", "&", "@", "\"", "#", "%"]
    )
    private static let tablet2Medium: ([String], [String]) = (
        ["[", "]", "{", "}", "#", "%", "^", "*", "+", "=", "_", "\\"],
        ["|", "~", "<", ">", "€", "£", "¥", "•", "°", "©"]
    )
    private static let tabletMarksLarge = [".", ",", "?", "!", UzAlphabet.tutuq, "'", "•", "…", "¿", "¡"]
    private static let tabletMarksMedium = [".", ",", "?", "!", UzAlphabet.tutuq, "'", "…", "¿", "¡"]

    private static func symbolKey(_ glyph: String) -> Key {
        Key.symbol(glyph, longPress: SymbolLayer.longPress(for: glyph))
    }

    // MARK: - Shared keys

    /// The number row of the large layout: 13 two-symbol keys and backspace. Also on the symbol pages.
    static func numberRowKeys() -> [Key] {
        fit(numberPairs.map { bottom, top in
            Key(label: bottom, output: bottom, kind: .letter, longPress: SymbolLayer.longPress(for: bottom), top: top)
        } + [backspaceKey()], unitsLarge) { $0.kind == .backspace }
    }

    /// The bottom row of every iPad page: `🌐 ?123 😀 📋 [space] ?123 ⌨↓`. The two layer keys are the same key
    /// (`?123` on the letters, `ABC` on the symbol pages). With `marks` (the Uzbek MEDIUM letters) those keys
    /// stand right of the space bar, in the place of the second layer key.
    static func bottomRow(layerKey: Key, spaceTitle: String, units: CGFloat, showGlobe: Bool, marks: [Key] = []) -> KeyRow {
        // The weights are the system keyboard's widths over its 64pt (13 inch) or 56pt (11 inch) letter key.
        let large = abs(units - unitsLargeBottom) < 0.01
        func layer(_ weight: CGFloat) -> Key {
            Key.layerSwitch(label: layerKey.label, target: LayerState(rawValue: layerKey.output ?? "") ?? .letters, weight: weight)
        }
        var keys: [Key] = []
        // Without a keyboard to switch to the globe is left out; the space bar takes over its width.
        if showGlobe {
            keys.append(Key(label: KeyboardLayout.globeLabel, output: nil, weight: large ? 1.45 : 1.06, kind: .globe))
        }
        keys.append(layer(large ? 1.45 : 1.06))
        keys.append(Key(label: "emoji", output: nil, weight: 1, kind: .emojiPicker))
        keys.append(Key(label: "clipboard", output: nil, weight: 1, kind: .clipboard))
        keys.append(Key(label: "", output: " ", weight: 5, kind: .space,
                        hint: spaceTitle.isEmpty ? nil : spaceTitle))
        keys += marks.isEmpty ? [layer(large ? 2.25 : 1.59)] : marks
        keys.append(Key(label: "hide", output: nil, weight: large ? 2.25 : 1.59, kind: .hideKeyboard))
        return KeyRow(fit(keys, units) { $0.kind == .space })
    }

    private static func tabKey(weight: CGFloat = 1.6) -> Key { Key(label: "tab", output: "\t", weight: weight, kind: .tab) }

    private static func shiftKey() -> Key { Key(label: "shift", output: nil, weight: 1.5, kind: .shift) }

    private static func backspaceKey() -> Key { Key(label: "backspace", output: nil, weight: 1.5, kind: .backspace) }

    private static func enterKey(title: String, accent: Bool) -> Key {
        Key(label: title, output: "\n", weight: 1.7, kind: .enter, accent: accent)
    }

    private static func capsOrLanguageKey(spaceTitle: String, multiLanguage: Bool, weight: CGFloat = 1.85) -> Key {
        multiLanguage
            ? Key(label: spaceTitle, output: nil, weight: weight, kind: .language)
            : Key(label: "capslock", output: nil, weight: weight, kind: .capsLock)
    }

    private static func commaKey(_ comma: String, top: String, punctuation: PunctuationKey) -> Key {
        Key(label: comma, output: comma, kind: .punctuation,
            longPress: punctuation.variants, longPressAnchor: punctuation.anchor,
            longPressColumns: punctuation.columns, longPressCellScale: punctuation.cellScale, top: top)
    }

    private static func periodKey(top: String, punctuation: PunctuationKey) -> Key {
        Key(label: ".", output: ".", kind: .punctuation,
            longPress: punctuation.variants, longPressAnchor: punctuation.anchor,
            longPressColumns: punctuation.columns, longPressCellScale: punctuation.cellScale, top: top)
    }

    /// Gives the keys `flex` picks the width that makes the row `units` wide (never below one unit each), so rows
    /// of different content still end at the same edge and the keys of different rows have the same width.
    static func fit(_ keys: [Key], _ units: CGFloat, flex: (Key) -> Bool) -> [Key] {
        let flexCount = keys.filter(flex).count
        guard flexCount > 0 else { return keys }
        let fixed = keys.filter { !flex($0) }.reduce(CGFloat.zero) { $0 + $1.weight }
        let each = max((units - fixed) / CGFloat(flexCount), 1)
        return keys.map { key in
            flex(key) ? Key(label: key.label, output: key.output, weight: each, kind: key.kind, hint: key.hint,
                            longPress: key.longPress, longPressAnchor: key.longPressAnchor,
                            longPressColumns: key.longPressColumns, longPressCellScale: key.longPressCellScale,
                            flat: key.flat, accent: key.accent, top: key.top, mergeWithBelow: key.mergeWithBelow) : key
        }
    }

    // MARK: - Cyrillic tablet (uz_cyrl)

    /// Full Cyrillic tablet layout (QISM 5), same for LARGE and MEDIUM.
    /// Row 0: 13 symbol-primary keys (symbols typed on press, digits via flick/long-press) + ⌫ 1.5u
    /// Row 1: ё й ц у к е н г ш щ з х ъ + Enter(1.5u, L-top, mergeWithBelow)
    /// Row 2: ЎЗ(1.5u) + ф ы в а п р о л д ж э + Enter(2.0u, L-bottom)
    /// Row 3: Shift(2.0u) + я ч с м и т ь б ю + [?/] + Shift(2.5u)
    /// Row 4: ?123(1.5u) emoji(1u) clipboard(1u) space(7.5u) ?123(2u) hide(1.5u)
    static func cyrillicTablet(spaceTitle: String,
                               returnKeyTitle: String,
                               returnKeyAccent: Bool,
                               multiLanguage: Bool,
                               showGlobe: Bool) -> [KeyRow] {
        let units: CGFloat = 14.5

        // Row 0: symbols PRIMARY, digits secondary (hint + longPress); 13×1u + ⌫1.5u = 14.5u
        struct R0Key { let sym: String; let sec: String; let isLetter: Bool }
        let row0Spec: [R0Key] = [
            R0Key(sym: "`",  sec: "~",  isLetter: false),
            R0Key(sym: "!",  sec: "1",  isLetter: false),
            R0Key(sym: "\"", sec: "2",  isLetter: false),
            R0Key(sym: "ў",  sec: "3",  isLetter: true),
            R0Key(sym: "қ",  sec: "4",  isLetter: true),
            R0Key(sym: "%",  sec: "5",  isLetter: false),
            R0Key(sym: ":",  sec: "6",  isLetter: false),
            R0Key(sym: "ғ",  sec: "7",  isLetter: true),
            R0Key(sym: "*",  sec: "8",  isLetter: false),
            R0Key(sym: "(",  sec: "9",  isLetter: false),
            R0Key(sym: ")",  sec: "0",  isLetter: false),
            R0Key(sym: "ҳ",  sec: "-",  isLetter: true),
            R0Key(sym: "+",  sec: "=",  isLetter: false),
        ]
        let row0 = row0Spec.map { k in
            Key(label: k.sym, output: k.sym, weight: 1, kind: k.isLetter ? .letter : .letter,
                hint: k.sec, longPress: [k.sec])
        } + [Key(label: "backspace", output: nil, weight: 1.5, kind: .backspace)]

        // Row 1: ё + 12 letters (no hints) + Enter 1.5u (L-top, mergeWithBelow)
        let row1Letters = ["ё","й","ц","у","к","е","н","г","ш","щ","з","х","ъ"].map {
            Key(label: $0, output: $0, kind: .letter)
        }
        let enterMerge = Key(label: returnKeyTitle, output: "\n", weight: 1.5, kind: .enter,
                             accent: returnKeyAccent, mergeWithBelow: true)
        let row1 = row1Letters + [enterMerge]  // 13×1u + 1.5u = 14.5u

        // Row 2: ЎЗ(1.5u) + 11 letters (hints) + Enter(2.0u, L-bottom)
        let row2Letters = ["ф","ы","в","а","п","р","о","л","д","ж","э"].map {
            Key(label: $0, output: $0, kind: .letter)
        }
        let row2Hints = ["@", "#", "$", "&", "*", "(", ")", "'", "\""]
        let row2LetterKeys = row2Letters.enumerated().map { i, key -> Key in
            guard i < row2Hints.count else { return key }
            let hint = row2Hints[i]
            return Key(label: key.label, output: key.output, kind: key.kind, hint: hint,
                       longPress: [hint])
        }
        let capsKey = multiLanguage
            ? Key(label: spaceTitle, output: nil, weight: 1.5, kind: .language)
            : Key(label: "capslock", output: nil, weight: 1.5, kind: .capsLock)
        let enterNormal = Key(label: returnKeyTitle, output: "\n", weight: 2.0, kind: .enter,
                              accent: returnKeyAccent)
        let row2 = [capsKey] + row2LetterKeys + [enterNormal]  // 1.5+11+2.0=14.5u

        // Row 3: Shift(2.0u) + 9 letters (hints) + [?/](1u) + Shift(2.5u) = 14.5u
        let row3Letters = ["я","ч","с","м","и","т","ь","б","ю"]
        let row3Hints = ["%", "-", "+", "=", "/", ";", ":"]
        let row3LetterKeys = row3Letters.enumerated().map { i, letter -> Key in
            let hint = i < row3Hints.count ? row3Hints[i] : nil
            if let hint = hint {
                return Key(label: letter, output: letter, kind: .letter, hint: hint, longPress: [hint])
            }
            return Key(label: letter, output: letter, kind: .letter)
        }
        let slashQ = Key(label: "?", output: "?", kind: .punctuation, hint: "/",
                         longPress: ["?", "/", "\\", "|"])
        let row3 = [Key(label: "shift", output: nil, weight: 2.0, kind: .shift)] +
            row3LetterKeys +
            [slashQ] +
            [Key(label: "shift", output: nil, weight: 2.5, kind: .shift)]

        // Row 4: ?123(1.5) emoji(1) clipboard(1) space(flex→7.5) ?123(2) hide(1.5) = 14.5u
        let layerKey = Key.layerSwitch(label: "?123", target: .symbols1)
        func layer(_ weight: CGFloat) -> Key {
            Key.layerSwitch(label: layerKey.label, target: .symbols1, weight: weight)
        }
        var bottomKeys: [Key] = []
        if showGlobe {
            bottomKeys.append(Key(label: KeyboardLayout.globeLabel, output: nil, weight: 1.0, kind: .globe))
        }
        bottomKeys.append(layer(1.5))
        bottomKeys.append(Key(label: "emoji", output: nil, weight: 1, kind: .emojiPicker))
        bottomKeys.append(Key(label: "clipboard", output: nil, weight: 1, kind: .clipboard))
        bottomKeys.append(Key(label: "", output: " ", weight: 5, kind: .space,
                              hint: spaceTitle.isEmpty ? nil : spaceTitle))
        bottomKeys.append(layer(2.0))
        bottomKeys.append(Key(label: "hide", output: nil, weight: 1.5, kind: .hideKeyboard))
        let bottom = KeyRow(fit(bottomKeys, units) { $0.kind == .space })

        return [
            KeyRow(row0, heightFactor: KeySizing.numberRowFactor),
            KeyRow(row1),
            KeyRow(row2),
            KeyRow(row3),
            bottom,
        ]
    }
}

extension Key {
    /// A key of the number row (`` ` `` 1 to 0 `-` `=`): the system keyboard draws its two symbols smaller than the
    /// two-symbol keys of the letter rows.
    var isNumberRowKey: Bool {
        top != nil && Key.numberRowLabels.contains(label)
    }

    private static let numberRowLabels: Set<String> = ["`", "1", "2", "3", "4", "5", "6", "7", "8", "9", "0", "-", "="]
}
