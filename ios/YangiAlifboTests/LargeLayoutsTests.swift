import XCTest

/// The iPad layouts, ported case by case from `LargeLayoutsTest.kt` (IPAD_PLAN.md, I3).
final class LargeLayoutsTests: XCTestCase {

    private func make(_ layer: LayerState = .letters,
                      screen: ScreenClass,
                      language: KeyboardLanguage = .uzNew,
                      multi: Bool = true,
                      globe: KeyboardLayout.GlobeKey = .icon,
                      field: FieldKind = .text) -> KeyboardLayout {
        KeyboardLayout.make(language: language, variant: .qwertyUz, layer: layer, numberRow: false,
                            returnKeyTitle: "return", spaceTitle: language.code, globeKey: globe, field: field,
                            screen: screen, multiLanguage: multi)
    }

    private func large(_ layer: LayerState = .letters, multi: Bool = true, language: KeyboardLanguage = .uzNew) -> KeyboardLayout {
        make(layer, screen: .large, language: language, multi: multi)
    }

    private func medium(_ layer: LayerState = .letters, multi: Bool = true, language: KeyboardLanguage = .uzNew) -> KeyboardLayout {
        make(layer, screen: .medium, language: language, multi: multi)
    }

    private func labels(_ row: KeyRow) -> [String] { row.keys.map { $0.label } }

    // MARK: LARGE

    func testLargeHasFiveRowsAndNoToolbar() {
        let layout = large()
        XCTAssertEqual(layout.rowCount, 5)
        XCTAssertFalse(layout.rows.contains { $0.isToolbar })
    }

    func testLargeNumberRowHasTwoSymbolKeysAndABackspace() {
        let row = large().rows[0]
        XCTAssertEqual(labels(row), ["`", "1", "2", "3", "4", "5", "6", "7", "8", "9", "0", "-", "=", "backspace"])
        XCTAssertEqual(row.keys.map { $0.top }, ["~", "!", "@", "#", "$", "%", "^", "&", "*", "(", ")", "_", "+", nil])
        XCTAssertEqual(row.keys.last?.kind, .backspace)
    }

    func testLargeFirstRowHasTabTheLettersAndTheExtraLettersWhereTheBracketsAre() {
        let row = large().rows[1]
        XCTAssertEqual(row.keys.first?.kind, .tab)
        XCTAssertEqual(Array(labels(row).dropFirst()), ["q", "ş", "e", "r", "t", "y", "u", "i", "o", "p", "ö", "ğ", "\\"])
        XCTAssertEqual(row.keys.last?.top, "|")
    }

    func testLargeSecondRowHasTheLanguageKeyThenLettersThenSemicolonTutuqAndEnter() {
        let row = large().rows[2]
        XCTAssertEqual(row.keys.first?.kind, .language)
        XCTAssertEqual(row.keys.first?.label, "UZ")
        XCTAssertEqual(Array(labels(row).dropFirst().dropLast()),
                       ["a", "s", "d", "f", "g", "h", "j", "k", "l", ";", UzAlphabet.tutuq])
        XCTAssertEqual(row.keys[10].top, ":")
        XCTAssertEqual(row.keys[11].top, "\"") // the tutuq key keeps the double quote on top
        XCTAssertEqual(row.keys[11].longPress, UzAlphabet.tutuqQuoteFamily)
        XCTAssertEqual(row.keys.last?.kind, .enter)
    }

    func testASingleLanguageGetsCapsLockInPlaceOfTheLanguageKey() {
        XCTAssertEqual(large(multi: false).rows[2].keys.first?.kind, .capsLock)
        XCTAssertEqual(medium(multi: false).rows[1].keys.first?.kind, .capsLock)
        XCTAssertEqual(medium(multi: true).rows[1].keys.first?.kind, .language)
    }

    func testTheSymbolsTheExtraLettersPushOutGoToThePaletteOfTheBackslashKey() {
        XCTAssertEqual(large().rows[1].keys.last?.longPress, ["\\", "|", "[", "]", "{", "}"])
    }

    func testTheSpaceKeyCarriesTheLanguageCodeAsACornerHintOnEveryIPadPage() {
        for multi in [true, false] {
            for layer in [LayerState.letters, .symbols1, .symbols2] {
                for layout in [large(layer, multi: multi), medium(layer, multi: multi)] {
                    let space = layout.rows.last!.keys.first { $0.kind == .space }!
                    XCTAssertEqual(space.label, "")
                    XCTAssertEqual(space.hint, "UZ")
                }
            }
        }
    }

    func testLargeThirdRowHasTheCommaPeriodAndSlashOnTwoSymbolKeys() {
        let row = large().rows[3]
        XCTAssertEqual(row.keys.first?.kind, .shift)
        XCTAssertEqual(row.keys.last?.kind, .shift)
        let punctuation = Array(row.keys.suffix(4).dropLast())
        XCTAssertEqual(punctuation.map { $0.label }, [",", ".", "/"])
        XCTAssertEqual(punctuation.map { $0.top }, ["<", ">", "?"])
    }

    func testTheBottomRowHasTheGlobeEmojiClipboardAndHideKeyAndNoEnter() {
        let start: [Key.Kind] = [.globe, .symbols, .emojiPicker, .clipboard, .space]
        XCTAssertEqual(large().rows.last!.keys.map { $0.kind }, start + [.symbols, .hideKeyboard])
        XCTAssertEqual(medium().rows.last!.keys.map { $0.kind }, start + [.punctuation, .punctuation, .hideKeyboard])
    }

    func testEveryRowOfALetterPageEndsAtTheSameEdge() {
        // Every row is stretched to the full width; the totals differ a little because the system keyboard's wide keys do.
        let expected: [CGFloat] = [14.6, 14.6, LargeLayouts.unitsLargeCapsRow, LargeLayouts.unitsLargeShiftRow, LargeLayouts.unitsLargeBottom]
        XCTAssertEqual(large().rows.map { $0.totalWeight }.count, expected.count)
        for (w, e) in zip(large().rows.map({ $0.totalWeight }), expected) { XCTAssertEqual(w, e, accuracy: 0.01) }
        // The default layout's home row holds twelve letters, so it is the one wider row.
        let mediumWidths = medium().rows.map { $0.totalWeight }
        XCTAssertEqual(mediumWidths.count, 4)
        for (w, e) in zip(mediumWidths, [13.6, 14.9, 13.6, 13.6] as [CGFloat]) { XCTAssertEqual(w, e, accuracy: 0.01) }
    }

    func testALanguageWithoutExtraLettersKeepsTheSystemKeyboardsBracketKeys() {
        let russian = large(language: .ru)
        let first = russian.rows[1]
        XCTAssertEqual(Array(labels(first).suffix(3)), ["[", "]", "\\"])
        XCTAssertEqual(Array(first.keys.map { $0.top }.suffix(3)), ["{", "}", "|"])
        XCTAssertEqual(Array(labels(russian.rows[2]).suffix(3).dropLast()), [";", "'"])
    }

    // MARK: MEDIUM

    func testMediumHasFourRowsAndNoToolbarAndNoNumberRow() {
        let layout = medium()
        XCTAssertEqual(layout.rowCount, 4)
        XCTAssertFalse(layout.rows.contains { $0.isToolbar })
        XCTAssertEqual(layout.rows[0].keys[1].label, "q") // after Tab
    }

    func testMediumFollowsTheElevenInchSystemRows() {
        let layout = medium()
        let first = layout.rows[0]
        XCTAssertEqual(first.keys.first?.kind, .tab)
        XCTAssertEqual(first.keys.first!.weight, 1.295, accuracy: 0.001)
        XCTAssertEqual(Array(labels(first).dropFirst().dropLast()), ["q", "ş", "e", "r", "t", "y", "u", "i", "o", "p"])
        XCTAssertEqual(first.keys.last?.kind, .backspace)

        // A narrow language key, the home letters with Ğ Ö ʼ, then Enter.
        let second = layout.rows[1]
        XCTAssertEqual(second.keys.first?.kind, .language)
        XCTAssertEqual(second.keys.first!.weight, 1.2, accuracy: 0.001)
        XCTAssertEqual(Array(labels(second).dropFirst().dropLast()),
                       ["a", "s", "d", "f", "g", "h", "j", "k", "l", "ğ", "ö", UzAlphabet.tutuq])
        XCTAssertEqual(second.keys.last?.kind, .enter)
        XCTAssertEqual(second.keys.last!.weight, 1.7, accuracy: 0.001)

        // Two equal Shifts around the letters, nothing else.
        let third = layout.rows[2]
        XCTAssertEqual(Array(labels(third).dropFirst().dropLast()), ["z", "x", "ç", "v", "b", "n", "m"])
        XCTAssertEqual(third.keys.first?.kind, .shift)
        XCTAssertEqual(third.keys.first, third.keys.last)
    }

    func testMediumUzbekLayoutsShareTheRowsAroundTheirOwnLetters() {
        for variant in [LayoutVariant.qwertyWc, .qwertyEn] {
            let rows = KeyboardLayout.make(language: .uzNew, variant: variant, layer: .letters, numberRow: false,
                                           returnKeyTitle: "return", spaceTitle: "UZ", globeKey: .icon, field: .text,
                                           screen: .medium, multiLanguage: true).rows
            XCTAssertEqual(Array(labels(rows[1]).dropFirst().dropLast()), UzAlphabet.rows(for: variant)[1])
            XCTAssertEqual(rows[1].keys.last?.kind, .enter)
            XCTAssertGreaterThanOrEqual(rows[1].keys.last!.weight, 1.699)
            XCTAssertEqual(Array(labels(rows[2]).dropFirst().dropLast()), UzAlphabet.rows(for: variant)[2])
            XCTAssertEqual(rows[2].keys.filter { $0.kind == .shift }.count, 2)
            XCTAssertEqual(rows[2].totalWeight, 13.6, accuracy: 0.01)
            for (old, new) in [("s", "ş"), ("c", "ç")] {
                let key = rows.flatMap { $0.keys }.first { $0.label == old }!
                XCTAssertEqual(key.longPress[key.longPressAnchor], new, "\(variant) \(old)")
            }
        }
    }

    func testMediumCommaAndPeriodTypeTheirTopSymbolOnFlickAndLongPress() {
        let keys = medium().rows.last!.keys
        for (label, top) in [(",", "!"), (".", "?")] {
            let key = keys.first { $0.label == label }!
            XCTAssertEqual(key.flickSymbol(tablet: true, upperSymbols: false), top)
            XCTAssertEqual(key.longPress[key.longPressAnchor], top)
        }
    }

    func testMediumOtherLanguagesKeepTheSystemKeyboardsRows() {
        let rows = medium(language: .ru).rows
        XCTAssertFalse(rows[1].keys.contains { $0.kind == .enter })
        XCTAssertEqual(rows[2].keys.last?.kind, .enter)
        XCTAssertEqual(rows.last!.keys.filter { $0.kind == .symbols }.count, 2)
    }

    /// The Cyrillic tablet has a layout of its own, the same on both classes.
    func testMediumCyrillicHasItsOwnRows() {
        let rows = medium(language: .uzCyrl).rows
        XCTAssertEqual(rows.count, 5)
        XCTAssertEqual(rows[0].keys.last?.kind, .backspace)
        XCTAssertEqual(rows[1].keys.last?.kind, .enter)
        XCTAssertEqual(rows[2].keys.first?.kind, .language)
        XCTAssertEqual(rows[2].keys.last?.kind, .enter)
        XCTAssertEqual(rows[3].keys.filter { $0.kind == .shift }.count, 2)
    }

    func testMediumSymbolPagesAreUnchanged() {
        for layer in [LayerState.symbols1, .symbols2] {
            let rows = medium(layer).rows
            XCTAssertEqual(rows[0].keys.last?.kind, .backspace)
            XCTAssertEqual(rows[1].keys.last?.kind, .enter)
        }
    }

    func testMediumLettersShowTheCornerSymbolsOfTheElevenInchSystemKeyboard() {
        let rows = medium().rows
        XCTAssertEqual(rows[0].keys.dropFirst().prefix(10).map { $0.hint }, ["1", "2", "3", "4", "5", "6", "7", "8", "9", "0"])
        XCTAssertEqual(rows[1].keys.dropFirst().prefix(9).map { $0.hint }, ["@", "#", "$", "&", "*", "(", ")", "'", "\""])
        XCTAssertEqual(rows[2].keys.dropFirst().prefix(7).map { $0.hint }, ["%", "-", "+", "=", "/", ";", ":"])
    }

    func testTheCornerSymbolIsReachableByLongPress() {
        let rows = medium().rows
        let g = rows[1].keys.first { $0.label == "g" }!
        XCTAssertEqual(g.hint, "*")
        XCTAssertTrue(g.longPress.contains("*"))
        XCTAssertTrue(g.longPress.contains("ğ")) // the pinned palette keeps what it had
        let o = rows[0].keys.first { $0.label == "o" }!
        XCTAssertEqual(o.hint, "9")
        XCTAssertTrue(o.longPress.contains("ö"))
        XCTAssertEqual(rows[1].keys.first { $0.label == "a" }!.longPress.first, "@")
    }

    func testTheCommaAndPeriodOfMediumAreOnTwoSymbolKeysWithTheSamePalette() {
        let row = medium().rows[3]
        let marks = Array(row.keys.suffix(3).dropLast())
        XCTAssertEqual(marks.map { $0.label }, [",", "."])
        XCTAssertEqual(marks.map { $0.top }, ["!", "?"])
        XCTAssertEqual(marks[0].longPress, marks[1].longPress)
    }

    func testAUrlFieldPutsASlashOnTheCommaKeyAndAnEmailAnAt() {
        XCTAssertEqual(make(screen: .medium, field: .url).rows[3].keys.first { $0.top == "!" }?.label, "/")
        XCTAssertEqual(make(screen: .large, field: .email).rows[3].keys.first { $0.top == "<" }?.label, "@")
    }

    // MARK: Symbol pages

    func testSymbolPagesHaveTheLetterPagesStructure() {
        for screen in [ScreenClass.medium, .large] {
            let letters = make(.letters, screen: screen)
            for layer in [LayerState.symbols1, .symbols2] {
                let page = make(layer, screen: screen)
                XCTAssertEqual(page.rowCount, letters.rowCount, "\(screen) \(layer)")
                let allowed = [LargeLayouts.units(for: screen), LargeLayouts.unitsLargeCapsRow, LargeLayouts.unitsLargeBottom]
                for row in page.rows {
                    XCTAssertTrue(allowed.contains { abs(row.totalWeight - $0) < 0.05 }, "\(screen) \(layer) \(row.totalWeight)")
                }
                // One backspace on the page, never one in the bottom row as well.
                XCTAssertEqual(page.rows.flatMap { $0.keys }.filter { $0.kind == .backspace }.count, 1)
                XCTAssertTrue(page.rows.last!.keys.allSatisfy { $0.kind != .backspace })
            }
        }
    }

    func testLargeSymbolPagesHoldThirteenAndElevenSymbolsAndKeepTheNumberRow() {
        for layer in [LayerState.symbols1, .symbols2] {
            let page = make(layer, screen: .large)
            XCTAssertEqual(page.rows[1].keys.filter { $0.kind == .period }.count, 13)
            XCTAssertEqual(page.rows[2].keys.filter { $0.kind == .period }.count, 11)
            XCTAssertGreaterThanOrEqual(page.rows[0].keys.filter { $0.top != nil }.count, 12)
        }
    }

    func testThePhoneTenSymbolRowIsOnPageOneOfTheLargeLayout() {
        let labelsOfRow = labels(make(.symbols1, screen: .large).rows[1])
        for symbol in ["-", "/", ":", ";", "(", ")", "$", "&", "@", "\""] {
            XCTAssertTrue(labelsOfRow.contains(symbol), symbol)
        }
    }

    func testALargeSymbolPageRepeatsNoSymbolOfItsOwnRows() {
        for layer in [LayerState.symbols1, .symbols2] {
            let page = make(layer, screen: .large)
            let own = page.rows.dropFirst().dropLast().flatMap { $0.keys }.filter { $0.kind == .period }.map { $0.label }
            XCTAssertEqual(own.count, Set(own).count, "repeated on \(layer)")
            let all = page.rows.dropLast().flatMap { $0.keys }.flatMap { [$0.label, $0.top].compactMap { $0 } }
            for glyph in ["~", "/"] { XCTAssertLessThanOrEqual(all.filter { $0 == glyph }.count, 1, glyph) }
        }
    }

    // MARK: Globe

    func testWithoutAGlobeKeyTheSpaceBarTakesItsWidth() {
        for screen in [ScreenClass.medium, .large] {
            for layer in [LayerState.letters, .symbols1, .symbols2] {
                let with = make(layer, screen: screen, globe: .icon).rows.last!
                let without = make(layer, screen: screen, globe: .hidden).rows.last!
                XCTAssertEqual(with.keys.filter { $0.kind == .globe }.count, 1)
                XCTAssertEqual(without.keys.filter { $0.kind == .globe }.count, 0)
                XCTAssertEqual(without.keys.filter { $0.kind == .spacer }.count, 0)
                XCTAssertEqual(with.totalWeight, without.totalWeight, accuracy: 0.001)
                let globe = with.keys.first { $0.kind == .globe }!
                let spaceWith = with.keys.first { $0.kind == .space }!
                let spaceWithout = without.keys.first { $0.kind == .space }!
                XCTAssertEqual(spaceWith.weight + globe.weight, spaceWithout.weight, accuracy: 0.001)
            }
        }
    }

    func testThePhoneLayoutIsUntouched() {
        let phone = make(screen: .phone)
        XCTAssertTrue(phone.rows.first!.isToolbar)
        XCTAssertEqual(phone.rows.last!.keys.first?.label, "?123")
    }

    func testTheNumberKeysOfAnIPadFieldStayThePhonePad() {
        let pad = make(screen: .large, field: .number)
        XCTAssertTrue(pad.rows.first!.isToolbar)
    }

    // MARK: Two-symbol keys and shift

    func testTwoSymbolKeysTypeTheirUpperSymbolOnlyWhileAManualShiftWaits() {
        let one = large().rows[0].keys[1]
        XCTAssertEqual(one.resolvedOutput(upperSymbols: false), "1")
        XCTAssertEqual(one.resolvedOutput(upperSymbols: true), "!")
        let letter = large().rows[1].keys[1]
        XCTAssertEqual(letter.resolvedOutput(upperSymbols: true), "q")
    }

    func testShiftPressedByHandMakesTheNextKeyAnUpperSymbolAndThenEnds() {
        let logic = InputLogic()
        logic.handleShiftTap()
        XCTAssertEqual(logic.shift, .shifted)
        XCTAssertTrue(logic.upperSymbols)
        logic.consumeShiftAfterInsert()
        XCTAssertEqual(logic.shift, .off)
        XCTAssertFalse(logic.upperSymbols)
    }

    func testTheAutomaticCapitalAtTheStartOfASentenceDoesNotMakeSymbols() {
        let logic = InputLogic()
        logic.applyAutoCapitalize(true)
        XCTAssertEqual(logic.shift, .shifted)
        XCTAssertFalse(logic.upperSymbols) // typing "1" at the start of a sentence gives "1", not "!"
    }

    func testPressingShiftOnTheAutomaticCapitalSwitchesItOff() {
        let logic = InputLogic()
        logic.applyAutoCapitalize(true)
        logic.handleShiftTap()
        XCTAssertEqual(logic.shift, .off)
        XCTAssertFalse(logic.upperSymbols)
    }

    func testCapsLockNeverMakesSymbols() {
        let logic = InputLogic()
        logic.handleCapsLockTap()
        XCTAssertEqual(logic.shift, .capsLocked)
        XCTAssertFalse(logic.upperSymbols)
        logic.consumeShiftAfterInsert()
        XCTAssertEqual(logic.shift, .capsLocked)
        logic.handleCapsLockTap()
        XCTAssertEqual(logic.shift, .off)
    }

    func testTheBacktickIsNotDrawnAsAMark() {
        // The one apostrophe-like glyph of the number row is a tall glyph: it keeps the normal size.
        XCTAssertTrue(GlyphKinds.isMark("\u{02BC}"))
        XCTAssertFalse(GlyphKinds.isMark("`"))
        XCTAssertFalse(GlyphKinds.isMark("~"))
    }
}

/// The pressed letter is in the palette, above the finger and selected (the cases of `LongPressPaletteTest.kt`).
final class LongPressPaletteTests: XCTestCase {

    func testALettersOwnLetterLeadsItsPaletteAndSitsAboveTheKey() {
        let e = Key.letter("e", longPress: ["é", "è", "ê"])
        XCTAssertEqual(LongPressPalette.of(e), .init(entries: ["e", "é", "è", "ê"], anchor: 0))
    }

    func testAPinnedPaletteKeepsItsOrderAndTheLetterTakesTheAnchoredPlace() {
        let o = Key.letter("o", longPress: ["ō", "ô", "9", "ö"], longPressAnchor: 2)
        let r = LongPressPalette.of(o)
        XCTAssertEqual(r.entries, ["ō", "ô", "o", "9", "ö"])
        XCTAssertEqual(r.entries[r.anchor], "o")
    }

    func testALetterAlreadyInItsListIsNotRepeated() {
        let tutuq = Key.letter("ʼ", longPress: ["ʼ", "'", "\u{2018}"])
        XCTAssertEqual(LongPressPalette.of(tutuq).entries, ["ʼ", "'", "\u{2018}"])
    }

    func testAnythingButALetterKeepsItsListAndAnchor() {
        let comma = Key(label: ",", output: ",", kind: .punctuation, longPress: [":", ";", "-", "."], longPressAnchor: 3)
        XCTAssertEqual(LongPressPalette.of(comma), .init(entries: [":", ";", "-", "."], anchor: 3))
        let one = Key(label: "1", output: "1", kind: .letter, longPress: ["¹"], top: "!")
        XCTAssertEqual(LongPressPalette.of(one).entries, ["¹"])
    }

    func testTheDefaultLayoutsOPaletteHasTheLetterAboveTheFinger() {
        let layout = KeyboardLayout.make(language: .uzNew, variant: .qwertyUz, layer: .letters, numberRow: false,
                                         returnKeyTitle: "return", spaceTitle: "UZ", screen: .large, multiLanguage: true)
        let o = layout.rows[1].keys.first { $0.label == "o" }!
        let r = LongPressPalette.of(o)
        XCTAssertEqual(r.entries[r.anchor], "o")
        XCTAssertEqual(r.entries, ["ō", "ô", "o", "9", "ö"])
    }
}
