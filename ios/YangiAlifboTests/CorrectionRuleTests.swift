import XCTest

/// When a spelling may be replaced without asking: against the lexicon the app ships.
final class CorrectionRuleTests: XCTestCase {

    private final class Kept: UserWords {
        func count(_ word: String) -> Double { 0 }
        func completions(_ prefix: String, limit: Int) -> [(String, Double)] { [] }
        func following(_ previous: String) -> [(String, Double)] { [] }
        func isKept(_ spelling: String) -> Bool { spelling == "shahar" }
    }

    private let engine = SuggestionEngine(lexicon: { TestLexicon.shipped })

    private func check(_ typed: String, _ expected: String?, line: UInt = #line) {
        XCTAssertEqual(engine.correction(typed), expected, typed, line: line)
    }

    func testAKnownWordInTheOldSpellingIsReplaced() {
        check("yaxshimisiz", "yaxşimisiz")
        check("yaxshi", "yaxşi")
        check("choy", "çoy")
        check("o'zbek", "özbek")
        check("O'zbekiston", "Özbekiston")
        check("g'isht", "ğişt")
        check("ma'no", "maʼno")
        check("Shahar", "Şahar")
        check("SHAHAR", "ŞAHAR")
    }

    func testAProperNounTypedSmallGetsTheLexiconsCapital() {
        check("o'zbekiston", "Özbekiston")
    }

    /// The rule of 2026-12-12: every old spelling is converted, known word or not, English or not.
    func testEveryOldSpellingIsConvertedWhateverTheLexiconSays() {
        check("shqzxv", "şqzxv")
        check("o'qqzzv", "öqqzzv")
        check("shop", "şop")
        check("testlashni", "testlaşni")
        check("cash", "caş")
    }

    func testAWordWithNothingToConvertIsLeftAlone() {
        for word in ["WhatsApp", "the", "salom", "kerak"] {
            check(word, nil)
        }
    }

    func testAClosingQuoteIsNotPartOfTheWord() {
        check("shahar'", nil)
    }

    func testASpellingTakenBackBeforeIsConvertedAllTheSame() {
        let kept = Kept()
        let engine = SuggestionEngine(lexicon: { TestLexicon.shipped }, user: kept)
        XCTAssertEqual(engine.correction("shahar"), "şahar")
        XCTAssertEqual(engine.correction("Shahar"), "Şahar")
    }

    func testBeforeTheLexiconIsReadTheWordIsStillConvertedButThereIsNoBar() {
        let engine = SuggestionEngine(lexicon: { nil })
        XCTAssertEqual(engine.correction("choy"), "çoy")
        XCTAssertEqual(engine.forTyped("choy", autoCorrect: true), .empty)
        XCTAssertEqual(engine.nextWords("men"), [])
    }
}
