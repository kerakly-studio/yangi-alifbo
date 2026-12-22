import CoreGraphics
import Foundation

/// A full set of rows for one `LayerState`.
///
/// Every layer ends up with the **same number of rows**, so the keyboard never
/// changes height when the user switches between letters and symbols: four rows
/// normally, five when `number_row_enabled` adds the digit row. The symbols
/// layer gets the same digit row and spreads its inventory over whatever is
/// left (`SymbolLayer`).
struct KeyboardLayout: Equatable {

    /// Row 0 is the toolbar, the rest are the key rows, top to bottom.
    let rows: [KeyRow]

    /// The page these rows belong to.
    var layer: LayerState = .letters

    var rowCount: Int { rows.count }

    /// Height of the key rows in letter-row units; the toolbar has a height of its own
    /// (`KeySizing.toolbarHeight`).
    var keyRowUnits: CGFloat {
        rows.filter { !$0.isToolbar }.reduce(CGFloat.zero) { $0 + $1.heightFactor }
    }

    /// The label of the globe key while it draws the globe icon.
    static let globeLabel = "globe"

    /// What the bottom row's globe position holds.
    ///
    /// On iPhones without a home button the system draws its own globe and
    /// microphone strip (`needsInputModeSwitchKey == false`), so a second globe
    /// would be a duplicate: the icon is only drawn when the system does not
    /// provide the key. The position is still useful for switching languages.
    enum GlobeKey: Equatable {
        /// The globe icon: next keyboard, or next language with several enabled.
        case icon
        /// The active language's code (`UZ`, `ЎЗ`) instead of the icon: tap cycles the
        /// enabled languages, a long press opens the list.
        case languageCode(String)
        /// No key at all; the space bar takes its width.
        case hidden
    }

    /// - Parameters:
    ///   - language: the active language (`active_language`, spec §5a).
    ///   - variant: the layout picked for `uz_new` (`layout_variant`, spec §2);
    ///     ignored by every other language.
    ///   - layer: which page to render.
    ///   - numberRow: `number_row_enabled` preference, default **on**
    ///     (spec §5). It adds a full digit row above every layer and switches
    ///     the letters' corner hints off.
    ///   - returnKeyTitle: localised title derived from `returnKeyType`.
    ///   - spaceTitle: label drawn on the space bar — the language code
    ///     (`UZ`, `ЎЗ`, `RU`, `EN`, `QQ`).
    static func make(language: KeyboardLanguage,
                     variant: LayoutVariant,
                     layer: LayerState,
                     numberRow: Bool,
                     returnKeyTitle: String,
                     returnKeyAccent: Bool = false,
                     spaceTitle: String,
                     globeKey: GlobeKey = .icon,
                     field: FieldKind = .text,
                     screen: ScreenClass = .phone,
                     multiLanguage: Bool = false) -> KeyboardLayout {
        if field.isPad {
            return NumberPad.make(kind: field, language: language,
                                  returnKeyTitle: returnKeyTitle, returnKeyAccent: returnKeyAccent)
        }
        if screen.isTablet {
            // An iPad has no toolbar row of ours: the system's shortcut bar (undo, redo, paste) sits above the
            // keyboard, and the emoji and clipboard keys are in the bottom row.
            let showGlobe: Bool
            if case .icon = globeKey { showGlobe = true } else { showGlobe = false }
            let rows: [KeyRow]
            switch layer {
            case .letters:
                rows = LargeLayouts.letters(language: language, variant: variant, screen: screen,
                                            spaceTitle: spaceTitle, field: field,
                                            returnKeyTitle: returnKeyTitle, returnKeyAccent: returnKeyAccent,
                                            multiLanguage: multiLanguage, showGlobe: showGlobe)
            case .symbols1, .symbols2:
                rows = LargeLayouts.symbolPage(page: layer == .symbols1 ? 0 : 1, screen: screen,
                                               spaceTitle: spaceTitle, returnKeyTitle: returnKeyTitle,
                                               returnKeyAccent: returnKeyAccent, showGlobe: showGlobe)
            }
            return KeyboardLayout(rows: rows, layer: layer)
        }
        let systemEnglish = LanguageCatalog.isSystemEnglish(language: language, variant: variant)
        let hasToolbar = LanguageCatalog.hasPhoneToolbar(language: language, variant: variant)
        var rows: [KeyRow] = hasToolbar ? [
            ToolbarBuilder.build(center: LanguageCatalog.toolbarKeys(language: language,
                                                                    variant: variant))
        ] : []
        if numberRow {
            rows.append(UzAlphabet.digitRow())
        }
        switch layer {
        case .letters:
            rows.append(contentsOf: LanguageCatalog.letterRows(language: language,
                                                               variant: variant,
                                                               showsHints: !numberRow))
        case .symbols1:
            rows.append(contentsOf: symbolRows(page: 0, numberRow: numberRow))
        case .symbols2:
            rows.append(contentsOf: symbolRows(page: 1, numberRow: numberRow))
        }
        if systemEnglish {
            rows.append(systemBottomRow(layer: layer,
                                        returnKeyTitle: returnKeyTitle,
                                        returnKeyAccent: returnKeyAccent,
                                        spaceTitle: spaceTitle,
                                        globeKey: globeKey))
            return KeyboardLayout(rows: rows, layer: layer)
        }
        rows.append(bottomRow(language: language,
                              layer: layer,
                              returnKeyTitle: returnKeyTitle,
                              returnKeyAccent: returnKeyAccent,
                              spaceTitle: spaceTitle,
                              globeKey: globeKey,
                              field: field,
                              showsEmoji: !hasToolbar))
        return KeyboardLayout(rows: rows, layer: layer)
    }

    // MARK: - Bottom row (LAYOUT_SPEC.md §2)

    /// `?123(1.25) globe(1) space(5) punctuation(1.25) return(1.5)`: ten units, the
    /// width of a 10-letter row. The one punctuation key is a comma (a period in
    /// URL and e-mail fields); clipboard and emoji live in the toolbar.
    ///
    /// Without a toolbar (`showsEmoji`): `?123(1.25) globe(1.25) emoji(1.25) space punctuation(1.25)
    /// return(1.25)`. The keys left of the space bar and the space bar itself are as wide as `qwerty_en`'s.
    private static func bottomRow(language: KeyboardLanguage,
                                  layer: LayerState,
                                  returnKeyTitle: String,
                                  returnKeyAccent: Bool,
                                  spaceTitle: String,
                                  globeKey: GlobeKey,
                                  field: FieldKind,
                                  showsEmoji: Bool) -> KeyRow {
        let layerKey: Key = layer.isSymbols
            ? Key.layerSwitch(label: "ABC", target: .letters, weight: 1.25)
            : Key.layerSwitch(label: "?123", target: .symbols1, weight: 1.25)
        var keys: [Key] = [layerKey]
        // Without a globe position the space bar takes its unit.
        let globeWeight: CGFloat = showsEmoji ? 1.25 : 1
        let returnWeight: CGFloat = showsEmoji ? 1.25 : 1.5
        // Ten units: the space bar takes what the other keys leave.
        var spaceWeight = 10 - 1.25 - 1.25 - returnWeight
        switch globeKey {
        case .icon:
            keys.append(Key(label: globeLabel, output: nil, weight: globeWeight, kind: .globe))
            spaceWeight -= globeWeight
        case .languageCode(let code):
            keys.append(Key(label: code, output: nil, weight: globeWeight, kind: .globe))
            spaceWeight -= globeWeight
        case .hidden:
            break
        }
        if showsEmoji {
            keys.append(Key(label: "emoji", output: nil, weight: 1.25, kind: .emojiPicker))
            spaceWeight -= 1.25
        }
        keys.append(Key(label: spaceTitle, output: " ", weight: spaceWeight, kind: .space))
        let punctuation = LanguagePunctuation.key(for: language.rawValue, field: field)
        keys.append(Key(label: punctuation.label,
                        output: punctuation.output,
                        weight: 1.25,
                        kind: .punctuation,
                        longPress: punctuation.variants,
                        longPressAnchor: punctuation.anchor,
                        longPressColumns: punctuation.columns,
                        longPressCellScale: punctuation.cellScale))
        keys.append(Key(label: returnKeyTitle, output: "\n", weight: returnWeight, kind: .enter,
                        accent: returnKeyAccent))
        return KeyRow(keys)
    }

    /// The iPhone's own bottom row, for `qwerty_en`: `123(1.25) [globe(1.25)] emoji(1.25) space return(2.5)`,
    /// ten units. No comma (it is on the 123 page, as on an iPhone); the emoji key takes the toolbar's
    /// place.
    private static func systemBottomRow(layer: LayerState,
                                        returnKeyTitle: String,
                                        returnKeyAccent: Bool,
                                        spaceTitle: String,
                                        globeKey: GlobeKey) -> KeyRow {
        let layerKey: Key = layer.isSymbols
            ? Key.layerSwitch(label: "ABC", target: .letters, weight: 1.25)
            : Key.layerSwitch(label: "123", target: .symbols1, weight: 1.25)
        var keys: [Key] = [layerKey]
        var spaceWeight: CGFloat = 5
        switch globeKey {
        case .icon:
            keys.append(Key(label: globeLabel, output: nil, weight: 1.25, kind: .globe))
            spaceWeight -= 1.25
        case .languageCode(let code):
            keys.append(Key(label: code, output: nil, weight: 1.25, kind: .globe))
            spaceWeight -= 1.25
        case .hidden:
            break
        }
        keys.append(Key(label: "emoji", output: nil, weight: 1.25, kind: .emojiPicker))
        keys.append(Key(label: spaceTitle, output: " ", weight: spaceWeight, kind: .space))
        keys.append(Key(label: returnKeyTitle, output: "\n", weight: 2.5, kind: .enter, accent: returnKeyAccent))
        return KeyRow(keys)
    }

    // MARK: - Symbol pages (spec §3.5 — two pages, shared by every language)

    /// The content rows of one symbol page, with the page-switch key and
    /// backspace wrapped around the last one.
    private static func symbolRows(page: Int, numberRow: Bool) -> [KeyRow] {
        let content = SymbolLayer.contentRows(page: page, numberRow: numberRow)
        guard !content.isEmpty else { return [] }
        let pageKey: Key = page == 0
            ? Key.layerSwitch(label: "#+=", target: .symbols2)
            : Key.layerSwitch(label: "123", target: .symbols1)
        var rows = content.map { items in
            KeyRow(items.map { Key.symbol($0, longPress: SymbolLayer.longPress(for: $0)) })
        }
        let marks = SymbolLayer.marks.map {
            Key.symbol($0, weight: SymbolLayer.markWeight, longPress: SymbolLayer.longPress(for: $0))
        }
        rows.append(KeyRow([pageKey] + marks
                           + [Key(label: "backspace", output: nil, weight: 1.5, kind: .backspace)]))
        return rows
    }
}
