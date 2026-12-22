import Foundation

/// The text around the caret, as a keyboard sees it (`UITextDocumentProxy`, or a fake in the tests).
protocol SuggestionEditor: AnyObject {
    var textBeforeCaret: String { get }
    var textAfterCaret: String { get }
    var hasSelection: Bool { get }
    func insert(_ text: String)
    /// Removes one user-perceived character before the caret.
    func deleteBackward()
    /// Which field this is; nil where there is no telling (the tests' plain editor).
    var documentID: UUID? { get }
}

extension SuggestionEditor {

    var documentID: UUID? { nil }

    private static var addressMarks: Set<Unicode.Scalar> { ["@", "#", "/", "\\", "_", "."] }

    /// True when nothing is selected and `text` stands right in front of the caret.
    func endsWith(_ text: String) -> Bool {
        guard !hasSelection else { return false }
        let before = textBeforeCaret.precomposedStringWithCanonicalMapping.unicodeScalars
        let wanted = Array(text.unicodeScalars)
        return before.count >= wanted.count && Array(before.suffix(wanted.count)) == wanted
    }

    /// True when `word`, right in front of the caret, is a whole word that may be rewritten: nothing
    /// selected, no letter behind the caret, and in front of it neither more of a word nor the start of an
    /// address, a tag or a path (`@`, `#`, `/`, `.`).
    func isWholeWord(_ word: String) -> Bool {
        guard endsWith(word) else { return false }
        var front = Array(textBeforeCaret.precomposedStringWithCanonicalMapping.unicodeScalars)
        front.removeLast(word.unicodeScalars.count)
        if let previous = front.last {
            if WordRules.isLetterOrDigit(previous) || Self.addressMarks.contains(previous) { return false }
            // An apostrophe in front is an opening quote only when no letter precedes it.
            if WordRules.isApostrophe(previous), front.count > 1, WordRules.isLetter(front[front.count - 2]) { return false }
        }
        guard let next = textAfterCaret.unicodeScalars.first else { return true }
        return !WordRules.isLetterOrDigit(next) && !WordRules.isApostrophe(next)
    }

    /// Rewrites `old`, which stands in front of the caret (the caller has checked), as `new`.
    func replaceBeforeCaret(_ old: String, with new: String) {
        for _ in 0..<old.count { deleteBackward() }
        insert(new)
    }
}

/// Between the keyboard and the `SuggestionEngine`: decides what the bar shows, writes the new alphabet into
/// the word as it is typed, replaces a shortcut when a separator closes the word, takes that back on the next
/// backspace, and puts a tapped suggestion into the text. What the bar offers is read from the text every
/// time; the `WordTracker` follows the word for learning. There is no composing text: a rewrite is backspaces
/// and one insert, made only after the text in front of the caret was checked. Mirrors `SuggestionController.kt`.
final class SuggestionController {

    struct Options: Equatable {
        /// The bar is shown.
        var panel: Bool
        /// The word is rewritten into new letters as it is typed.
        var autoCorrect: Bool
        /// A separator may replace a shortcut; independent of the other two.
        var replacer = true
        /// A calculation ending in `=` is offered.
        var calculator = true
    }

    /// A word and its other spelling: `typed` by the user, `other` made of it, `separator` behind.
    private struct Swap {
        let typed: String
        let other: String
        let separator: String
    }

    /// The word being typed, kept in memory only. `raw` is what the keys said and `shown` what stands in the
    /// text for it. `head` is text of the same word that was in the text already: it is never rewritten.
    /// `verbatim` means the user asked for this word as typed.
    private struct LiveWord {
        var head: String
        var raw: String
        var shown: String
        var verbatim = false

        var rawWord: String { head + raw }
        var shownWord: String { head + shown }
        var converted: Bool { !raw.unicodeScalars.elementsEqual(shown.unicodeScalars) }
    }

    private static let space = " "
    /// Typed right behind a word, these make it part of an address.
    private static let addressJoiners: Set<String> = ["@", "/", "\\", "_"]
    /// How much of the text in front of the live word is remembered, to know the place again.
    private static let frontWindow = 16
    /// The marks that close a word like a space does.
    private static let separators: Set<Character> = [".", ",", "!", "?", ":", ";", ")", "]", "}", "\"", "»", "\u{201D}", "…"]

    /// True when typing `text` ends the word in front of it.
    static func isSeparator(_ text: String) -> Bool {
        text.count == 1 && separators.contains(text.first!)
    }

    private let tracker: WordTracker
    private let engine: SuggestionEngine
    private weak var editor: SuggestionEditor?
    private let options: () -> Options
    private let shift: () -> ShiftState
    /// A word was taken from the bar: a waiting one-shot Shift is used up.
    private let consumeShift: () -> Void
    /// The text changed by an edit of ours that was not a key: auto-capitalisation looks again.
    private let textRewritten: () -> Void
    /// The user took the correction of this spelling back.
    private let keep: (String) -> Void
    private let show: (SuggestionBar) -> Void

    private var live: LiveWord?
    /// The field the live word is in, and the end of the text that stood in front of it. A keyboard on iOS
    /// gets no caret offsets: these tell another place that happens to end the same way apart.
    private var liveDocument: UUID?
    private var liveFront = ""

    /// The shortcut the last separator replaced, while nothing else has happened since.
    private var applied: Swap?
    /// With the automatic correction off: the new spelling still on offer behind the space.
    private var offered: Swap?
    /// The calculation the user closed the bar of with its left slot: hidden until the text in front of the caret changes.
    private var dismissed: String?
    /// Reads the word at the caret out of the text; follows nothing between two reads.
    private let reader = WordTracker()

    private(set) var bar = SuggestionBar.empty

    /// A correction just taken back: the separator that comes right after keeps this spelling, once.
    private var skipOnce: String?

    /// The word at the caret got a key of ours (a letter, an apostrophe, a backspace) since the last
    /// separator and since the caret was moved elsewhere. Only such a word has its shortcut replaced when it
    /// is closed without a separator, see `closeWord`.
    var touched = false

    /// True when `after`, read again from the text, is still the word that was being edited as `before`
    /// (the same, or one an edit or two ahead or behind of it): a report about our own keys, not a jump.
    static func isSameWord(_ before: String?, _ after: String?) -> Bool {
        guard let before, let after, !before.isEmpty, !after.isEmpty else { return false }
        return before.hasPrefix(after) || after.hasPrefix(before)
    }

    init(tracker: WordTracker,
         engine: SuggestionEngine,
         editor: SuggestionEditor,
         options: @escaping () -> Options,
         shift: @escaping () -> ShiftState = { .off },
         consumeShift: @escaping () -> Void = {},
         textRewritten: @escaping () -> Void = {},
         keep: @escaping (String) -> Void,
         show: @escaping (SuggestionBar) -> Void = { _ in }) {
        self.tracker = tracker
        self.engine = engine
        self.editor = editor
        self.options = options
        self.shift = shift
        self.consumeShift = consumeShift
        self.textRewritten = textRewritten
        self.keep = keep
        self.show = show
    }

    // MARK: - The word being typed

    /// The word being typed is no longer ours to rewrite: the caret or the field changed, or the text did by
    /// some other way than a letter or a backspace.
    func drop() {
        live = nil
    }

    /// A key that is no separator: `type` writes `text` (as cased) as usual. When the new letters ask for
    /// another spelling of the word, that spelling is written instead and `type` is not called.
    func onKey(_ text: String, type: () -> Void) {
        guard options().autoCorrect else {
            drop()
            type()
            return
        }
        guard SuggestionController.isWordText(text) else {
            // An at sign, a slash or an underscore makes the word part of an address: as typed.
            if SuggestionController.addressJoiners.contains(text) { restoreRaw() }
            drop()
            type()
            return
        }
        // The text no longer holds what we wrote: nothing in it is touched.
        if let word = live, !holds(word) {
            drop()
            type()
            return
        }
        guard var word = live ?? adopt(text) else {
            type()
            return
        }
        let raw = word.raw + text
        let shown = spell(word.head, raw, verbatim: word.verbatim)
        if shown.unicodeScalars.elementsEqual((word.shown + text).unicodeScalars) {
            type()
        } else {
            rewrite(word, as: shown)
            consumeShift()
            textRewritten()
        }
        word.raw = raw
        word.shown = shown
        live = word.shownWord.unicodeScalars.count <= WordTracker.maxTracked ? word : nil
    }

    /// Backspace inside the word being typed takes one typed character back and spells the rest again. False
    /// when a plain deletion does the same, and backspace then deletes as usual.
    func onBackspace() -> Bool {
        guard let word = live else { return false }
        guard options().autoCorrect, holds(word) else {
            drop()
            return false
        }
        let raw = String(word.raw.dropLast())
        let shown = spell(word.head, raw, verbatim: word.verbatim)
        var next = word
        next.raw = raw
        next.shown = shown
        live = raw.isEmpty ? nil : next
        if !word.shown.isEmpty, shown == String(word.shown.dropLast()) { return false }
        rewrite(word, as: shown)
        textRewritten()
        refresh()
        return true
    }

    /// The host reports the text or the caret. The live word stays while the report can be one of our own
    /// keys, also a late one; anything else drops it. Every key checks the text again before it edits.
    func onHostReport() {
        guard let word = live, let editor else { return }
        guard !editor.hasSelection, editor.documentID == liveDocument else {
            drop()
            return
        }
        // The word as it is now, then as it was after each earlier key.
        var states = [word.shownWord]
        var raw = word.raw.dropLast()
        while !raw.isEmpty {
            states.append(word.head + spell(word.head, String(raw), verbatim: word.verbatim))
            raw = raw.dropLast()
        }
        let ours = states.contains { editor.endsWith($0) && samePlace(front(of: $0)) }
        if !ours { drop() }
    }

    /// A word starts at the caret, or one that stands there already goes on. Of the latter only the last
    /// character may still change (`s` + `h`); what is in front of it is left as it is.
    private func adopt(_ text: String) -> LiveWord? {
        guard readEditor(), let found = reader.typed, let editor, editor.isWholeWord(found) else { return nil }
        // An apostrophe that starts a word is a quote.
        if found.isEmpty, text.unicodeScalars.first.map(WordRules.isApostrophe) == true { return nil }
        let tail = String(found.suffix(1))
        let word = LiveWord(head: String(found.dropLast()), raw: tail, shown: tail)
        remember(word)
        return word
    }

    /// Notes where `word`, which stands in front of the caret, is.
    private func remember(_ word: LiveWord) {
        liveDocument = editor?.documentID
        liveFront = front(of: word.shownWord)
    }

    private func front(of word: String) -> String {
        guard let editor else { return "" }
        var before = Array(editor.textBeforeCaret.precomposedStringWithCanonicalMapping.unicodeScalars)
        before.removeLast(min(word.unicodeScalars.count, before.count))
        return String(scalars: before.suffix(SuggestionController.frontWindow))
    }

    /// Equal, allowing for a host that shows less of the text.
    private func samePlace(_ front: String) -> Bool {
        front == liveFront
            || (!front.isEmpty && !liveFront.isEmpty && (front.hasSuffix(liveFront) || liveFront.hasSuffix(front)))
    }

    /// The same field still shows the word, whole, in front of the caret.
    private func holds(_ word: LiveWord) -> Bool {
        guard let editor, editor.documentID == liveDocument else { return false }
        return editor.isWholeWord(word.shownWord)
    }

    private func spell(_ head: String, _ raw: String, verbatim: Bool) -> String {
        if verbatim { return raw }
        // The capital the lexicon gives belongs to a whole word, not to its tail.
        return head.isEmpty ? engine.live(raw) : UzTransliterator.convert(raw)
    }

    /// Writes `shown` where `word` shows its spelling now; the caller has checked the text.
    private func rewrite(_ word: LiveWord, as shown: String) {
        guard let editor else { return }
        let same = zip(word.shown, shown).prefix { $0 == $1 }.count
        for _ in same..<word.shown.count { editor.deleteBackward() }
        if shown.count > same { editor.insert(String(shown.dropFirst(same))) }
        tracker.replace(word.head + shown)
    }

    /// Puts the typed characters back and leaves the word alone from now on.
    private func restoreRaw() {
        guard var word = live, word.converted, holds(word) else { return }
        rewrite(word, as: word.raw)
        word.shown = word.raw
        word.verbatim = true
        live = word
        textRewritten()
    }

    // MARK: - Separators and the bar

    /// A separator is typed: `type` does that. A shortcut in front of it is replaced first.
    func onSeparator(_ separator: String, type: () -> Void) {
        applied = nil
        offered = nil
        touched = false
        // The word is read from the text itself: however it got there (backspace, a jump, the host), its end
        // is what counts.
        readEditor()
        var typed: String? = reader.typed?.isEmpty == false ? reader.typed : nil
        let skipped = typed != nil && typed == skipOnce
        if skipped { typed = nil }
        skipOnce = nil
        // A shortcut is looked up by the keys that were pressed (`shk`), then by what they show.
        let pressed = live.flatMap { $0.shownWord == typed ? $0.rawWord : nil } ?? typed
        drop()
        var shortcut: String?
        if options().replacer, let typed, let pressed {
            shortcut = self.shortcut(for: pressed) ?? self.shortcut(for: typed)
        }
        var replaced = false
        if let shortcut, let typed, let editor, editor.isWholeWord(typed) {
            editor.replaceBeforeCaret(typed, with: shortcut)
            // A shortcut's text is no word the user typed: nothing of it is learned.
            tracker.invalidate()
            replaced = true
        }
        type()
        if replaced { resyncTracker() }
        TypingLog.write("word \(TypingLog.shown(tracker.typed ?? typed)) sep=\(TypingLog.shown(separator)) "
                        + "takenBackJustNow=\(skipped) autoCorrect=\(options().autoCorrect) "
                        + "considered=\(TypingLog.shown(typed)) shortcut=\(shortcut != nil) replaced=\(replaced)")
        if replaced, let pressed, let shortcut {
            applied = Swap(typed: pressed, other: shortcut, separator: separator)
        } else if let typed, shortcut == nil, !options().autoCorrect, separator == SuggestionController.space,
                  let other = engine.correction(typed) {
            offered = Swap(typed: typed, other: other, separator: separator)
        }
        refresh()
    }

    private func shortcut(for word: String) -> String? {
        guard let found = engine.resolve(word, alphabet: false), found.kind == .abbreviation else { return nil }
        return found.insert
    }

    /// The word is closed without a separator, on Return. Only a word the user typed (`touched`) is
    /// replaced, so Return in a field with old text changes nothing.
    func closeWord() {
        guard touched else { return }
        onSeparator("") {}
    }

    /// Something was typed, deleted or changed: what could be taken back no longer can.
    func onOtherInput() {
        applied = nil
        offered = nil
        skipOnce = nil
        refresh()
    }

    /// Backspace right after a shortcut was replaced: the typed spelling comes back. Behind a space the space goes
    /// too, so the word is open again; a punctuation mark stays. False when there is nothing to take back,
    /// and backspace then deletes as usual.
    func revertOnBackspace() -> Bool {
        guard let swap = applied else { return false }
        applied = nil
        guard editor?.endsWith(swap.other + swap.separator) == true else { return false }
        takeBack(swap, behind: swap.separator == SuggestionController.space ? "" : swap.separator)
        TypingLog.write("revert by backspace \(TypingLog.shown(swap.other)) -> \(TypingLog.shown(swap.typed))")
        refresh()
        return true
    }

    /// A tap on slot `slot` of the bar.
    func pick(_ slot: Int) {
        guard bar.slots.indices.contains(slot), let suggestion = bar.slots[slot], let editor else { return }
        TypingLog.write("pick slot \(slot) \(suggestion.kind) \(TypingLog.shown(suggestion.text))")
        if suggestion.kind == .calculator || suggestion.kind == .source {
            pickCalculation(slot)
            refresh()
            return
        }
        // The left slot of a converted word: the keys as pressed, and the word stays open.
        if suggestion.kind == .typed, let word = live, word.converted {
            keep(Lexicon.key(word.rawWord))
            restoreRaw()
            refresh()
            return
        }
        drop()
        let swap = applied
        let offer = offered
        applied = nil
        offered = nil
        touched = false
        if suggestion.kind == .revert, let swap {
            if editor.endsWith(swap.other + swap.separator) { takeBack(swap, behind: swap.separator) }
        } else if suggestion.kind == .correction, let offer {
            if editor.endsWith(offer.typed + offer.separator) {
                editor.replaceBeforeCaret(offer.typed + offer.separator, with: offer.other + offer.separator)
                tracker.revert(offer.other)
                feed(offer.separator)
                textRewritten()
            }
        } else {
            insert(suggestion)
        }
        refresh()
    }

    /// Puts the original spelling of `swap` back, followed by `behind`, and remembers the refusal.
    private func takeBack(_ swap: Swap, behind: String) {
        editor?.replaceBeforeCaret(swap.other + swap.separator, with: swap.typed + behind)
        // Taking a shortcut back says nothing about the spelling of a word: it is not remembered.
        // The next separator straight after leaves this spelling as it is; any other key forgets that.
        skipOnce = swap.typed
        tracker.invalidate()
        resyncTracker()
        // The word is open again, and as typed: more letters must not convert it.
        live = nil
        if behind.isEmpty {
            let word = LiveWord(head: "", raw: swap.typed, shown: swap.typed, verbatim: true)
            remember(word)
            live = word
        }
        textRewritten()
    }

    /// A completion or a next word: it replaces the current word, and a space follows.
    private func insert(_ suggestion: Suggestion) {
        guard let editor, readEditor(), let current = reader.typed else { return }
        if !current.isEmpty, !editor.isWholeWord(current) { return }
        // The tracker lost the word (a jump, a long deletion): it picks it up from the text too.
        if tracker.typed != current { tracker.resync(before: window(editor.textBeforeCaret), after: editor.textAfterCaret) }
        // Tapping the spelling as typed says: this is what I mean.
        if suggestion.kind == .typed, engine.resolve(current)?.kind == .correction { keep(Lexicon.key(current)) }
        editor.replaceBeforeCaret(current, with: suggestion.text + SuggestionController.space)
        tracker.replace(suggestion.text)
        tracker.onSpace()
        consumeShift()
    }

    /// Reads the text into the tracker again, so that it agrees with it after a shortcut's text went in.
    private func resyncTracker() {
        guard let editor, !editor.hasSelection else { return }
        tracker.resync(before: window(editor.textBeforeCaret), after: editor.textAfterCaret)
    }

    private func window(_ before: String) -> String {
        String(scalars: before.unicodeScalars.suffix(WordTracker.maxTracked + 1))
    }

    /// Reads the text again; false when there is none to read (a selection).
    @discardableResult
    private func readEditor() -> Bool {
        guard let editor, !editor.hasSelection else {
            reader.invalidate()
            return false
        }
        reader.resync(before: window(editor.textBeforeCaret), after: editor.textAfterCaret)
        return true
    }

    private func feed(_ text: String) {
        if text == SuggestionController.space {
            tracker.onSpace()
        } else if !text.isEmpty {
            tracker.onText(text)
        }
    }

    /// One letter or apostrophe: what a word is typed with.
    private static func isWordText(_ text: String) -> Bool {
        let scalars = text.unicodeScalars
        guard scalars.count == 1, let c = scalars.first else { return false }
        return WordRules.isLetter(c) || WordRules.isApostrophe(c)
    }

    /// Computes the bar again and shows it.
    func refresh() {
        bar = compute()
        show(bar)
    }

    private func compute() -> SuggestionBar {
        let options = options()
        guard options.panel else { return shortcutOnly(options) }
        readEditor()
        let typed = reader.typed
        if let swap = applied {
            let next = typed == "" ? following() : []
            return SuggestionBar(left: Suggestion(swap.typed, .revert),
                                 middle: next.first,
                                 right: next.count > 1 ? next[1] : nil)
        }
        if let bar = calculatorBar() { return bar }
        guard let typed else { return .empty }
        if !typed.isEmpty {
            guard options.autoCorrect, let word = live, word.converted, word.shownWord == typed else {
                return engine.forTyped(typed, autoCorrect: false)
            }
            let bar = engine.forTyped(word.rawWord, autoCorrect: true)
            if !bar.isEmpty { return bar }
            return SuggestionBar(left: Suggestion(word.rawWord, .typed),
                                 middle: Suggestion(word.shownWord, .correction),
                                 emphasised: true)
        }
        if let offer = offered {
            let next = following()
            return SuggestionBar(left: Suggestion(offer.other, .correction),
                                 middle: next.first,
                                 right: next.count > 1 ? next[1] : nil)
        }
        return SuggestionBar.ofRanked(following())
    }

    /// With the bar off: only a shortcut that is typed now is shown, and only where there is room for it (the
    /// keyboard view decides: the strip, or the toolbar's middle). Nothing is read from the text when there is none.
    private func shortcutOnly(_ options: Options) -> SuggestionBar {
        guard applied == nil else { return .empty }
        if let bar = calculatorBar() { return bar }
        guard options.replacer else { return .empty }
        readEditor()
        guard let typed = reader.typed, !typed.isEmpty else { return .empty }
        let pressed = live.flatMap { $0.shownWord == typed ? $0.rawWord : nil } ?? typed
        return engine.shortcutBar(pressed) ?? .empty
    }

    /// A calculation that ends in `=` in front of the caret and is not dismissed: `54-34=`, `54-34=20`, `20`.
    private func calculation() -> Resolution? {
        guard options().calculator, let editor, !editor.hasSelection,
              !(editor.textAfterCaret.unicodeScalars.first.map { WordRules.isLetterOrDigit($0) } ?? false),
              let found = engine.offer(String(editor.textBeforeCaret.suffix(SuggestionController.calculationWindow))) else {
            dismissed = nil
            return nil
        }
        return found.source == dismissed ? nil : found
    }

    private func calculatorBar() -> SuggestionBar? {
        guard let found = calculation() else { return nil }
        return SuggestionBar(left: Suggestion(found.source ?? "", .source),
                             middle: Suggestion(found.display, .calculator),
                             right: found.alternative.map { Suggestion($0, .calculator) },
                             emphasised: true)
    }

    /// A tap on the calculation's bar: the left slot only closes it, the others write the text in.
    private func pickCalculation(_ slot: Int) {
        guard let found = calculation(), let source = found.source, let editor else { return }
        let text: String?
        switch slot {
        case 1: text = found.insert
        case 2: text = found.alternative
        default: text = nil
        }
        guard let text else {
            dismissed = source
            return
        }
        guard editor.endsWith(source) else { return }
        editor.replaceBeforeCaret(source, with: text)
        tracker.invalidate()
        resyncTracker()
        textRewritten()
    }

    /// How far in front of the caret a calculation is looked for.
    private static let calculationWindow = 80

    /// The next words, in the case the keyboard is in.
    private func following() -> [Suggestion] {
        guard let previous = reader.previous else { return [] }
        let state = shift()
        return engine.nextWords(previous).map { word in
            switch state {
            case .capsLocked: return Suggestion(word.uppercased())
            case .shifted: return Suggestion(SuggestionEngine.capitalised(word))
            case .off: return Suggestion(word)
            }
        }
    }
}
