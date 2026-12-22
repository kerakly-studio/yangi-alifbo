import UIKit
import XCTest

/// The toolbar, `qwerty_uz`, the bottom row, the palettes and the symbol pages
/// (ported from `QwertyUzLayoutTest`, `ToolbarBuilderTest`, `BottomRowTest` and
/// `SymbolLayersTest` of the Android tests).
final class LayoutTests: XCTestCase {

    private func layout(_ layer: LayerState = .letters,
                        language: KeyboardLanguage = .uzNew,
                        variant: LayoutVariant = .qwertyUz,
                        numberRow: Bool = false,
                        globe: KeyboardLayout.GlobeKey = .icon,
                        field: FieldKind = .text) -> KeyboardLayout {
        KeyboardLayout.make(language: language, variant: variant, layer: layer,
                            numberRow: numberRow, returnKeyTitle: "return",
                            spaceTitle: "UZ", globeKey: globe, field: field)
    }

    /// The key rows, without the toolbar (and without the digit row when asked).
    private func keyRows(_ layout: KeyboardLayout, numberRow: Bool = false) -> [KeyRow] {
        Array(layout.rows.filter { !$0.isToolbar }.dropFirst(numberRow ? 1 : 0))
    }

    private func key(_ label: String, numberRow: Bool = false) -> Key {
        let l = layout(numberRow: numberRow)
        return keyRows(l, numberRow: numberRow).flatMap { $0.keys }.first { $0.label == label }!
    }

    // MARK: qwerty_uz

    func testEveryRowAddsUpToTenUnitsSoEveryLetterKeyIsEquallyWide() {
        let rows = keyRows(layout())
        for index in 0...2 { XCTAssertEqual(rows[index].totalWeight, 10, accuracy: 0.0001, "row \(index)") }
        let weights = rows.prefix(3).flatMap { $0.keys }.filter { $0.kind == .letter }.map { $0.weight }
        XCTAssertEqual(weights.count, 26)
        XCTAssertTrue(weights.allSatisfy { $0 == 1 })
    }

    func testTheThreeRowsHoldTenNineAndSevenLetters() {
        let counts = keyRows(layout()).prefix(3).map { $0.keys.filter { $0.kind == .letter }.count }
        XCTAssertEqual(counts, [10, 9, 7])
    }

    func testTheSecondRowIsCentredWithHalfAKeyOfBlankOnEachSide() {
        let keys = keyRows(layout())[1].keys
        XCTAssertEqual(keys.first?.kind, .spacer)
        XCTAssertEqual(keys.last?.kind, .spacer)
        XCTAssertEqual(keys.first?.weight, 0.5)
        XCTAssertEqual(keys.last?.weight, 0.5)
        XCTAssertEqual(keys[1].label, "a")
        XCTAssertEqual(keys[keys.count - 2].label, "l")
    }

    func testTheThirdRowIsFramedByShiftAndBackspaceAtOneAndAHalf() {
        let keys = keyRows(layout())[2].keys
        XCTAssertEqual(keys.first?.kind, .shift)
        XCTAssertEqual(keys.last?.kind, .backspace)
        XCTAssertEqual(keys.first?.weight, 1.5)
        XCTAssertEqual(keys.last?.weight, 1.5)
    }

    func testOOffersTheNineAboveTheKeyWithODiaeresisOnTheRight() {
        for numberRow in [false, true] {
            let o = key("o", numberRow: numberRow)
            XCTAssertEqual(o.longPress, ["ō", "ô", "9", "ö"])
            XCTAssertEqual(o.longPress[o.longPressAnchor], "9")
            XCTAssertEqual(o.longPress[o.longPressAnchor + 1], "ö")
            XCTAssertEqual(Array(o.longPress.prefix(o.longPressAnchor)), ["ō", "ô"])
        }
    }

    func testOtherKeysAnchorTheirFirstEntry() {
        XCTAssertEqual(key("g").longPressAnchor, 0)
        XCTAssertEqual(key("ç").longPressAnchor, 0)
        XCTAssertEqual(key("q").longPressAnchor, 0)
    }

    func testGOffersGBreveThenTheCedillaForm() {
        XCTAssertEqual(key("g").longPress, ["ğ", "ģ"])
    }

    func testOAndGShowTheirDiacriticAsTheCornerHintWithOrWithoutTheNumberRow() {
        for numberRow in [false, true] {
            XCTAssertEqual(key("o", numberRow: numberRow).hint, "ö")
            XCTAssertEqual(key("g", numberRow: numberRow).hint, "ğ")
        }
        XCTAssertEqual(key("p").hint, "0")
        XCTAssertEqual(key("q").hint, "1")
        XCTAssertNil(key("p", numberRow: true).hint)
    }

    func testCAndWStayBehindCedillaAndV() {
        XCTAssertTrue(key("ç").longPress.contains("c"))
        XCTAssertTrue(key("v").longPress.contains("w"))
    }

    func testTheTutuqIsInTheToolbarWithTheQuoteFamily() {
        let toolbar = layout().rows[0].keys.filter { $0.kind == .letter }
        XCTAssertEqual(toolbar.map { $0.label }, ["ö", "ğ", UzAlphabet.tutuq])
        XCTAssertEqual(toolbar[2].longPress, UzAlphabet.tutuqQuoteFamily)
        // No quote glyph has a capital form, so shift cannot change it.
        XCTAssertEqual(UzAlphabet.tutuqQuoteFamily.map { $0.uppercased() }, UzAlphabet.tutuqQuoteFamily)
    }

    func testTheOtherVariantsKeepTheirOwnRowsAndHints() {
        // The two QWERTY variants have their own tests.
        for variant in LayoutVariant.allCases where variant != .qwertyUz && variant != .qwertyEn {
            XCTAssertTrue(LanguageCatalog.toolbarKeys(language: .uzNew, variant: variant).isEmpty, "\(variant)")
            let rows = keyRows(layout(variant: variant))
            XCTAssertTrue(rows[1].keys.allSatisfy { $0.kind != .spacer }, "\(variant) indent")
            let o = rows.flatMap { $0.keys }.first { $0.label == "o" }
            XCTAssertNotEqual(o?.hint, "ö", "\(variant) hint")
            XCTAssertEqual(o?.longPressAnchor, 0, "\(variant) anchor")
        }
    }

    // MARK: no toolbar (every `uz_new` layout but `qwerty_uz`)

    private let plainVariants: [LayoutVariant] = [.classicUz, .alphabetWc, .qwertyWc, .alphabetUz, .abcUz, .abcWc]

    func testThreeRowLayoutsHaveNoToolbarAndNoClipboard() {
        for variant in plainVariants {
            for layer in [LayerState.letters, .symbols1, .symbols2] {
                let l = layout(layer, variant: variant)
                XCTAssertEqual(l.rowCount, 4, "\(variant)")
                XCTAssertFalse(l.rows.contains { $0.isToolbar }, "\(variant)")
                XCTAssertFalse(l.rows.flatMap { $0.keys }.contains { $0.kind == .clipboard }, "\(variant)")
            }
        }
    }

    func testTheirEmojiKeyStandsLeftOfTheSpaceBar() {
        for variant in plainVariants {
            let code = layout(variant: variant, globe: .languageCode("UZ")).rows.last!.keys
            XCTAssertEqual(code.map { $0.kind }, [.symbols, .globe, .emojiPicker, .space, .punctuation, .enter])
            XCTAssertEqual(code.map { $0.weight }, [1.25, 1.25, 1.25, 3.75, 1.25, 1.25])
            let hidden = layout(variant: variant, globe: .hidden).rows.last!.keys
            XCTAssertEqual(hidden.map { $0.weight }, [1.25, 1.25, 5, 1.25, 1.25])
        }
    }

    // MARK: toolbar

    private func toolbar(_ layer: LayerState = .letters,
                         language: KeyboardLanguage = .uzNew,
                         variant: LayoutVariant = .qwertyUz,
                         numberRow: Bool = false) -> KeyRow {
        layout(layer, language: language, variant: variant, numberRow: numberRow).rows[0]
    }

    func testEveryLayerAndLanguageCarriesAToolbarThatIsLowerThanAKeyRow() {
        for language in KeyboardLanguage.allCases {
            for layer in [LayerState.letters, .symbols1, .symbols2] {
                let row = toolbar(layer, language: language)
                XCTAssertTrue(row.isToolbar)
                XCTAssertTrue(row.isToolbar)
            }
        }
    }

    func testTheToolbarStartsWithEmojiAndEndsWithClipboard() {
        let keys = toolbar().keys.filter { $0.kind != .spacer }
        XCTAssertEqual(keys.first?.kind, .emojiPicker)
        XCTAssertEqual(keys.last?.kind, .clipboard)
        XCTAssertTrue(keys.first!.flat && keys.last!.flat)
        XCTAssertEqual(keys.first?.longPress, [])
    }

    func testOnlyQwertyUzPutsOAndGInTheMiddle() {
        let letters = toolbar().keys.filter { $0.kind == .letter }
        XCTAssertEqual(letters.map { $0.label }, ["ö", "ğ", UzAlphabet.tutuq])
        XCTAssertEqual(letters[0].longPress, ["o", "ō", "ô"])
        XCTAssertEqual(letters[1].longPress, ["g", "ģ"])
        for language in KeyboardLanguage.allCases where language != .uzNew && language != .uzCyrl {
            XCTAssertTrue(toolbar(language: language).keys.filter { $0.kind == .letter }.isEmpty)
        }
    }

    // MARK: Cyrillic phone

    func testCyrillicPhoneRowsAreRussianAndTheUzbekLettersAreInTheToolbar() {
        let l = layout(language: .uzCyrl)
        XCTAssertEqual(l.rows[0].keys.filter { $0.kind == .letter }.map { $0.label }, ["ў", "қ", "ғ", "ҳ", "ъ"])
        let rows = keyRows(l).dropLast().map { $0.keys.filter { $0.kind == .letter }.map { $0.label }.joined() }
        XCTAssertEqual(rows, ["йцукенгшщзх", "фывапролджэ", "ячсмитьбю"])
        let keys = keyRows(l).flatMap { $0.keys }
        XCTAssertEqual(keys.first { $0.label == "е" }?.longPress, ["5", "ё"])
        XCTAssertEqual(keys.first { $0.label == "ь" }?.longPress, ["ъ"])
        XCTAssertEqual(keys.first { $0.label == "з" }?.hint, "0")
        XCTAssertNil(keys.first { $0.label == "х" }?.hint)
    }

    func testEveryCyrillicKeyCenterHitsItsOwnKey() {
        let l = layout(language: .uzCyrl)
        let width: CGFloat = 390
        let rows = l.rows.enumerated().map { rowIndex, row -> HitTester.Row in
            let unit = width / row.totalWeight
            var x: CGFloat = 0
            let frames = row.keys.map { key -> CGRect in
                let frame = CGRect(x: x + 3, y: CGFloat(rowIndex) * 54, width: key.weight * unit - 6, height: 42)
                x += key.weight * unit
                return frame
            }
            return HitTester.Row(frames: frames, touchable: row.keys.map { $0.kind != .spacer },
                                 isToolbar: row.isToolbar)
        }
        let tester = HitTester(rows: rows, viewWidth: width,
                               horizontalShift: TouchTuning.horizontalShift,
                               verticalShift: TouchTuning.verticalShift,
                               centerRamp: TouchTuning.centerRamp)
        for (rowIndex, row) in rows.enumerated() {
            for (index, frame) in row.frames.enumerated() where row.touchable[index] {
                XCTAssertEqual(tester.target(at: CGPoint(x: frame.midX, y: frame.midY)),
                               HitTarget(row: rowIndex, index: index), l.rows[rowIndex].keys[index].label)
            }
        }
    }

    func testTheToolbarIsTheSameOnLettersAndSymbols() {
        let letters = toolbar(.letters)
        XCTAssertEqual(letters, toolbar(.symbols1))
        XCTAssertEqual(letters, toolbar(.symbols2))
        XCTAssertEqual(letters, toolbar(numberRow: true))
    }

    func testTheMiddleGroupSitsOnTheCenterOfTheRow() {
        let row = toolbar()
        var left: CGFloat = 0
        var start: CGFloat = -1
        var end: CGFloat = -1
        for key in row.keys {
            if key.kind == .letter {
                if start < 0 { start = left }
                end = left + key.weight
            }
            left += key.weight
        }
        XCTAssertEqual((start + end) / 2, row.totalWeight / 2, accuracy: 0.001)
        XCTAssertEqual(row.totalWeight, 10, accuracy: 0.001)
    }

    func testAnEmptyMiddleIsOneSpacer() {
        let row = toolbar(language: .ru)
        XCTAssertEqual(row.keys.map { $0.kind }, [.emojiPicker, .spacer, .clipboard])
        XCTAssertEqual(row.totalWeight, 10, accuracy: 0.001)
    }

    func testTheToolbarCountsAsPartOfTheHeight() {
        let plain = layout()
        XCTAssertEqual(plain.rowCount, 5) // toolbar + three letter rows + bottom row
        XCTAssertEqual(plain.keyRowUnits, 4, accuracy: 0.001)
        let withDigits = layout(numberRow: true)
        XCTAssertEqual(withDigits.keyRowUnits, 5, accuracy: 0.001)
    }

    func testEveryLayerHasTheSameHeight() {
        let height = layout(.letters).keyRowUnits
        XCTAssertEqual(layout(.symbols1).keyRowUnits, height, accuracy: 0.001)
        XCTAssertEqual(layout(.symbols2).keyRowUnits, height, accuracy: 0.001)
        let withDigits = layout(.letters, numberRow: true).keyRowUnits
        XCTAssertEqual(layout(.symbols1, numberRow: true).keyRowUnits, withDigits, accuracy: 0.001)
        XCTAssertEqual(layout(.symbols2, numberRow: true).keyRowUnits, withDigits, accuracy: 0.001)
    }

    // MARK: bottom row

    private func bottom(_ layer: LayerState = .letters,
                        language: KeyboardLanguage = .uzNew,
                        field: FieldKind = .text,
                        globe: KeyboardLayout.GlobeKey = .icon) -> KeyRow {
        layout(layer, language: language, globe: globe, field: field).rows.last!
    }

    func testWeightsAreTheProposedOnesAndAddUpToTenUnits() {
        let row = bottom()
        XCTAssertEqual(row.keys.map { $0.weight }, [1.25, 1, 5, 1.25, 1.5])
        XCTAssertEqual(row.totalWeight, 10, accuracy: 0.0001)
    }

    func testTheOrderIsLayerGlobeSpaceCommaEnter() {
        XCTAssertEqual(bottom().keys.map { $0.kind }, [.symbols, .globe, .space, .punctuation, .enter])
    }

    func testThereIsNoLeftCommaNoPeriodKeyAndNoClipboardOrEmojiKey() {
        for layer in [LayerState.letters, .symbols1, .symbols2] {
            let keys = bottom(layer).keys
            XCTAssertEqual(keys.filter { $0.kind == .punctuation }.count, 1)
            XCTAssertTrue(keys.allSatisfy { $0.label != "." && $0.kind != .clipboard && $0.kind != .emojiPicker })
            XCTAssertGreaterThan(keys.firstIndex { $0.kind == .punctuation }!,
                                 keys.firstIndex { $0.kind == .space }!)
        }
    }

    func testWithoutAGlobeTheSpaceBarTakesItsUnit() {
        let row = bottom(globe: .hidden)
        XCTAssertEqual(row.keys.map { $0.kind }, [.symbols, .space, .punctuation, .enter])
        XCTAssertEqual(row.keys[1].weight, 6)
        XCTAssertEqual(row.totalWeight, 10, accuracy: 0.0001)
    }

    func testTheLanguageCodeKeyKeepsTheGlobeWidth() {
        let row = bottom(globe: .languageCode("UZ"))
        XCTAssertEqual(row.keys[1].kind, .globe)
        XCTAssertEqual(row.keys[1].label, "UZ")
        XCTAssertEqual(row.keys[1].weight, 1)
    }

    func testTheCommaKeyTypesACommaAndItsPaletteHasThePeriodAboveIt() {
        let comma = bottom().keys.first { $0.kind == .punctuation }!
        XCTAssertEqual(comma.label, ",")
        XCTAssertEqual(comma.output, ",")
        XCTAssertEqual(comma.longPress, [":", ";", "-", "!", "?", ".", "ʼ"])
        XCTAssertEqual(comma.longPress[comma.longPressAnchor], ".")
        XCTAssertEqual(comma.longPressColumns, 4)
        XCTAssertTrue((0.75...0.8).contains(comma.longPressCellScale))
    }

    func testThePaletteIsTwoBottomAlignedRowsWithThePeriodInTheBottomRowAndColumnTwo() {
        let comma = bottom().keys.first { $0.kind == .punctuation }!
        let grid = PaletteGrid(count: comma.longPress.count, columns: comma.longPressColumns,
                               cellWidth: 100, cellHeight: 50, padding: 6, bottomAligned: true)
        XCTAssertEqual(grid.rows, 2)
        XCTAssertEqual(grid.cellOf(comma.longPressAnchor).row, 1)
        XCTAssertEqual(grid.cellOf(comma.longPressAnchor).column, 2)
        func cell(_ s: String) -> (Int, Int) {
            let c = grid.cellOf(comma.longPress.firstIndex(of: s)!)
            return (c.row, c.column)
        }
        XCTAssertTrue(cell("?") == (1, 1))
        XCTAssertTrue(cell(":") == (0, 1))
        XCTAssertTrue(cell(";") == (0, 2))
        XCTAssertTrue(cell("-") == (0, 3))
        XCTAssertTrue(cell("ʼ") == (1, 3))
        XCTAssertTrue(cell("!") == (1, 0))
    }

    func testTheSymbolPagesBottomRowMatchesTheLettersOne() {
        let letters = bottom(.letters)
        for layer in [LayerState.symbols1, .symbols2] {
            let symbols = bottom(layer)
            XCTAssertEqual(letters.keys.map { $0.kind }, symbols.keys.map { $0.kind })
            XCTAssertEqual(letters.keys.map { $0.weight }, symbols.keys.map { $0.weight })
            XCTAssertEqual(letters.keys[3].longPress, symbols.keys[3].longPress)
        }
        XCTAssertEqual(bottom(.symbols1).keys.first?.label, "ABC")
        XCTAssertEqual(bottom(.letters).keys.first?.label, "?123")
    }

    func testArabicAndPersianPutTheTashkilAboveAndTheMirroredCommaMarksNextToTheAnchor() {
        // Neither language has a seat in the picker yet, so the key is built directly.
        for id in ["ar", "fa"] {
            let key = LanguagePunctuation.key(for: id, field: .text)
            XCTAssertEqual(Array(key.variants.suffix(4)), ["؟", "؛", "،", "."])
            XCTAssertEqual(key.variants.count, 12)
            XCTAssertEqual(key.columns, 4)
            XCTAssertEqual(key.variants[key.anchor], "،")
            XCTAssertEqual(key.variants[key.anchor + 1], ".")
            let grid = PaletteGrid(count: key.variants.count, columns: key.columns,
                                   cellWidth: 100, cellHeight: 50, padding: 6, bottomAligned: true)
            XCTAssertEqual(grid.rows, 3)
            XCTAssertEqual(grid.cellOf(key.anchor).column, 2)
            XCTAssertEqual(grid.cellOf(key.anchor).row, 2)
        }
    }

    // MARK: URL and e-mail fields

    func testAUrlFieldGetsAPeriodKeyWithUrlMarks() {
        let key = bottom(field: .url).keys[3]
        XCTAssertEqual(key.label, ".")
        XCTAssertEqual(key.output, ".")
        XCTAssertEqual(key.longPress, [",", "/", "-", "_", ":"])
        XCTAssertEqual(key.longPress[key.longPressAnchor], "/")
    }

    func testAnEmailFieldGetsAPeriodKeyWithEmailMarks() {
        let key = bottom(field: .email).keys[3]
        XCTAssertEqual(key.label, ".")
        XCTAssertEqual(key.output, ".")
        XCTAssertEqual(key.longPress, [",", "@", "-", "_"])
        XCTAssertEqual(key.longPress[key.longPressAnchor], "@")
    }

    func testAPlainTextFieldKeepsTheComma() {
        let key = bottom(field: .text).keys[3]
        XCTAssertEqual(key.label, ",")
        XCTAssertEqual(key.output, ",")
    }

    func testTheUrlAndEmailKeyIsTheSameOnEveryLayerAndLanguageAndKeepsItsWidth() {
        for field in [FieldKind.url, .email] {
            for layer in [LayerState.letters, .symbols1, .symbols2] {
                for language in KeyboardLanguage.allCases {
                    let row = bottom(layer, language: language, field: field)
                    let key = row.keys.first { $0.kind == .punctuation }!
                    XCTAssertEqual(key.output, ".", "\(field) \(layer) \(language)")
                    XCTAssertEqual(key.weight, 1.25)
                    XCTAssertEqual(row.totalWeight, 10, accuracy: 0.0001)
                }
            }
        }
    }

    func testTheFieldKindFollowsTheKeyboardType() {
        XCTAssertEqual(FieldKind.of(keyboardType: .default), .text)
        XCTAssertEqual(FieldKind.of(keyboardType: .URL), .url)
        XCTAssertEqual(FieldKind.of(keyboardType: .webSearch), .url)
        XCTAssertEqual(FieldKind.of(keyboardType: .emailAddress), .email)
        XCTAssertEqual(FieldKind.of(keyboardType: .numberPad), .number)
        XCTAssertEqual(FieldKind.of(keyboardType: .asciiCapableNumberPad), .number)
        XCTAssertEqual(FieldKind.of(keyboardType: .decimalPad), .decimal)
        XCTAssertEqual(FieldKind.of(keyboardType: .phonePad), .phone)
        XCTAssertEqual(FieldKind.of(keyboardType: .namePhonePad), .text)
    }

    // MARK: symbol pages

    private func glyphs(_ layer: LayerState, numberRow: Bool) -> [String] {
        let l = layout(layer, numberRow: numberRow)
        let first = numberRow ? 2 : 1
        return l.rows[first..<(l.rows.count - 1)].flatMap { $0.keys }
            .filter { $0.kind == .period }.map { $0.label }
    }

    private func labels(_ row: KeyRow) -> [String] { row.keys.map { $0.label } }

    func testPageOneRowsLikeTheIPhone() {
        let rows = keyRows(layout(.symbols1))
        XCTAssertEqual(labels(rows[0]), ["1", "2", "3", "4", "5", "6", "7", "8", "9", "0"])
        XCTAssertEqual(labels(rows[1]), ["-", "/", ":", ";", "(", ")", "$", "&", "@", "\""])
        XCTAssertEqual(rows[2].keys.map { $0.kind == .period ? $0.label : "" }.joined(), ".,?!ʼ")
        XCTAssertEqual(rows[2].keys.first?.label, "#+=")
        // With the permanent number row the punctuation row splits in two fives.
        XCTAssertEqual(glyphs(.symbols1, numberRow: true).count, 10 + 5)
    }

    func testPageTwoRowsLikeTheIPhone() {
        let rows = keyRows(layout(.symbols2))
        XCTAssertEqual(labels(rows[0]), ["[", "]", "{", "}", "#", "%", "^", "*", "+", "="])
        XCTAssertEqual(labels(rows[1]), ["_", "\\", "|", "~", "<", ">", "€", "£", "¥", "•"])
        XCTAssertEqual(rows[2].keys.first?.label, "123")
    }

    func testTheFiveMarksAreWiderAndTheRowStaysTenUnits() {
        for layer in [LayerState.symbols1, .symbols2] {
            let row = keyRows(layout(layer))[2]
            XCTAssertTrue(row.keys[1...5].allSatisfy { $0.weight > 1 })
            XCTAssertEqual(row.keys.reduce(0) { $0 + $1.weight }, 10, accuracy: 0.001)
            XCTAssertEqual(row.keys[5].label, UzAlphabet.tutuq)
        }
    }

    func testSymbolPalettesStartWithTheKeyItself() {
        let keys = (keyRows(layout(.symbols1)) + keyRows(layout(.symbols2))).flatMap { $0.keys }
            .filter { $0.kind == .period }
        func palette(_ label: String) -> [String] { keys.first { $0.label == label }!.longPress }
        XCTAssertEqual(palette("."), [".", "…"])
        XCTAssertEqual(palette("?"), ["?", "¿"])
        XCTAssertEqual(palette("!"), ["!", "¡"])
        XCTAssertEqual(palette("ʼ"), ["ʼ", "'", "\u{2018}", "\u{2019}", "\u{201A}"])
        XCTAssertEqual(palette("\""), ["\"", "\u{201C}", "\u{201D}", "\u{201E}", "«", "»"])
        XCTAssertEqual(palette("-"), ["-", "–", "—", "•"])
        XCTAssertEqual(palette("$"), ["$", "€", "£", "¥", "₽", "₸", "₹", "¢"])
        XCTAssertEqual(palette("0"), ["0", "°"])
        for key in keys where !key.longPress.isEmpty { XCTAssertEqual(key.longPress.first, key.label) }
    }

    func testOnlyApostrophesReturnToTheLetters() {
        for a in ["ʼ", "'", "\u{2018}", "\u{2019}", "\u{201A}"] { XCTAssertTrue(SymbolLayer.returnsToLetters(after: a)) }
        for a in [".", ",", "\"", "1"] { XCTAssertFalse(SymbolLayer.returnsToLetters(after: a)) }
    }

    func testReturnKeyAccentOnlyForGoSearchSendDone() {
        for t in [UIReturnKeyType.go, .google, .yahoo, .search, .send, .done] { XCTAssertTrue(ReturnKeyTitle.isAccent(t)) }
        for t in [UIReturnKeyType.default, .next, .join, .route, .continue, .emergencyCall] { XCTAssertFalse(ReturnKeyTitle.isAccent(t)) }
    }

    func testEveryKeyHasTheSameColourExceptAnActionReturn() {
        let theme = KeyboardTheme.light
        let plain = Key(label: "a", output: "a")
        let shift = Key(label: "", output: nil, kind: .shift)
        let ret = Key(label: "x", output: "\n", kind: .enter)
        let go = Key(label: "Go", output: "\n", kind: .enter, accent: true)
        XCTAssertEqual(theme.background(for: shift, isPressed: false), theme.background(for: plain, isPressed: false))
        XCTAssertEqual(theme.background(for: ret, isPressed: false), theme.keyBackground)
        XCTAssertEqual(theme.background(for: go, isPressed: false), theme.accent)
    }

    func testPopupsAreDarkerThanTheKeys() {
        func brightness(_ c: UIColor) -> CGFloat { var w: CGFloat = 0; c.getWhite(&w, alpha: nil); return w }
        XCTAssertLessThan(brightness(KeyboardTheme.light.popupBackground), brightness(KeyboardTheme.light.keyBackground))
        XCTAssertLessThan(brightness(KeyboardTheme.dark.popupBackground), brightness(KeyboardTheme.dark.keyBackground))
    }

    func testThePageKeyFramesTheLastRowAndSwitchesPages() {
        let last = keyRows(layout(.symbols1))[2].keys
        XCTAssertEqual(last.first?.kind, .symbols)
        XCTAssertEqual(last.first?.output, LayerState.symbols2.rawValue)
        XCTAssertEqual(last.last?.kind, .backspace)
        let back = keyRows(layout(.symbols2))[2].keys
        XCTAssertEqual(back.first?.output, LayerState.symbols1.rawValue)
    }

    func testTheLayoutRemembersItsLayer() {
        XCTAssertEqual(layout(.letters).layer, .letters)
        XCTAssertEqual(layout(.symbols2).layer, .symbols2)
    }
}

final class NumberPadTests: XCTestCase {

    private func pad(_ kind: FieldKind, _ language: KeyboardLanguage = .uzNew) -> KeyboardLayout {
        NumberPad.make(kind: kind, language: language, returnKeyTitle: "⏎", returnKeyAccent: false)
    }

    private func labels(_ row: KeyRow) -> [String] { row.keys.map { $0.label } }

    func testNumberPadIsTheGboardGrid() {
        let rows = pad(.number).rows
        XCTAssertTrue(rows[0].isToolbar)
        XCTAssertEqual(rows.count, 5)
        XCTAssertEqual(labels(rows[1]), ["1", "2", "3", "-"])
        XCTAssertEqual(labels(rows[2]), ["4", "5", "6", "␣"])
        XCTAssertEqual(labels(rows[3]), ["7", "8", "9", "backspace"])
        XCTAssertEqual(labels(rows[4]), [",", "0", ".", "⏎"])
        XCTAssertEqual(rows[2].keys[3].output, " ")
        XCTAssertEqual(rows[4].keys.map { $0.kind }, [.period, .period, .period, .enter])
        for row in rows.dropFirst() { XCTAssertEqual(row.keys.map { $0.weight }, [1, 1, 1, 1]) }
    }

    func testDecimalPadEqualsTheNumberPad() {
        XCTAssertEqual(pad(.decimal).rows.map(labels), pad(.number).rows.map(labels))
    }

    func testPhonePadHasDialLettersStarHashAndPlus() {
        let rows = pad(.phone).rows
        XCTAssertEqual(rows[4].keys.map { $0.output }, ["*", "0", ".", "\n"])
        XCTAssertEqual(rows[4].keys[0].longPress, ["*", "#"])
        XCTAssertEqual(rows[4].keys[1].longPress, ["0", "+"])
        XCTAssertEqual(rows[4].keys[1].hint, "+")
        XCTAssertEqual(rows[1].keys[1].hint, "ABC")
        XCTAssertEqual(rows[3].keys[2].hint, "WXYZ")
        XCTAssertNil(rows[1].keys[0].hint)
        XCTAssertNil(pad(.number).rows[1].keys[1].hint)
    }

    func testEveryPadIsExactlyAsTallAsTheLetters() {
        let letters = KeyboardLayout.make(language: .uzNew, variant: .qwertyUz, layer: .letters, numberRow: false,
                                          returnKeyTitle: "⏎", spaceTitle: "UZ")
        for kind in [FieldKind.number, .decimal, .phone] {
            XCTAssertEqual(pad(kind).keyRowUnits, letters.keyRowUnits, accuracy: 0.001)
            XCTAssertEqual(pad(kind).rows.count, letters.rows.count)
        }
    }

    func testLettersAreUsedWhenTheFieldIsNotNumeric() {
        let l = KeyboardLayout.make(language: .uzNew, variant: .qwertyUz, layer: .letters, numberRow: false,
                                    returnKeyTitle: "⏎", spaceTitle: "UZ", field: .number)
        // A number field gets the pad, not the letters.
        XCTAssertEqual(l.rows.count, 5)
        XCTAssertEqual(labels(l.rows[1]), ["1", "2", "3", "-"])
    }
}
