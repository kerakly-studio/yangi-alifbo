import Foundation

/// Everything the keyboard does with words in one place: follows the word being typed, drives the bar and
/// the replacement, and feeds the learned words. The controller reports each key; the session never knows
/// about UIKit, so the unit tests play it against a fake editor (like the Android service and
/// `AdaptiveController` together).
final class TypingSession: WordTrackerListener {

    let store: WordStore
    private(set) var tracker: WordTracker!
    private(set) var controller: SuggestionController!
    private weak var editor: SuggestionEditor?
    /// The bar and the replacement the focused field allows.
    private(set) var options = SuggestionController.Options(panel: false, autoCorrect: false)

    init(editor: SuggestionEditor,
         store: WordStore,
         lexicon: @escaping () -> Lexicon?,
         shift: @escaping () -> ShiftState = { .off },
         consumeShift: @escaping () -> Void = {},
         textRewritten: @escaping () -> Void = {},
         clock: @escaping () -> TimeInterval = { Date().timeIntervalSinceReferenceDate },
         abbreviations: @escaping (String) -> Abbreviation? = { _ in nil },
         show: @escaping (SuggestionBar) -> Void = { _ in }) {
        self.editor = editor
        self.store = store
        tracker = WordTracker(listener: self, clock: clock)
        tracker.isEnabled = false
        controller = SuggestionController(
            tracker: tracker,
            engine: SuggestionEngine(lexicon: lexicon, user: store, abbreviations: abbreviations),
            editor: editor,
            options: { [unowned self] in self.options },
            shift: shift,
            consumeShift: consumeShift,
            textRewritten: textRewritten,
            keep: { [unowned self] in self.store.keep($0, remember: self.options.panel || self.options.autoCorrect) },
            show: show)
    }

    private var isActive: Bool { options.panel || options.autoCorrect }

    /// The field, the language or a setting changed: decides again what is on.
    func configure(_ newOptions: SuggestionController.Options) {
        guard newOptions != options else { return }
        controller.drop()
        let wasActive = isActive
        options = newOptions
        tracker.isEnabled = isActive
        if isActive, !wasActive { resync() }
        controller.onOtherInput()
    }

    // MARK: - Learning

    func onWord(_ word: String) { store.onWord(word) }
    func onWordUndone(_ word: String) { store.onWordUndone(word) }
    func onPair(_ previous: String, _ word: String) { store.onPair(previous, word) }

    // MARK: - Keys

    /// A character key: `key` is what it types (as cased), `insert` puts it into the text. `insert` is not
    /// called when the key only changes the word's spelling.
    func type(_ key: String, insert: () -> Void) {
        let feed = {
            insert()
            self.tracker.onText(key)
        }
        if SuggestionController.isSeparator(key) {
            controller.onSeparator(key, type: feed)
        } else {
            controller.onKey(key, type: feed)
            controller.touched = true
            controller.onOtherInput()
        }
    }

    /// The space key: `insert` types it and returns true when two spaces became a period.
    func space(insert: () -> Bool) {
        controller.onSeparator(" ") {
            let period = insert()
            tracker.onSpace()
            if period { tracker.endSentence() }
        }
    }

    func enter(insert: () -> Void) {
        // Before the key, so what the app sends is the replaced text.
        controller.closeWord()
        controller.touched = false
        controller.drop()
        insert()
        tracker.onSeparator()
        controller.onOtherInput()
    }

    /// One press (or one repeat) of backspace. Right after a shortcut was replaced it brings the typed word
    /// back, and inside a word being typed it may spell the rest again; `delete` is not called then.
    func backspace(delete: () -> Void) {
        if controller.revertOnBackspace() { return }
        // Inside a word being typed the new letters are spelled again (`ş` goes back to `s`).
        if controller.onBackspace() {
            controller.touched = true
            return
        }
        delete()
        tracker.onBackspace()
        // Deleted past what the tracker knew: the text says what is in front of the caret now.
        if tracker.prefix == nil { resync() }
        controller.touched = true
        controller.onOtherInput()
    }

    func deleteWord(delete: () -> Void) {
        controller.touched = false
        controller.drop()
        delete()
        tracker.onDeleteWord()
        if tracker.prefix == nil { resync() }
        controller.onOtherInput()
    }

    func pick(_ slot: Int) {
        controller.pick(slot)
    }

    /// Text was pasted, an emoji inserted, the caret moved: read it again.
    func textReplacedElsewhere() {
        controller.drop()
        readAgain()
    }

    private func readAgain() {
        controller.touched = false
        resync()
        controller.onOtherInput()
    }

    /// The host says the text or the caret changed. After our own edits the tracker agrees with the text
    /// and only the bar is computed again, so a replacement can still be taken back; anything else (a tap
    /// elsewhere, the app rewriting its field) is read anew.
    func textChanged() {
        controller.onHostReport()
        if isActive, let editor, !agrees(with: editor) {
            // The host may report our own key late or in steps: still the same word, it stays ours.
            let before = tracker.typed
            let wasTouched = controller.touched
            TypingLog.write("host changed the text: before=\(TypingLog.shown(editor.textBeforeCaret.suffix(20).description)) tracked=\(TypingLog.shown(before))")
            readAgain()
            controller.touched = wasTouched && SuggestionController.isSameWord(before, tracker.typed)
            controller.refresh()
        } else {
            controller.refresh()
        }
    }

    private func agrees(with editor: SuggestionEditor) -> Bool {
        guard !editor.hasSelection else { return tracker.typed == nil }
        let probe = WordTracker()
        probe.resync(before: window(editor.textBeforeCaret), after: editor.textAfterCaret)
        if probe.typed != tracker.typed { return false }
        return probe.typed?.isEmpty != true || probe.previous == tracker.previous
    }

    private func window(_ before: String) -> String {
        String(scalars: before.unicodeScalars.suffix(WordTracker.maxTracked + 1))
    }

    func resync() {
        guard isActive, let editor, !editor.hasSelection else {
            tracker.invalidate()
            return
        }
        tracker.resync(before: window(editor.textBeforeCaret), after: editor.textAfterCaret)
    }
}
