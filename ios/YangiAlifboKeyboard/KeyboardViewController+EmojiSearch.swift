import UIKit

/// An open emoji search. What was typed lives here, in memory only: it is never stored or logged.
struct EmojiSearchSession {
    var query = EmojiQuery()
    var results: [String] = []
    /// The field and the width the search was opened in: either changing closes it.
    let document: UUID
    let width: CGFloat
}

/// The emoji search: the letter keys type into a query above them instead of into the editor.
/// While it is open nothing here or in `+Actions` suggests, learns or rewrites; the document is only
/// compared with what it should be (`EmojiEditGuard`).
extension KeyboardViewController {

    var isSearchingEmoji: Bool { emojiSearch != nil }

    func openEmojiSearch() {
        guard let keyboardView, emojiSearch == nil, keyboardView.hasSearchRoom else { return }
        dismissEmojiPanel()
        keyboardView.resetAllTouches()
        keyboardView.dismissPinnedPopup()
        logic.stopBackspaceRepeat()
        doubleSpace.reset()
        emojiSearch = EmojiSearchSession(document: textDocumentProxy.documentIdentifier, width: view.bounds.width)
        emojiGuard = EmojiEditGuard(documentState)
        // The key log would otherwise write the query down, letter by letter.
        TypingLog.isMuted = true

        let bar = EmojiSearchBar(theme: theme)
        bar.onClose = { [weak self] in
            self?.feedback.play()
            self?.closeEmojiSearch()
        }
        bar.onPick = { [weak self] text in self?.pickSearchedEmoji(text) }
        keyboardView.openSearch(bar)
        keyboardView.setActiveKey(.emojiPicker)

        logic.setLayer(.letters)
        logic.applyAutoCapitalize(false)
        refreshKeyboard()

        EmojiSearchCatalog.shared.onReady = { [weak self] in self?.showSearchResults() }
        EmojiCatalog.shared.onReady = { [weak self] in
            guard self?.isSearchingEmoji == true else { return }
            self?.loadSearchIndex()
        }
        loadSearchIndex()
        showSearchResults()
        #if DEBUG
        DispatchQueue.main.asyncAfter(deadline: .now() + 1) { MemoryProbe.log("emoji search open") }
        #endif
    }

    func closeEmojiSearch() {
        guard emojiSearch != nil else { return }
        emojiSearch = nil
        EmojiSearchCatalog.shared.release()
        TypingLog.isMuted = false
        logic.stopBackspaceRepeat()
        keyboardView?.closeSearch()
        keyboardView?.setActiveKey(nil)
        // Back to the editor: the return key, the shift state and the word in front of the caret.
        refreshKeyboard()
        syncAutoCapitalize()
        updateSuggestionOptions()
        typing.textReplacedElsewhere()
        #if DEBUG
        MemoryProbe.log("emoji search closed")
        #endif
    }

    // MARK: - Keys

    func typeIntoSearch(_ text: String) {
        guard text != "\t" else { return }
        emojiSearch?.query.type(text)
        logic.consumeShiftAfterInsert()
        if logic.layer.isSymbols, SymbolLayer.returnsToLetters(after: text) {
            logic.setLayer(.letters)
        }
        symbolMemory.onTextTyped(on: logic.layer)
        showSearchResults()
    }

    /// A space, which after a symbol also brings the letters back, as in the editor.
    func typeSpaceIntoSearch() {
        let backToLetters = symbolMemory.returnsToLettersAfterSpace(on: logic.layer)
        emojiSearch?.query.type(" ")
        if backToLetters { logic.setLayer(.letters) }
        showSearchResults()
    }

    func deleteFromSearch() {
        emojiSearch?.query.backspace()
        showSearchResults()
    }

    func clearSearchQuery() {
        emojiSearch?.query.clear()
        showSearchResults()
    }

    /// Return types the first match and never sends; with nothing typed or found it does nothing.
    func pickFirstSearchResult() {
        guard let search = emojiSearch,
              !EmojiSearch.normalize(search.query.text).isEmpty,
              let first = search.results.first else { return }
        pickSearchedEmoji(first)
    }

    private func pickSearchedEmoji(_ text: String) {
        feedback.play()
        EmojiStore.shared.use(text)
        textDocumentProxy.insertText(text)
        emojiGuard?.inserted(text, now: documentState)
    }

    // MARK: - Results

    private func loadSearchIndex() {
        guard let data = EmojiCatalog.shared.data else { return }
        EmojiSearchCatalog.shared.load(shown: data.flat)
    }

    /// With nothing typed yet the recent emoji are offered.
    private func showSearchResults() {
        guard var search = emojiSearch else { return }
        let text = search.query.text
        let index = EmojiSearchCatalog.shared.index
        let blank = EmojiSearch.normalize(text).isEmpty
        if blank {
            search.results = EmojiStore.shared.recents.list
        } else {
            let language = preferences.activeLanguage.rawValue
            let preferred = EmojiSearch.languages.contains(language) ? language : EmojiSearch.uz
            search.results = index?.search(text, preferred: preferred).map(toned) ?? []
        }
        emojiSearch = search
        var note: String?
        if !blank {
            if index == nil {
                note = L10n.text("emoji.search.loading")
            } else if search.results.isEmpty {
                note = L10n.text("emoji.search.empty")
            }
        }
        keyboardView?.searchBar?.show(query: text, results: search.results, note: note)
    }

    /// The remembered skin tone, as the panel shows it.
    private func toned(_ emoji: Emoji) -> String {
        let tone = EmojiStore.shared.skins.tone(of: emoji.text)
        return emoji.skins.indices.contains(tone) ? emoji.skins[tone] : emoji.text
    }
}
