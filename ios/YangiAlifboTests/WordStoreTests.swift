import XCTest

/// The learned words and pairs and their files (`WordStoreTest.kt`, `WordModelTest.kt`,
/// `WordRulesTest.kt`, `UserBigramsTest.kt`).
final class WordStoreTests: XCTestCase {

    private var folder: URL!
    private var day = 20_000

    override func setUp() {
        folder = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        day = 20_000
    }

    override func tearDown() {
        WordStore.queue.sync {}
        try? FileManager.default.removeItem(at: folder)
    }

    private func store(saveEvery: Int = 50, writer: @escaping (URL, String) -> Void = WordStore.write) -> WordStore {
        WordStore(folder: folder, today: { [unowned self] in self.day }, saveEvery: saveEvery, writer: writer)
    }

    private func file(_ name: String) -> Bool {
        FileManager.default.fileExists(atPath: folder.appendingPathComponent(name).path)
    }

    func testWordsAndPairsSurviveASaveAndAClearForgetsThem() {
        let first = store()
        first.load()
        first.onWord("ham")
        first.onPair("men", "ham")
        first.onWord("bor")
        first.onPair("men", "bor")
        first.onWordUndone("bor")
        // Taken back twice: kept for good.
        first.keep("shahar", remember: true)
        first.keep("shahar", remember: true)
        first.keep("choy", remember: false)
        first.save()
        XCTAssertTrue(first.isKept("choy"))

        let second = store()
        second.load()
        XCTAssertEqual(second.following("men").map { $0.0 }, ["ham"])
        XCTAssertEqual(second.count("ham"), 1, accuracy: 0.001)
        XCTAssertTrue(second.isKept("shahar"))
        XCTAssertFalse(second.isKept("choy"), "kept only for the session")
        second.clear()
        XCTAssertFalse(file(WordStore.wordsFile))
        XCTAssertFalse(file(WordStore.pairsFile))
        XCTAssertEqual(second.wordCount, 0)
    }

    func testWordsBeforeTheLoadFinishesAreIgnored() {
        let s = store()
        XCTAssertFalse(s.isReady)
        s.onWord("salom")
        s.load()
        XCTAssertTrue(s.isReady)
        XCTAssertEqual(s.wordCount, 0)
    }

    func testSavesAfterEveryNChangesAndOnSave() {
        var writes: [(String, String)] = []
        let s = store(saveEvery: 3) { writes.append(($0.lastPathComponent, $1)) }
        s.load()
        s.onWord("salom")
        s.onWord("dunyo")
        XCTAssertEqual(writes.count, 0)
        s.onWord("kitob")
        XCTAssertEqual(writes.count, 2)
        s.save()
        XCTAssertEqual(writes.count, 2)
        s.onWordUndone("kitob")
        s.save()
        let words = writes.last { $0.0 == WordStore.wordsFile }!.1
        XCTAssertTrue(words.hasPrefix("#v1\n"))
        XCTAssertFalse(words.contains("kitob"))
    }

    func testBadLinesAreIgnored() {
        var model = UserWordModel()
        model.load("#v2\nsalom\t3.0\t100\n", today: 100)
        XCTAssertEqual(model.size, 0)
        model.load("#v1\nsalom\t3.0\t100\nbroken\nab1\t2.0\t100\nx\tNaN\t100\ndunyo\tabc\t1\nkitob\t2.5\tx\nok\t1\t100\nSalom\t1\t5\n\n", today: 100)
        XCTAssertEqual(model.entries.keys.sorted(), ["ok", "salom"])
    }

    func testCountsFadeWithAHalfLifeOf60Days() {
        let s = store()
        s.load()
        for _ in 0..<8 { s.onWord("salom") }
        s.save()
        day += 60
        let later = store()
        later.load()
        XCTAssertEqual(later.count("salom"), 4, accuracy: 0.001)
    }

    func testTheLeastUsedWordsAreEvictedAboveCapacity() {
        var model = UserWordModel(capacity: 100)
        for _ in 0..<10 { model.add("saqlanadi", today: 0) }
        let letters = Array("abcdefghijklmnopqrstuvwxyz")
        for i in 0..<130 { model.add("so\(letters[i / 26])\(letters[i % 26])", today: 0) }
        XCTAssertLessThanOrEqual(model.size, 110)
        XCTAssertNotNil(model.entries["saqlanadi"])
    }

    func testWhatMayBeStored() {
        for word in ["yaxshi", "bilan", "uçun", "yöq", "aʼlo", "sanʼat", "ōz", "aaa", "ng", "baaab"] {
            XCTAssertTrue(WordRules.isStorable(word), word)
        }
        for word in ["a", "", String(repeating: "ab", count: 12) + "c", "ab1", "салом", "مرحبا", "Yaxshi", "ab-cd",
                     "ab cd", "ab.", "ʼlo", "salomʼ", "aʼʼlo", "aaaa", "baaaab"] {
            XCTAssertFalse(WordRules.isStorable(word), word)
        }
    }

    func testFollowersAreMostUsedFirstAndRubbishIsSkipped() {
        var bigrams = UserBigrams()
        bigrams.add("men", "ham", today: 10)
        bigrams.add("men", "bor", today: 10)
        bigrams.add("men", "bor", today: 10)
        XCTAssertEqual(bigrams.following("men", today: 10).map { $0.0 }, ["bor", "ham"])
        bigrams.load("#v1\nb\tmen\t12\t3\t1\nb\tx\ny\nk\ta\tb\nb\tmen\tham\t2.0\t1\n", today: 1)
        XCTAssertEqual(bigrams.following("men", today: 1).map { $0.0 }, ["ham"])
        bigrams.load("#v9\nb\tmen\tham\t2.0\t1\n", today: 1)
        XCTAssertEqual(bigrams.size, 0)
    }

    func testThePairListStaysBounded() {
        var bigrams = UserBigrams(capacity: 10)
        let letters = Array("abcdefghijklmnopqrstuvwxyz")
        for i in 0..<100 { bigrams.add("men", "so\(letters[i % 26])\(letters[i / 26])", today: 1) }
        XCTAssertLessThanOrEqual(bigrams.size, 11)
    }

    func testOneRefusalLastsOnlyUntilTheKeyboardGoesTwoLastForGood() {
        var bigrams = UserBigrams()
        bigrams.keep("yaxshi", remember: true)
        XCTAssertTrue(bigrams.isKept("yaxshi"))
        bigrams.endSession()
        XCTAssertFalse(bigrams.isKept("yaxshi"), "once may be a slip")
        bigrams.keep("yaxshi", remember: true)
        bigrams.endSession()
        XCTAssertTrue(bigrams.isKept("yaxshi"), "twice is meant")
        XCTAssertTrue(bigrams.serialize().contains("k\tyaxshi"))
    }
}
