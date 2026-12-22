import XCTest

final class LexiconTests: XCTestCase {

    private let words = ["Toşkent": 50, "tog": 70, "toğ": 90, "to": 10, "maʼno": 5, "u": 200]

    func testWordsAreFoundByTheirLowerCaseSpelling() {
        let lexicon = TestLexicon.of(words)
        XCTAssertEqual(lexicon.word(lexicon.find("toşkent")!), "Toşkent")
        XCTAssertTrue(lexicon.contains("maʼno"))
        XCTAssertNil(lexicon.find("tos"))
    }

    func testCompletionsAreTheMostFrequentFirst() {
        let lexicon = TestLexicon.of(words)
        XCTAssertEqual(lexicon.completions("to", limit: 3).map(lexicon.word), ["toğ", "tog", "Toşkent"])
        XCTAssertEqual(lexicon.completions("x", limit: 3), [])
    }

    func testADamagedFileIsRefused() {
        let data = TestLexicon.data(words)
        XCTAssertThrowsError(try Lexicon(data: data.prefix(data.count - 1)))
        XCTAssertThrowsError(try Lexicon(data: Data(count: 40)))
    }

    func testTheShippedFileIsWholeAndWithinItsBudget() {
        let lexicon = TestLexicon.shipped
        XCTAssertTrue((50_000...65_535).contains(lexicon.count))
        for word in ["va", "yaxşi", "özbek", "ğişt", "çoy", "maʼno", "Özbekiston"] {
            XCTAssertTrue(lexicon.contains(Lexicon.key(word)), word)
        }
    }
}
