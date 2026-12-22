import XCTest

final class WordTrackerTests: XCTestCase, WordTrackerListener {

    private var words: [String] = []
    private var undone: [String] = []
    private var pairs: [String] = []
    private var now: TimeInterval = 1000
    private var tracker: WordTracker!

    override func setUp() {
        words = []
        undone = []
        pairs = []
        tracker = WordTracker(listener: self, clock: { [unowned self] in self.now })
        tracker.resync(before: "", after: "")
    }

    override func tearDown() { tracker = nil }

    func onWord(_ word: String) { words.append(word) }
    func onWordUndone(_ word: String) { undone.append(word) }
    func onPair(_ previous: String, _ word: String) { pairs.append("\(previous) \(word)") }

    private func type(_ text: String) {
        for c in text { if c == " " { tracker.onSpace() } else { tracker.onText(String(c)) } }
    }

    func testAWordIsReportedWhenASpaceCloses() {
        type("yaxshi")
        XCTAssertEqual(tracker.prefix, "yaxshi")
        XCTAssertEqual(words, [])
        tracker.onSpace()
        XCTAssertEqual(words, ["yaxshi"])
        XCTAssertEqual(tracker.prefix, "")
    }

    func testCapitalsAreLowered() {
        type("Özbek ")
        type("ŞİR")
        tracker.onSeparator()
        XCTAssertEqual(words.first, "özbek")
        XCTAssertEqual(words.count, 2)
    }

    func testApostropheFamilyBecomesTutuqAndTrailingOnesAreDropped() {
        type("a'lo sanʻat ma’no salom' ")
        XCTAssertEqual(words, ["aʼlo", "sanʼat", "maʼno", "salom"])
    }

    func testPunctuationHyphenAndEmojiEndWords() {
        type("salom,ona-bola😀kitob!")
        XCTAssertEqual(words, ["salom", "ona", "bola", "kitob"])
    }

    func testADigitInsideAWordKeepsItOut() {
        type("ab1")
        XCTAssertNil(tracker.prefix)
        type("cd ")
        XCTAssertEqual(words, [])
        type("salom ")
        XCTAssertEqual(words, ["salom"])
    }

    func testBackspaceOverTheSpaceReopensTheWord() {
        type("salom ")
        tracker.onBackspace()
        XCTAssertEqual(tracker.prefix, "salom")
        type("lar ")
        XCTAssertEqual(words, ["salom", "salomlar"])
        XCTAssertEqual(undone, ["salom"])
    }

    func testAReopenedWordTypedAgainUnchangedIsNotCountedTwice() {
        type("salom ")
        tracker.onBackspace()
        tracker.onSpace()
        XCTAssertEqual(words, ["salom"])
        XCTAssertEqual(undone, [])
    }

    func testDeletingTheWholeWordSoonAfterTakesItBack() {
        type("salom ")
        for _ in 0..<6 { tracker.onBackspace() }
        XCTAssertEqual(undone, ["salom"])
        XCTAssertEqual(tracker.prefix, "")
    }

    func testTheSpaceBackspaceWindowExpires() {
        type("salom ")
        now += WordTracker.undoWindow + 0.001
        tracker.onBackspace()
        XCTAssertNil(tracker.prefix)
        type("abc ")
        XCTAssertEqual(words, ["salom"])
        XCTAssertEqual(undone, [])
    }

    func testDeleteWordSoonAfterTakesTheWordBack() {
        type("salom ")
        tracker.onDeleteWord()
        XCTAssertEqual(undone, ["salom"])
        type("dunyo ")
        XCTAssertEqual(words, ["salom", "dunyo"])
    }

    func testResyncGivesAPrefixButNeverLearnsThatWord() {
        tracker.resync(before: "Men yax", after: "")
        XCTAssertEqual(tracker.prefix, "yax")
        type("shi ")
        XCTAssertEqual(words, [])
        type("kitob ")
        XCTAssertEqual(words, ["kitob"])
    }

    func testResyncInsideAWordOrAfterDigitsIsUnknown() {
        tracker.resync(before: "yax", after: "shi")
        XCTAssertNil(tracker.prefix)
        tracker.resync(before: "abc123", after: "")
        XCTAssertNil(tracker.prefix)
        tracker.resync(before: "a", after: "'b")
        XCTAssertNil(tracker.prefix)
    }

    func testResyncKeepsAnApostropheBetweenLetters() {
        tracker.resync(before: "ma'", after: "")
        XCTAssertEqual(tracker.prefix, "maʼ")
        tracker.resync(before: "ma'n", after: "")
        XCTAssertEqual(tracker.prefix, "maʼn")
    }

    func testWhenDisabledNothingIsTrackedOrLearned() {
        type("men ")
        tracker.isEnabled = false
        XCTAssertNil(tracker.typed)
        XCTAssertNil(tracker.previous)
        type("salom ")
        XCTAssertEqual(words, ["men"])
        tracker.isEnabled = true
        XCTAssertNil(tracker.prefix)
    }

    func testOtherScriptsShortAndMashedWordsAreSkipped() {
        type("салом مرحبا a kkkk \(String(repeating: "ab", count: 13)) ")
        XCTAssertEqual(words, [])
    }

    func testAVeryLongRunLosesTheState() {
        type(String(repeating: "a", count: 40))
        XCTAssertNil(tracker.prefix)
        tracker.onSpace()
        XCTAssertEqual(words, [])
    }

    func testTheSameWordIsCountedAtMostFiveTimesAMinute() {
        for _ in 0..<8 { type("salom ") }
        XCTAssertEqual(words.count, 5)
        now += 61
        type("salom ")
        XCTAssertEqual(words.count, 6)
    }

    // MARK: - What the suggestions read (`TypedWordTest.kt`)

    func testTheSpellingKeepsCaseAndApostrophes() {
        type("O'zbek")
        XCTAssertEqual(tracker.typed, "O'zbek")
        XCTAssertEqual(tracker.prefix, "oʼzbek")
        XCTAssertTrue(tracker.typedFromStart)
        tracker.onBackspace()
        XCTAssertEqual(tracker.typed, "O'zbe")
    }

    func testTheWordBeforeStaysOnlyAcrossSpaces() {
        type("men ")
        XCTAssertEqual(tracker.previous, "men")
        type(" ")
        XCTAssertEqual(tracker.previous, "men")
        type("ham, ")
        XCTAssertNil(tracker.previous)
        type("bor")
        tracker.onSeparator()
        XCTAssertNil(tracker.previous)
    }

    func testNeighbouringWordsAreAPair() {
        type("men ham bor. sen ")
        XCTAssertEqual(pairs, ["men ham", "ham bor"])
    }

    func testTheCaretBehindSpacesFindsTheWordBefore() {
        tracker.resync(before: "salom men ", after: "")
        XCTAssertEqual(tracker.previous, "men")
        XCTAssertEqual(tracker.typed, "")
        tracker.resync(before: "men Sa", after: "")
        XCTAssertEqual(tracker.previous, "men")
        XCTAssertEqual(tracker.typed, "Sa")
        XCTAssertFalse(tracker.typedFromStart)
        tracker.resync(before: "salom. ", after: "")
        XCTAssertNil(tracker.previous)
    }

    func testTakingAReplacementBackForgetsItAndReopensTheWord() {
        type("men shahar")
        tracker.replace("şahar")
        tracker.onSpace()
        tracker.revert("shahar")
        XCTAssertEqual(undone, ["şahar"])
        XCTAssertEqual(tracker.typed, "shahar")
        XCTAssertEqual(tracker.previous, "men")
        tracker.onSpace()
        XCTAssertEqual(words, ["men", "şahar", "shahar"])
    }

    func testDeletingBackOverTheSpaceBringsTheContextBack() {
        type("men ham ")
        tracker.onBackspace()
        XCTAssertEqual(tracker.typed, "ham")
        XCTAssertEqual(tracker.previous, "men")
    }
}
