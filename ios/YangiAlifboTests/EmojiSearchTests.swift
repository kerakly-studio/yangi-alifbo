import XCTest

/// The cases of Android's `EmojiSearchTest.kt`: both platforms must answer alike.
final class EmojiSearchTests: XCTestCase {

    private static func resource(_ name: String) -> String {
        // <repo>/ios/YangiAlifboTests/EmojiSearchTests.swift -> <repo>/emoji/<name>
        let url = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
            .appendingPathComponent("emoji/\(name)")
        return (try? String(contentsOf: url, encoding: .utf8)) ?? ""
    }

    private static let flat = EmojiData.parse(resource("emoji.txt")).flat
    private static let lines = resource("emoji_search.txt")
    private static let real = EmojiSearch.parse(lines, shown: flat)

    private func texts(_ query: String, _ preferred: String = "uz") -> [String] {
        Self.real.search(query, preferred: preferred).map(\.text)
    }

    private func emojis(_ names: [String]) -> [Emoji] {
        names.map { Emoji(text: $0, version: 1, skins: []) }
    }

    private lazy var small = EmojiSearch.parse("""
    # comment
    31|one;scat|bir|раз
    32|cat|ikki;katta|два
    33|category|uch|три
    34|two|o‘rdak;shokolad|ёлка
    garbage
    """, shown: emojis(["1", "2", "3", "4"]))

    private func found(_ query: String, _ preferred: String = "uz") -> [String] {
        small.search(query, preferred: preferred).map(\.text)
    }

    func testWholeWordThenPrefixThenInside() {
        XCTAssertEqual(found("cat"), ["2", "3", "1"])
    }

    func testShortQueriesMatchOnlyWordStarts() {
        XCTAssertEqual(found("ca"), ["2", "3"])
    }

    func testApostrophesAndNewLettersAreTheOldSpelling() {
        for query in ["o'rdak", "oʻrdak", "o’rdak", "o`rdak", "ördak", "ordak", "ORDAK"] {
            XCTAssertEqual(found(query), ["4"], query)
        }
        XCTAssertEqual(found("şokolad"), ["4"])
    }

    func testCyrillicSearchesRussianAsTypedAndUzbekTransliterated() {
        XCTAssertEqual(found("елка"), ["4"])
        XCTAssertEqual(found("ўрдак"), ["4"])
        XCTAssertEqual(found("шоколад"), ["4"])
        XCTAssertEqual(EmojiSearch.toLatin("ейиш"), "yeyish")
        XCTAssertEqual(EmojiSearch.toLatin("келажак"), "kelajak")
    }

    func testThePreferredLanguageComesFirst() {
        let search = EmojiSearch.parse("31|tom|x|я\n32|x|tom|я", shown: emojis(["1", "2"]))
        XCTAssertEqual(search.search("tom", preferred: "uz").map(\.text), ["2", "1"])
        XCTAssertEqual(search.search("tom", preferred: "en").map(\.text), ["1", "2"])
    }

    func testOnlyAnExactNameOutranksThePanelOrder() {
        let search = EmojiSearch.parse("31|face;smile|x|я\n32|cat smile|x|я\n33|smile|x|я",
                                       shown: emojis(["1", "2", "3"]))
        XCTAssertEqual(search.search("smile").map(\.text), ["3", "1", "2"])
    }

    func testEmptyAndUnknownQueriesFindNothing() {
        XCTAssertTrue(found("").isEmpty)
        XCTAssertTrue(found("  ' ").isEmpty)
        XCTAssertTrue(found("zzz").isEmpty)
    }

    func testOnlyShownEmojiAreFound() {
        let without = EmojiSearch.parse(Self.lines, shown: Self.flat.filter { $0.text != "😂" })
        XCTAssertTrue(texts("kulgi").contains("😂"))
        XCTAssertFalse(without.search("kulgi").map(\.text).contains("😂"))
    }

    func testRealWordsInEveryLanguage() {
        XCTAssertTrue(texts("kulgi").contains("😂"))
        XCTAssertTrue(texts("кулги").contains("😂"))
        XCTAssertTrue(texts("smile", "en").contains("🙂"))
        XCTAssertTrue(texts("улыбка", "ru").contains("🙂"))
        XCTAssertTrue(texts("yurak").contains("❤️"))
    }

    func testResultsAreLimitedAndNeverRepeat() {
        let result = texts("yuz")
        XCTAssertEqual(result.count, EmojiSearch.limit)
        XCTAssertEqual(Set(result).count, result.count)
    }

    func testQueryBuffer() {
        var query = EmojiQuery()
        query.backspace()
        query.type("a")
        query.type("😀")
        query.backspace()
        XCTAssertEqual(query.text, "a")
        for _ in 0..<100 { query.type("b") }
        XCTAssertEqual(query.text.count, 40)
        query.clear()
        XCTAssertEqual(query.text, "")
    }
}
