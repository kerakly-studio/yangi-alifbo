import XCTest

/// Replacement, taking it back and picking a suggestion, played through a `TypingSession` against a fake
/// editor (the cases of `SuggestionControllerTest.kt`).
final class SuggestionControllerTests: XCTestCase {

    private static let lexicon = TestLexicon.of(
        ["yaxşimisiz": 4000, "yaxşi": 5000, "men": 8000, "ham": 7000, "uçun": 9000,
         "bugun": 3000, "özbek": 6000, "özi": 2000, "maʼno": 800, "choy": 10, "çoy": 900, "cash": 500, "sözlaşuv": 700],
        following: ["men": ["uçun", "ham"], "yaxşimisiz": ["men"]])

    /// A keyboard in front of an editor that is a plain string, wired as the view controller wires it.
    private final class Keyboard: SuggestionEditor {
        var text = ""
        var after = ""
        var selected = false
        var documentID: UUID? = UUID()
        /// Every edit of the text, as the proxy would get it: `+x` inserted, `-` one backspace.
        var edits: [String] = []
        private var now: TimeInterval = 1000
        private var doubleSpace = DoubleSpacePeriod.Tracker()
        let folder = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        private(set) var store: WordStore!
        private(set) var session: TypingSession!

        init(autoCorrect: Bool = true, panel: Bool = true, shortcuts: [Abbreviation] = []) {
            store = WordStore(folder: folder, today: { 100 }, writer: { _, _ in })
            store.load()
            session = TypingSession(editor: self, store: store, lexicon: { SuggestionControllerTests.lexicon },
                                    clock: { [unowned self] in self.now },
                                    abbreviations: { typed in
                                        shortcuts.first { AbbreviationStore.key($0.shortcut) == AbbreviationStore.key(typed) }
                                    })
            session.configure(.init(panel: panel, autoCorrect: autoCorrect, replacer: true))
        }

        var textBeforeCaret: String { text }
        var textAfterCaret: String { after }
        var hasSelection: Bool { selected }
        func insert(_ added: String) {
            text += added
            edits.append("+" + added)
        }
        func deleteBackward() {
            if !text.isEmpty { text.removeLast() }
            edits.append("-")
        }

        func type(_ keys: String) {
            for c in keys {
                if c == " " {
                    space()
                } else {
                    session.type(String(c)) {
                        insert(String(c))
                        doubleSpace.reset()
                        now += 1
                    }
                }
            }
        }

        /// `quickly` follows the space before it closely enough to make a period.
        func space(quickly: Bool = false) {
            if quickly { now -= 0.9 }
            session.space {
                let period = doubleSpace.onSpace(at: now, contextBefore: text, enabled: true)
                if period {
                    deleteBackward()
                    insert(". ")
                } else {
                    insert(" ")
                }
                return period
            }
            now += quickly ? 1 : 0.1
        }

        func backspace(times: Int = 1) {
            for _ in 0..<times { session.backspace { deleteBackward() } }
        }

        /// The text changes without a key of ours: another field, a tap elsewhere, the app.
        func editorHolds(_ content: String) {
            text = content
            session.textReplacedElsewhere()
        }

        var bar: SuggestionBar { session.controller.bar }
        var slots: [String?] { bar.slots.map { $0?.text } }
        func count(_ word: String) -> Double { store.count(word) }
    }

    // MARK: - Calculator

    func testAnEqualsSignAfterACalculationOffersTheLineAndTheResult() {
        let k = Keyboard()
        k.type("54-34")
        XCTAssertNotEqual(k.bar.middle?.kind, .calculator)
        k.type("=")
        XCTAssertEqual(k.bar.left, Suggestion("54-34=", .source))
        XCTAssertEqual(k.bar.middle, Suggestion("54-34=20", .calculator))
        XCTAssertEqual(k.bar.right, Suggestion("20", .calculator))
        XCTAssertTrue(k.bar.emphasised)
        XCTAssertEqual(k.text, "54-34=")
    }

    func testTheSameBarComesWithTheBarOffForTheToolbar() {
        let k = Keyboard(panel: false)
        k.type("2,5+1=")
        XCTAssertEqual(k.bar.middle, Suggestion("2,5+1=3,5", .calculator))
        XCTAssertEqual(k.bar.right, Suggestion("3,5", .calculator))
        XCTAssertEqual(ToolbarResults.only(k.bar), k.bar)
    }

    func testTappingTheMiddleWritesTheLineAndTheRightWritesTheResult() {
        let middle = Keyboard()
        middle.type("Hisob: 54-34=")
        middle.session.pick(1)
        XCTAssertEqual(middle.text, "Hisob: 54-34=20")
        XCTAssertNotEqual(middle.bar.middle?.kind, .calculator)

        let right = Keyboard()
        right.type("Hisob: 54-34=")
        right.session.pick(2)
        XCTAssertEqual(right.text, "Hisob: 20")
    }

    func testWithSpacesTheLineKeepsThemAndGetsOneBeforeTheResult() {
        let k = Keyboard(panel: false)
        k.type("54 - 34 =")
        XCTAssertEqual(k.bar.middle?.text, "54 - 34 = 20")
        k.session.pick(1)
        XCTAssertEqual(k.text, "54 - 34 = 20")
    }

    func testASpaceClosesTheBarAndWritesNoResult() {
        let k = Keyboard()
        k.type("54-34= ")
        XCTAssertEqual(k.text, "54-34= ")
        XCTAssertNotEqual(k.bar.middle?.kind, .calculator)
    }

    func testTheLeftSlotClosesTheBarUntilTheTextChanges() {
        let k = Keyboard()
        k.type("54-34=")
        k.session.pick(0)
        XCTAssertEqual(k.text, "54-34=")
        XCTAssertNotEqual(k.bar.middle?.kind, .calculator)
        k.session.controller.refresh()
        XCTAssertNotEqual(k.bar.middle?.kind, .calculator)
        k.type("x")
        k.backspace()
        k.session.controller.refresh()
        XCTAssertEqual(k.bar.middle?.kind, .calculator)
    }

    func testAnythingThatIsNoCalculationShowsNothing() {
        for text in ["5=", "5/0=", "a+b=", "5+=", "salom=", "x2+3="] {
            let k = Keyboard()
            k.type(text)
            XCTAssertNotEqual(k.bar.middle?.kind, .calculator, text)
        }
    }

    func testNothingIsOfferedOverASelection() {
        let k = Keyboard()
        k.type("5+3=")
        k.selected = true
        k.session.controller.refresh()
        XCTAssertNotEqual(k.bar.middle?.kind, .calculator)
    }

    func testWithTheBarOffAShortcutTypedNowIsOnTheBarForTheToolbar() {
        let k = Keyboard(panel: false, shortcuts: [Abbreviation(shortcut: "salam", phrase: "Assalomu alaykum")])
        k.type("sal")
        XCTAssertTrue(k.bar.isEmpty)
        k.type("am")
        XCTAssertEqual(k.bar.middle, Suggestion("Assalomu alaykum", .abbreviation))
        XCTAssertEqual(ToolbarResults.only(k.bar), k.bar)
        k.type("x")
        XCTAssertTrue(k.bar.isEmpty)
    }

    func testWithTheBarOffOrdinaryWordsAddNothingToTheBar() {
        let k = Keyboard(panel: false, shortcuts: [Abbreviation(shortcut: "salam", phrase: "Assalomu alaykum")])
        k.type("yaxs")
        XCTAssertTrue(k.bar.isEmpty)
        XCTAssertEqual(ToolbarResults.only(SuggestionBar(middle: Suggestion("yaxşi"))), .empty)
    }

    // MARK: - Closing without a separator

    func testClosingAWordChangesNothingMore() {
        let k = Keyboard()
        k.type("shop")
        k.session.controller.closeWord()
        XCTAssertEqual(k.text, "şop")
    }

    func testClosingAnUntouchedWordChangesNothing() {
        let k = Keyboard()
        k.editorHolds("shop")
        k.session.controller.closeWord()
        XCTAssertEqual(k.text, "shop")
    }

    func testClosingWithAutoCorrectOffChangesNothing() {
        let k = Keyboard(autoCorrect: false)
        k.type("shop")
        k.session.controller.closeWord()
        XCTAssertEqual(k.text, "shop")
    }

    func testClosingAShortcutExpandsIt() {
        let k = Keyboard(shortcuts: [Abbreviation(shortcut: "tel", phrase: "+998 90 123 45 67")])
        k.type("tel")
        k.session.controller.closeWord()
        XCTAssertEqual(k.text, "+998 90 123 45 67")
    }

    func testReturnReplacesTheWordBeforeTheLineBreak() {
        let k = Keyboard()
        k.type("shop")
        k.session.enter { k.insert("\n") }
        XCTAssertEqual(k.text, "şop\n")
    }

    // MARK: - The new letters while typing

    func testTheNewLettersAppearWhileTheWordIsTyped() {
        let cases = [("sh", "ş"), ("choy", "çoy"), ("o'zi", "özi"), ("g'oz", "ğoz"), ("Shu", "Şu"), ("SHU", "ŞU"),
                     ("Ch", "Ç"), ("O'n", "Ön"), ("G'", "Ğ"), ("ma'no", "maʼno"), ("ish'", "iş'")]
        for (typed, shown) in cases {
            let k = Keyboard()
            k.type(typed)
            XCTAssertEqual(k.text, shown, typed)
        }
    }

    func testAPairIsOneDeletionAndOneInsertAndTheSecondKeyIsNeverWritten() {
        let k = Keyboard()
        k.type("s")
        k.edits = []
        k.type("h")
        XCTAssertEqual(k.edits, ["-", "+ş"])
        k.edits = []
        k.type("o")
        XCTAssertEqual(k.edits, ["+o"])
    }

    func testASpaceDoesNotConvertAgainAndTheWordIsLearnedAsShown() {
        let k = Keyboard()
        k.type("yaxshimisiz")
        XCTAssertEqual(k.text, "yaxşimisiz")
        XCTAssertEqual(k.bar.left, Suggestion("yaxshimisiz", .typed))
        XCTAssertEqual(k.bar.middle, Suggestion("yaxşimisiz", .correction))
        XCTAssertTrue(k.bar.emphasised)
        k.edits = []
        k.space()
        XCTAssertEqual(k.edits, ["+ "])
        XCTAssertEqual(k.bar.middle?.text, "men")
        XCTAssertEqual(k.count("yaxşimisiz"), 1)
        XCTAssertEqual(k.count("yaxshimisiz"), 0)
        // There is no correction to take back: backspace only deletes.
        k.backspace()
        XCTAssertEqual(k.text, "yaxşimisiz")
    }

    func testBackspaceTakesOneTypedCharacterBack() {
        let k = Keyboard()
        k.type("ish")
        k.backspace()
        XCTAssertEqual(k.text, "is")
        k.type("h")
        XCTAssertEqual(k.text, "iş")
        k.backspace(times: 2)
        XCTAssertEqual(k.text, "i")
        k.type("o'")
        k.backspace()
        XCTAssertEqual(k.text, "io")
    }

    func testTheLeftSlotWritesTheTypedCharactersAndTheWordStaysAsTyped() {
        let k = Keyboard()
        k.type("sho")
        k.session.pick(0)
        XCTAssertEqual(k.text, "sho")
        XCTAssertTrue(k.store.isKept("sho"))
        k.type("pping ch")
        XCTAssertEqual(k.text, "shopping ç")
        let back = Keyboard()
        back.type("sh")
        back.session.pick(0)
        back.backspace()
        back.type("hop ")
        XCTAssertEqual(back.text, "shop ")
    }

    func testTextClearedOrChangedFromOutsideIsNeverDeleted() {
        for content in ["", "boshqa", "s ", "as"] {
            let k = Keyboard()
            k.type("sh")
            // No report from the host: the check before the key is all there is.
            k.text = content
            k.edits = []
            k.type("a")
            XCTAssertEqual(k.text, content + "a")
            XCTAssertEqual(k.edits, ["+a"])
        }
        let gone = Keyboard()
        gone.type("sh")
        gone.text = "xx"
        gone.backspace()
        XCTAssertEqual(gone.text, "x")
    }

    func testAnotherFieldDropsTheWord() {
        let k = Keyboard()
        k.type("sho")
        k.documentID = UUID()
        k.edits = []
        k.backspace()
        XCTAssertEqual(k.edits, ["-"])
        XCTAssertEqual(k.text, "ş")
    }

    func testAnotherPlaceThatEndsTheSameWayDropsTheWord() {
        let k = Keyboard()
        k.type("bir sho")
        // The user taps behind another "şo".
        k.text = "ikki şo"
        k.session.textChanged()
        k.backspace()
        XCTAssertEqual(k.text, "ikki ş")
    }

    func testALateReportOfOurOwnKeyKeepsTheTypedCharacters() {
        let k = Keyboard()
        k.type("ish")
        // The host shows the text as it was one key ago, then as it is.
        k.text = "is"
        k.session.textChanged()
        k.text = "iş"
        k.session.textChanged()
        XCTAssertEqual(k.bar.left, Suggestion("ish", .typed))
        k.backspace()
        XCTAssertEqual(k.text, "is")
    }

    func testAChangedSettingAWordDeletionAndTextPutInElsewhereDropTheWord() {
        let changes: [(Keyboard) -> Void] = [
            { $0.session.configure(.init(panel: false, autoCorrect: true, replacer: true)) },
            { k in k.session.deleteWord {} },
            { $0.session.textReplacedElsewhere() }
        ]
        for change in changes {
            let k = Keyboard()
            k.type("sh")
            change(k)
            k.backspace()
            XCTAssertEqual(k.text, "")
        }
    }

    func testNothingIsRewrittenWhenTheCaretIsInsideAWordOrOverASelection() {
        let inside = Keyboard()
        inside.text = "as"
        inside.after = "lar"
        inside.type("h")
        XCTAssertEqual(inside.text, "ash")

        let selection = Keyboard()
        selection.type("s")
        selection.selected = true
        selection.type("h")
        XCTAssertEqual(selection.text, "sh")
    }

    func testAnExistingWordOnlyChangesInItsLastCharacter() {
        let k = Keyboard()
        k.editorHolds("shahar s")
        k.type("h")
        XCTAssertEqual(k.text, "shahar ş")
        let glued = Keyboard()
        glued.editorHolds("shos")
        glued.type("h")
        XCTAssertEqual(glued.text, "shoş")
        glued.backspace()
        XCTAssertEqual(glued.text, "shos")
    }

    func testAWordThatWasInTheTextIsNotConvertedByASeparator() {
        let k = Keyboard()
        k.editorHolds("so'zlashuv")
        k.space()
        XCTAssertEqual(k.text, "so'zlashuv ")
    }

    func testAWordBehindAnAddressMarkIsLeftAlone() {
        for mark in ["@", "#", "www.", "/", "_", "5"] {
            let k = Keyboard()
            k.text = mark
            k.type("shu ")
            XCTAssertEqual(k.text, "\(mark)shu ")
        }
    }

    func testAnAtSignBehindAWordPutsTheTypedCharactersBack() {
        for mark in ["@", "/", "_"] {
            let k = Keyboard()
            k.type("shox\(mark)")
            XCTAssertEqual(k.text, "shox\(mark)")
        }
    }

    func testSwitchedOffNothingChangesWhileTyping() {
        let k = Keyboard(autoCorrect: false)
        k.type("sh o' g' ch")
        XCTAssertEqual(k.text, "sh o' g' ch")
    }

    func testReturnAddsOnlyTheLineBreakAndEndsTheWord() {
        let k = Keyboard()
        k.type("shop")
        k.edits = []
        k.session.enter { k.insert("\n") }
        XCTAssertEqual(k.edits, ["+\n"])
        XCTAssertEqual(k.text, "şop\n")
    }

    func testAClosingQuoteStaysAsTyped() {
        let k = Keyboard()
        k.type("ish'?")
        XCTAssertEqual(k.text, "iş'?")
    }

    func testTheLexiconGivesAConvertedWordItsCapital() {
        let k = Keyboard()
        k.type("maʼno cash ")
        XCTAssertEqual(k.text, "maʼno caş ")
    }

    func testAMarkStaysAndBackspaceOnlyDeletesIt() {
        let k = Keyboard()
        k.type("yaxshimisiz,")
        k.backspace()
        XCTAssertEqual(k.text, "yaxşimisiz")
    }

    func testSwitchedOffNothingIsRewrittenButTheNewSpellingStaysOnOffer() {
        let k = Keyboard(autoCorrect: false)
        k.type("yaxshimisiz")
        XCTAssertFalse(k.bar.emphasised)
        k.space()
        XCTAssertEqual(k.text, "yaxshimisiz ")
        XCTAssertEqual(k.bar.left, Suggestion("yaxşimisiz", .correction))
        k.session.pick(0)
        XCTAssertEqual(k.text, "yaxşimisiz ")
        XCTAssertEqual(k.count("yaxşimisiz"), 1)
        XCTAssertEqual(k.count("yaxshimisiz"), 0)
    }

    func testDoubleSpaceStillMakesAPeriod() {
        let k = Keyboard()
        k.type("yaxshimisiz ")
        k.space(quickly: true)
        XCTAssertEqual(k.text, "yaxşimisiz. ")
    }

    func testEveryOldSpellingIsConvertedEvenAKnownWord() {
        let k = Keyboard()
        k.type("cash choy ")
        XCTAssertEqual(k.text, "caş çoy ")
    }

    func testAPickedCompletionReplacesTheWordAndNextWordsFollow() {
        let k = Keyboard()
        k.type("me")
        XCTAssertEqual(k.bar.middle?.text, "men")
        k.session.pick(1)
        XCTAssertEqual(k.text, "men ")
        XCTAssertEqual(k.slots, ["ham", "uçun", nil])
        k.session.pick(1)
        XCTAssertEqual(k.text, "men uçun ")
        XCTAssertEqual(k.count("men"), 1)
        XCTAssertEqual(k.count("uçun"), 1)
    }

    func testAfterAWordAndASpaceTheNextWordsAreOffered() {
        let k = Keyboard()
        k.type("men ")
        XCTAssertEqual(k.slots, ["ham", "uçun", nil])
    }

    func testALongWordDeletedToTheEndLeavesTheBarWorkingForTheNextOne() {
        let k = Keyboard()
        k.type("yaxshimisiz")
        k.backspace(times: 20)
        XCTAssertEqual(k.text, "")
        k.type("me")
        XCTAssertEqual(k.bar.middle?.text, "men")
    }

    func testYaxshiAndBackspaceKeepsOfferingTheWord() {
        let k = Keyboard()
        k.type("yaxshi")
        XCTAssertEqual(k.bar.middle?.text, "yaxşi")
        k.backspace()
        XCTAssertEqual(k.bar.left?.text, "yaxsh")
        k.backspace(times: 5)
        XCTAssertTrue(k.bar.isEmpty)
        k.type("yaxshi")
        XCTAssertEqual(k.bar.middle?.text, "yaxşi")
    }

    func testBackspacingOverTheSpaceBringsTheWordsSuggestionsBack() {
        let k = Keyboard(autoCorrect: false)
        k.type("bugun me")
        k.backspace(times: 3)
        XCTAssertEqual(k.text, "bugun")
        XCTAssertEqual(k.bar.middle?.text, "bugun")
    }

    func testTheBarFollowsTheEditorNotWhatWasTyped() {
        let k = Keyboard()
        k.type("yax")
        k.editorHolds("men ")
        XCTAssertEqual(k.slots, ["ham", "uçun", nil])
        k.editorHolds("bu")
        XCTAssertEqual(k.bar.middle?.text, "bugun")
        k.session.pick(1)
        XCTAssertEqual(k.text, "bugun ")
        k.editorHolds("")
        XCTAssertTrue(k.bar.isEmpty)
    }

    func testOurOwnChangeReportedByTheHostKeepsTheTypedCharacters() {
        let k = Keyboard()
        for c in "ish" {
            k.type(String(c))
            k.session.textChanged()
        }
        k.backspace()
        k.session.textChanged()
        XCTAssertEqual(k.text, "is")
    }

    func testACaretMovedByTheUserIsReadAgain() {
        let k = Keyboard()
        k.type("yaxshimisiz ")
        k.text = "bu"
        k.session.textChanged()
        XCTAssertEqual(k.bar.middle?.text, "bugun")
        k.backspace()
        XCTAssertEqual(k.text, "b")
        k.text = "men "
        k.session.textChanged()
        XCTAssertEqual(k.slots, ["ham", "uçun", nil])
    }

    func testASelectionSilencesTheBar() {
        let k = Keyboard()
        k.type("bu")
        k.selected = true
        k.session.textChanged()
        XCTAssertTrue(k.bar.isEmpty)
        k.selected = false
        k.session.textChanged()
        XCTAssertEqual(k.bar.middle?.text, "bugun")
    }

    func testEveryApostropheIsPartOfTheWordAndOZOffersWords() {
        for mark in "'ʼʻ‘’`" {
            let k = Keyboard()
            k.type("o\(mark)")
            XCTAssertFalse(k.bar.isEmpty, "\(mark) after o")
            k.type("z")
            XCTAssertEqual(k.bar.middle?.text, "öz", "\(mark)")
            XCTAssertEqual(k.bar.right?.text, "özbek", "\(mark)")
            k.type("bek ")
            XCTAssertEqual(k.text, "özbek ", "\(mark)")
        }
    }

    func testAnApostropheInsideAWordKeepsItsSuggestions() {
        for mark in "'ʼ’" {
            let k = Keyboard()
            k.type("ma\(mark)")
            XCTAssertTrue(k.slots.contains("maʼno"), "\(mark)")
            k.type("n")
            XCTAssertTrue(k.slots.contains("maʼno"), "\(mark)")
            k.backspace(times: 2)
            XCTAssertFalse(k.bar.isEmpty, "\(mark)")
        }
    }

    func testAnApostropheInFrontOfOrBehindAWordDoesNotSilenceTheBar() {
        let front = Keyboard()
        front.type("'bu")
        XCTAssertEqual(front.bar.middle?.text, "bugun")

        for mark in "'ʼ’" {
            let behind = Keyboard()
            behind.type("bugun\(mark)")
            XCTAssertTrue(behind.slots.contains("bugun\(mark)"), "\(mark)")
            behind.type(" ")
            XCTAssertEqual(behind.text, "bugun\(mark) ")
        }
    }

    // MARK: - Backspace inside the word being typed

    func testAWordFixedWithBackspaceIsStillConverted() {
        for (first, deletes, rest) in [("so'zlashiv", 2, "uv "), ("so'zlaa", 1, "shuv "), ("so'zlashuvv", 1, " ")] {
            let k = Keyboard()
            k.type(first)
            k.backspace(times: deletes)
            k.type(rest)
            XCTAssertEqual(k.text, "sözlaşuv ", "\(first) -\(deletes) \(rest)")
        }
    }

    func testAWordFixedWithBackspaceIsConvertedWhenTheHostReportsEveryEdit() {
        for (first, deletes, rest) in [("so'zlashiv", 2, "uv"), ("so'zlaa", 1, "shuv"), ("so'zlashuvv", 1, "")] {
            let k = Keyboard()
            for c in first { k.type(String(c)); k.session.textChanged() }
            for _ in 0..<deletes { k.backspace(); k.session.textChanged() }
            for c in rest { k.type(String(c)); k.session.textChanged() }
            k.space()
            XCTAssertEqual(k.text, "sözlaşuv ", "\(first) -\(deletes) \(rest)")
        }
    }

    func testAWordGoesOnBeingConvertedAfterTheHostReportedABackspaceLate() {
        let k = Keyboard()
        k.type("so'zlashiv")
        k.backspace(times: 2)
        // The host reports the text as it was before the deletion, then as it is.
        k.text = "sözlaşiv"
        k.session.textChanged()
        k.text = "sözlaş"
        k.session.textChanged()
        k.type("uv ")
        XCTAssertEqual(k.text, "sözlaşuv ")
    }

    // MARK: - Shortcuts

    private static let salam = [Abbreviation(shortcut: "salam", phrase: "Assalomu alaykum"),
                                Abbreviation(shortcut: "shk", phrase: "Shahar kengashi")]

    func testAShortcutIsReplacedBySpaceAndShownInBold() {
        let k = Keyboard(shortcuts: Self.salam)
        k.type("salam")
        XCTAssertEqual(k.bar.middle, Suggestion("Assalomu alaykum", .abbreviation))
        XCTAssertEqual(k.bar.left, Suggestion("salam", .typed))
        XCTAssertTrue(k.bar.emphasised)
        k.space()
        XCTAssertEqual(k.text, "Assalomu alaykum ")
    }

    func testAShortcutWorksWithEveryOtherSwitchOff() {
        let k = Keyboard(autoCorrect: false, panel: false, shortcuts: Self.salam)
        k.type("salam,")
        XCTAssertEqual(k.text, "Assalomu alaykum,")
    }

    func testAShortcutIsFoundByTheTypedCharactersAndTakenBackAsTyped() {
        let k = Keyboard(shortcuts: Self.salam)
        k.type("shk")
        XCTAssertEqual(k.text, "şk")
        XCTAssertEqual(k.bar.middle?.text, "Shahar kengashi")
        k.space()
        XCTAssertEqual(k.text, "Shahar kengashi ")
        k.backspace()
        XCTAssertEqual(k.text, "shk")
        k.space()
        XCTAssertEqual(k.text, "shk ")
        XCTAssertFalse(k.store.isKept("shk"))
    }

    func testMoreLettersAfterAShortcutWasTakenBackAreNotConverted() {
        let k = Keyboard(shortcuts: Self.salam)
        k.type("shk ")
        k.backspace()
        k.type("sh")
        XCTAssertEqual(k.text, "shksh")
    }

    func testALeadingCapitalOnlyCapitalisesTheFirstLetter() {
        let phrase = [Abbreviation(shortcut: "tel", phrase: "mening telefonim: IBM")]
        let k = Keyboard(shortcuts: phrase)
        k.type("Tel ")
        XCTAssertEqual(k.text, "Mening telefonim: IBM ")
        let all = Keyboard(shortcuts: [Abbreviation(shortcut: "tel", phrase: "mening telefonim")])
        all.type("TEL ")
        XCTAssertEqual(all.text, "Mening telefonim ")
        let plain = Keyboard(shortcuts: [Abbreviation(shortcut: "tel", phrase: "mening telefonim")])
        plain.type("tel ")
        XCTAssertEqual(plain.text, "mening telefonim ")
    }

    func testBackspaceBringsTheShortcutBackAndWritesNothingDown() {
        let k = Keyboard(shortcuts: Self.salam)
        k.type("salam ")
        // The host reports our own edit, as it does on a device: the replacement must survive that.
        k.session.textChanged()
        k.backspace()
        XCTAssertEqual(k.text, "salam")
        XCTAssertFalse(k.store.isKept("salam"))
        XCTAssertEqual(k.count("salam"), 0)
        XCTAssertEqual(k.count("assalomu"), 0)
        // Refused once, it stays as typed at the next space.
        k.space()
        XCTAssertEqual(k.text, "salam ")
    }

    func testAShortcutIsNotLearnedAsAWord() {
        let k = Keyboard(shortcuts: Self.salam)
        k.type("salam ")
        XCTAssertEqual(k.count("alaykum"), 0)
        XCTAssertEqual(k.count("assalomu"), 0)
        XCTAssertEqual(k.count("salam"), 0)
    }

    func testWithoutShortcutsNothingChanges() {
        let k = Keyboard()
        k.type("salam ")
        XCTAssertEqual(k.text, "salam ")
    }
}
