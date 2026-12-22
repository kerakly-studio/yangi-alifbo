import XCTest

final class AbbreviationStoreTests: XCTestCase {

    private func makeStore() -> (AbbreviationStore, URL, URL) {
        let folder = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        let own = folder.appendingPathComponent("abbreviations.json")
        let system = folder.appendingPathComponent("system_shortcuts.json")
        return (AbbreviationStore(url: own, systemURL: system), own, system)
    }

    func testKeysIgnoreCaseAndTheKindOfApostrophe() {
        XCTAssertEqual(AbbreviationStore.key("O'Z"), AbbreviationStore.key("oʻz"))
        let (store, _, _) = makeStore()
        store.put(Abbreviation(shortcut: "Salam", phrase: "Assalomu alaykum"))
        XCTAssertNotNil(store.find("SALAM"))
        XCTAssertNil(store.find("salom"))
    }

    func testTheListSurvivesAReload() {
        let (store, own, system) = makeStore()
        store.put(Abbreviation(shortcut: "tel", phrase: "Mening raqamim \"1\"\n2"))
        let again = AbbreviationStore(url: own, systemURL: system)
        again.reloadIfChanged()
        XCTAssertEqual(again.find("tel")?.phrase, "Mening raqamim \"1\"\n2")
    }

    func testEditingMovesTheEntryToItsNewKey() {
        let (store, _, _) = makeStore()
        store.put(Abbreviation(shortcut: "a1", phrase: "x"))
        store.put(Abbreviation(shortcut: "b1", phrase: "y"), replacing: "a1")
        XCTAssertNil(store.find("a1"))
        XCTAssertEqual(store.find("b1")?.phrase, "y")
        XCTAssertEqual(store.count, 1)
    }

    func testTheOwnEntryWinsOverTheSystemOne() {
        let (store, _, _) = makeStore()
        store.setSystem([Abbreviation(shortcut: "omw", phrase: "On my way!"),
                         Abbreviation(shortcut: "salam", phrase: "from the iPhone")], persist: true)
        store.put(Abbreviation(shortcut: "salam", phrase: "Assalomu alaykum"))
        XCTAssertEqual(store.find("salam")?.phrase, "Assalomu alaykum")
        XCTAssertEqual(store.find("omw")?.phrase, "On my way!")
        XCTAssertEqual(store.count, 1)
    }

    func testWithoutPersistingTheSystemEntriesStayInMemoryOnly() {
        let (store, own, system) = makeStore()
        store.setSystem([Abbreviation(shortcut: "omw", phrase: "On my way!")], persist: false)
        let again = AbbreviationStore(url: own, systemURL: system)
        again.reloadIfChanged()
        XCTAssertNil(again.find("omw"))
        XCTAssertNotNil(store.find("omw"))
    }

    func testABrokenFileIsAnEmptyList() {
        let (_, own, system) = makeStore()
        try? Data("{oops".utf8).write(to: own)
        let store = AbbreviationStore(url: own, systemURL: system)
        store.reloadIfChanged()
        XCTAssertTrue(store.isEmpty)
    }

    func testWithoutAnAppGroupTheListIsEmptyAndNothingBreaks() {
        let store = AbbreviationStore(url: nil, systemURL: nil)
        store.put(Abbreviation(shortcut: "a", phrase: "b"))
        store.reloadIfChanged()
        XCTAssertNil(store.find("zzz"))
    }

    func testTheRulesForAShortcutAndItsText() {
        XCTAssertEqual(AbbreviationStore.shortcutProblem(""), .length)
        XCTAssertEqual(AbbreviationStore.shortcutProblem(String(repeating: "a", count: 31)), .length)
        XCTAssertEqual(AbbreviationStore.shortcutProblem("a b"), .characters)
        XCTAssertNil(AbbreviationStore.shortcutProblem(String(repeating: "a", count: 30)))
        XCTAssertNil(AbbreviationStore.shortcutProblem("o'z"))
        XCTAssertEqual(AbbreviationStore.phraseProblem("  "), .phrase)
        XCTAssertEqual(AbbreviationStore.phraseProblem(String(repeating: "a", count: 501)), .phrase)
        XCTAssertNil(AbbreviationStore.phraseProblem(String(repeating: "a", count: 500)))
    }
}
