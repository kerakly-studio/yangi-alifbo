import XCTest

/// `qwerty_en`: the system's English keyboard, the new letters behind their old ones
/// (`QwertyEnLayoutTest.kt`).
final class QwertyEnLayoutTests: XCTestCase {

    private let newLetters = [("s", "ş"), ("c", "ç"), ("g", "ğ"), ("o", "ö")]

    private func make(_ screen: ScreenClass) -> KeyboardLayout {
        KeyboardLayout.make(language: .uzNew, variant: .qwertyEn, layer: .letters, numberRow: false,
                            returnKeyTitle: "return", spaceTitle: "UZ", globeKey: .icon, field: .text,
                            screen: screen, multiLanguage: true)
    }

    private func key(_ label: String, in layout: KeyboardLayout, file: StaticString = #filePath, line: UInt = #line) -> Key? {
        let found = layout.rows.filter { !$0.isToolbar }.flatMap { $0.keys }.first { $0.label == label }
        XCTAssertNotNil(found, label, file: file, line: line)
        return found
    }

    func testTheRowsArePlainQwerty() {
        XCTAssertEqual(UzAlphabet.rows(for: .qwertyEn), [
            ["q", "w", "e", "r", "t", "y", "u", "i", "o", "p"],
            ["a", "s", "d", "f", "g", "h", "j", "k", "l"],
            ["z", "x", "c", "v", "b", "n", "m"]
        ])
    }

    func testTheNewLettersHideBehindTheirOldOnes() {
        let layout = make(.phone)
        for (base, new) in newLetters {
            XCTAssertEqual(key(base, in: layout)?.hint, new, base)
            XCTAssertEqual(key(base, in: layout)?.longPress.contains(new), true, base)
        }
        XCTAssertEqual(key("o", in: layout)?.longPress, ["ō", "ô", "9", "ö"])
    }

    func testThereIsNoApostropheKeyAndTheSymbolPageOneGoesBackToTheLetters() {
        let layout = make(.phone)
        XCTAssertFalse(layout.rows.flatMap { $0.keys }.contains { $0.label == "'" || $0.label == UzAlphabet.tutuq })
        XCTAssertTrue(SymbolLayer.returnsToLetters(after: "'"))
    }

    func testThePhoneLooksLikeTheIphoneEnglishKeyboard() {
        for layer in [LayerState.letters, .symbols1] {
            let layout = KeyboardLayout.make(language: .uzNew, variant: .qwertyEn, layer: layer, numberRow: false,
                                             returnKeyTitle: "return", spaceTitle: "UZ", globeKey: .hidden,
                                             field: .text, screen: .phone)
            XCTAssertFalse(layout.rows.contains { $0.isToolbar }, "\(layer)")
            let bottom = layout.rows.last!
            XCTAssertEqual(bottom.keys.map { $0.kind }, [.symbols, .emojiPicker, .space, .enter], "\(layer)")
            XCTAssertEqual(bottom.totalWeight, 10, accuracy: 0.001)
        }
        // The nine-letter row is centred like the system one.
        let middle = make(.phone).rows[1]
        XCTAssertEqual(middle.keys.first?.kind, .spacer)
        XCTAssertEqual(middle.keys.last?.kind, .spacer)
        XCTAssertEqual(make(.phone).rows.last!.keys.map { $0.kind }, [.symbols, .globe, .emojiPicker, .space, .enter])
        XCTAssertEqual(LanguageCatalog.previewRows(for: .uzNew, variant: .qwertyEn).first,
                       ["q", "w", "e", "r", "t", "y", "u", "i", "o", "p"])
    }

    func testTheTabletPagesKeepTheNewLettersOnLongPress() {
        for screen in [ScreenClass.medium, ScreenClass.large] {
            let layout = make(screen)
            for (base, new) in newLetters {
                XCTAssertEqual(key(base, in: layout)?.longPress.contains(new), true, "\(screen) \(base)")
            }
            XCTAssertFalse(layout.rows.flatMap { $0.keys }.contains { $0.label == "ğ" }, "\(screen)")
            XCTAssertTrue(layout.rows.flatMap { $0.keys }.allSatisfy { $0.weight > 0 })
        }
    }
}
