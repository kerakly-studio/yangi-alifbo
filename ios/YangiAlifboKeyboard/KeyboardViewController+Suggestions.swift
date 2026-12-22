import UIKit

/// The text around the caret, read and written through the host's document proxy.
final class ProxyEditor: SuggestionEditor {

    private unowned let controller: UIInputViewController

    init(controller: UIInputViewController) {
        self.controller = controller
    }

    private var proxy: UITextDocumentProxy { controller.textDocumentProxy }

    var textBeforeCaret: String {
        TypingSignpost.proxyReads += 1
        return proxy.documentContextBeforeInput ?? ""
    }

    var documentID: UUID? { proxy.documentIdentifier }

    var textAfterCaret: String {
        TypingSignpost.proxyReads += 1
        return proxy.documentContextAfterInput ?? ""
    }

    var hasSelection: Bool {
        TypingSignpost.proxyReads += 1
        return !(proxy.selectedText ?? "").isEmpty
    }

    func insert(_ text: String) { proxy.insertText(text) }
    func deleteBackward() { proxy.deleteBackward() }
}

/// Word suggestions, the new-alphabet replacement and the learned words: wires `TypingSession` to the
/// document proxy, the settings and the strip.
extension KeyboardViewController {

    /// The last "clear learned words" request this process has carried out.
    private static let clearedKey = "learned_words_cleared"

    func makeTypingSession() -> TypingSession {
        TypingSession(editor: proxyEditor,
                      store: wordStore,
                      lexicon: { LexiconLoader.shared.lexicon },
                      shift: { [unowned self] in self.logic.shift },
                      consumeShift: { [unowned self] in self.logic.consumeShiftAfterInsert() },
                      textRewritten: { [unowned self] in self.syncAutoCapitalize() },
                      abbreviations: { AbbreviationStore.shared.find($0) },
                      show: { [unowned self] bar in self.showSuggestions(bar) })
    }

    /// Where the bar goes: into the strip when there is one; without it only a result (a shortcut's text) is
    /// shown, in the middle of the toolbar in place of its letters, and only that part of the keyboard is redrawn.
    /// With neither the shortcut is replaced without a word.
    func showSuggestions(_ bar: SuggestionBar) {
        guard let keyboardView else { return }
        if keyboardView.suggestionStrip.isActive {
            keyboardView.suggestionStrip.show(bar)
            keyboardView.showToolbarResults(.empty)
        } else {
            keyboardView.suggestionStrip.show(.empty)
            keyboardView.showToolbarResults(ToolbarResults.only(bar))
        }
    }

    /// The field, the language or a setting may have changed: decides again whether the bar is shown and
    /// whether words are replaced.
    func updateSuggestionOptions() {
        // Deciding again reads the editor; closing the emoji search does it.
        if isSearchingEmoji { return }
        let allowed = preferences.suggestionsEnabled
            && preferences.activeLanguage == .uzNew
            && fieldAllowsSuggestions
        // The replacement belongs to the bar: without the bar there is nothing to take it back with.
        // Shortcuts are replaced in any plain text field, whatever the language and the two switches say.
        let options = SuggestionController.Options(panel: allowed,
                                                   autoCorrect: allowed && preferences.autoCorrectEnabled,
                                                   replacer: fieldAllowsSuggestions && !AbbreviationStore.shared.isEmpty,
                                                   calculator: fieldAllowsSuggestions)
        if allowed { loadWords() }
        typing.configure(options)
    }

    private var fieldAllowsSuggestions: Bool {
        let proxy = textDocumentProxy
        TypingSignpost.proxyReads += 3
        let type: UIKeyboardType = proxy.keyboardType ?? .default
        let correction: UITextAutocorrectionType = proxy.autocorrectionType ?? .default
        let content: UITextContentType? = proxy.textContentType ?? nil
        return SuggestionPolicy.allows(keyboardType: type,
                                       isSecure: isSecureField,
                                       autocorrectionOff: correction == .no,
                                       contentType: content)
    }

    /// Reads the lexicon and the learned words, both off the main thread and only once they are wanted.
    private func loadWords() {
        LexiconLoader.shared.load { [weak self] in self?.typing.controller.refresh() }
        guard !wordStore.isReady, !isReadingWords else { return }
        isReadingWords = true
        let store = wordStore
        WordStore.queue.async { [weak self] in
            let contents = store.read()
            DispatchQueue.main.async {
                store.install(contents)
                self?.isReadingWords = false
                self?.typing.controller.refresh()
            }
        }
    }

    /// The host app asked to forget the learned words: it cannot reach the extension's files, so it raises a
    /// counter in the shared settings.
    func clearLearnedWordsIfAsked() {
        let asked = preferences.learnedWordsClearRequest
        guard asked != UserDefaults.standard.integer(forKey: Self.clearedKey) else { return }
        wordStore.clear()
        UserDefaults.standard.set(asked, forKey: Self.clearedKey)
    }

    /// The shortcuts of the app (read again when the file changed) and the iPhone's own text replacements.
    /// Asked for when the keyboard loads and each time it appears; only entries whose text differs from the
    /// shortcut are taken (contacts and plain words are not shortcuts). The app shows them (read-only), so
    /// with Full Access they are written down for it too.
    func loadShortcuts() {
        AbbreviationStore.shared.reloadIfChanged()
        requestSupplementaryLexicon { [weak self] lexicon in
            let entries = lexicon.entries.compactMap { entry -> Abbreviation? in
                guard entry.userInput != entry.documentText,
                      AbbreviationStore.shortcutProblem(entry.userInput) == nil,
                      AbbreviationStore.phraseProblem(entry.documentText) == nil else { return nil }
                return Abbreviation(shortcut: entry.userInput, phrase: entry.documentText)
            }
            DispatchQueue.main.async {
                guard let self else { return }
                AbbreviationStore.shared.setSystem(entries, persist: self.hasFullAccess)
                self.updateSuggestionOptions()
            }
        }
    }

    /// Whether the strip is there is decided with every layout (`refreshKeyboard`).
    func updateSuggestionStrip() {
        guard let keyboardView else { return }
        let pick: (Int) -> Void = { [weak self] slot in
            guard let self else { return }
            self.feedback.play()
            self.doubleSpace.reset()
#if VOICE
            if self.dictationRun != nil { self.interruptDictation(); return }
#endif
            self.typing.pick(slot)
            self.refreshKeyboard()
        }
        keyboardView.suggestionStrip.onPick = pick
        keyboardView.toolbarResults.onPick = pick
    }
}
