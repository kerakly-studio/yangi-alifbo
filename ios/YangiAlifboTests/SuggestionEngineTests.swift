import XCTest

final class SuggestionEngineTests: XCTestCase {

    private let lexicon = TestLexicon.of(
        ["bu": 9000, "bugun": 5000, "bugungi": 3000, "bugunga": 1000, "yaxşi": 4000,
         "yaxşilik": 500, "men": 8000, "ham": 7000, "uçun": 9500, "Toşkent": 6000, "şahar": 2000],
        following: ["men": ["ham", "uçun", "bugun", "bu"], "yaxşi": ["bu"]])

    private final class User: UserWords {
        var words: [String: Double] = [:]
        var pairs: [String: [(String, Double)]] = [:]
        func count(_ word: String) -> Double { words[word] ?? 0 }
        func completions(_ prefix: String, limit: Int) -> [(String, Double)] {
            words.filter { $0.key.hasPrefix(prefix) }.sorted { $0.value > $1.value }.prefix(limit).map { ($0.key, $0.value) }
        }
        func following(_ previous: String) -> [(String, Double)] { pairs[previous] ?? [] }
        func isKept(_ spelling: String) -> Bool { false }
    }

    private func engine(_ user: UserWords? = nil) -> SuggestionEngine {
        let lexicon = self.lexicon
        return SuggestionEngine(lexicon: { lexicon }, user: user)
    }

    private func texts(_ bar: SuggestionBar) -> [String?] { bar.slots.map { $0?.text } }

    func testTheMostFrequentCompletionSitsInTheMiddle() {
        XCTAssertEqual(texts(engine().forTyped("bug", autoCorrect: true)), ["bugungi", "bugun", "bugunga"])
    }

    func testAWholeWordStaysInTheMiddle() {
        XCTAssertEqual(texts(engine().forTyped("bu", autoCorrect: true)), ["bugun", "bu", "bugungi"])
    }

    func testNothingKnownMeansNoBar() {
        XCTAssertTrue(engine().forTyped("qzx", autoCorrect: true).isEmpty)
        XCTAssertTrue(engine().forTyped("", autoCorrect: true).isEmpty)
    }

    /// The bar while an old spelling is typed: as typed, the new form (what a separator puts in, bold), the best
    /// completion.
    func testTheOldSpellingIsRewrittenInTheMiddleAndCompletedOnTheRight() {
        let bar = engine().forTyped("yaxsh", autoCorrect: true)
        XCTAssertEqual(bar.left, Suggestion("yaxsh", .typed))
        XCTAssertEqual(bar.middle, Suggestion("yaxş", .correction))
        XCTAssertEqual(bar.right?.text, "yaxşi")
        XCTAssertTrue(bar.emphasised)
    }

    func testACorrectionIsBoldOnlyWhenASeparatorWouldApplyIt() {
        let on = engine().forTyped("yaxshi", autoCorrect: true)
        XCTAssertEqual(on.middle, Suggestion("yaxşi", .correction))
        XCTAssertTrue(on.emphasised)
        let off = engine().forTyped("yaxshi", autoCorrect: false)
        XCTAssertEqual(off.middle?.text, "yaxşi")
        XCTAssertFalse(off.emphasised)
    }

    func testAnUnknownNewSpellingIsConvertedToo() {
        let bar = engine().forTyped("shqz", autoCorrect: true)
        XCTAssertEqual(texts(bar), ["shqz", "şqz", nil])
        XCTAssertEqual(bar.middle?.kind, .correction)
        XCTAssertTrue(bar.emphasised)
    }

    func testTheCaseTypedIsKept() {
        XCTAssertEqual(engine().forTyped("Bug", autoCorrect: true).middle?.text, "Bugun")
        XCTAssertEqual(engine().forTyped("BUG", autoCorrect: true).middle?.text, "BUGUN")
        let tosh = engine().forTyped("tosh", autoCorrect: true)
        XCTAssertEqual(texts(tosh), ["tosh", "toş", "Toşkent"])
    }

    func testTheUsersOwnWordsComeFirst() {
        let user = User()
        user.words = ["bugunga": 200, "bugdoyzor": 3000, "bugxato": 1]
        let bar = engine(user).forTyped("bug", autoCorrect: true)
        XCTAssertEqual(bar.middle?.text, "bugdoyzor")
        XCTAssertFalse(texts(bar).contains("bugxato"), "a word typed once is not offered")
    }

    func testAnOldSpellingTheUserTypedIsOfferedInTheNew() {
        let user = User()
        user.words = ["yaxshi": 50]
        XCTAssertFalse(texts(engine(user).forTyped("yaxs", autoCorrect: true)).contains("yaxshi"))
    }

    func testNextWordsComeBestFirst() {
        XCTAssertEqual(engine().nextWords("men"), ["ham", "uçun", "bugun"])
        XCTAssertEqual(engine().nextWords("qzx"), [])
    }

    func testNextWordsAreFoundBehindTheOldSpellingToo() {
        XCTAssertEqual(engine().nextWords("yaxshi"), ["bu"])
    }

    func testTheUsersOwnNextWordsComeFirstOnceRepeated() {
        let user = User()
        user.pairs = ["men": [("keldim", 3), ("ketdim", 1)]]
        XCTAssertEqual(engine(user).nextWords("men"), ["keldim", "ham", "uçun"])
    }

    func testTheShippedLexiconCompletesAndPredicts() {
        let engine = SuggestionEngine(lexicon: { TestLexicon.shipped })
        XCTAssertEqual(engine.forTyped("yaxsh", autoCorrect: true).right?.text, "yaxşi")
        XCTAssertEqual(engine.nextWords("assalomu").first, "alaykum")
        XCTAssertEqual(engine.nextWords("men").count, 3)
        XCTAssertTrue(engine.forTyped("bug", autoCorrect: true).slots.contains { $0?.text == "bugun" })
    }
    // MARK: - Words the lexicon does not have

    func testEveryOldSpellingIsConvertedAndTheLexiconOnlyGivesTheCapital() {
        let engine = SuggestionEngine(lexicon: { TestLexicon.shipped })
        for (typed, expected) in [("ishlayapmanmi", "işlayapmanmi"), ("o'qiyotganlarning", "öqiyotganlarning"),
                                  ("chiqqanimizdan", "çiqqanimizdan"), ("testlashni", "testlaşni"),
                                  ("o'zbekiston", "Özbekiston"), ("shop", "şop")] {
            XCTAssertEqual(engine.correction(typed), expected, typed)
        }
        let bar = engine.forTyped("ishlayapmanmi", autoCorrect: true)
        XCTAssertEqual(bar.middle, Suggestion("işlayapmanmi", .correction))
        XCTAssertTrue(bar.emphasised)
    }
}
