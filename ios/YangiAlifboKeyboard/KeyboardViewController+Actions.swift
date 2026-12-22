import UIKit

/// Everything the keyboard *does*: editing, language switching and the
/// language list (spec §3, §5a).
extension KeyboardViewController: KeyboardViewDelegate {

    // MARK: - KeyboardViewDelegate

    func keyboardView(_ view: KeyboardView, didTrigger action: KeyboardAction) {
        // Any action but a space (or shift) breaks the double-space chain.
        switch action {
        case .insert(" "), .shift:
            break
        default:
            doubleSpace.reset()
        }
#if VOICE
        // Any key stops a dictation and then does its job; backspace only stops it.
        if dictationRun != nil {
            interruptDictation()
            if case .backspace = action { swallowsBackspaceHold = true; return }
            if case .deleteWord = action { return }
        }
        if swallowsBackspaceHold {
            switch action {
            case .backspaceRepeatBegan, .deleteWord: return
            case .backspaceRepeatEnded: swallowsBackspaceHold = false; return
            default: swallowsBackspaceHold = false
            }
        }
#endif
        if isSearchingEmoji, handleInSearch(action) { return }
        switch action {
        case .insert(let text):
            TypingSignpost.begin()
            defer { TypingSignpost.committedText() }
            if text == " " {
                insertSpace()
            } else {
                typing.type(cased(text)) { insert(text) }
                symbolMemory.onTextTyped(on: logic.layer)
                // The iPhone habit: an apostrophe on a symbol page types and goes back to the letters.
                if logic.layer.isSymbols, SymbolLayer.returnsToLetters(after: text) {
                    logic.setLayer(.letters)
                }
            }
        case .shift:
            logic.handleShiftTap()
        case .capsLock:
            logic.handleCapsLockTap()
        case .dismissKeyboard:
            dismissKeyboard()
        case .backspace:
            deleteBackward()
            syncAutoCapitalize()
        case .backspaceRepeatBegan:
            logic.startBackspaceRepeat()
        case .backspaceRepeatEnded:
            logic.stopBackspaceRepeat()
            syncAutoCapitalize()
        case .deleteWord:
            deleteWord()
        case .moveCursor(let offset):
            textDocumentProxy.adjustTextPosition(byCharacterOffset: offset)
            typing.textReplacedElsewhere()
            // The proxy reports the new place only a little later.
            DispatchQueue.main.async { [weak self] in self?.typing.textChanged() }
        case .nextLanguage:
            switchToNextLanguage()
        case .nextKeyboard:
            advanceToNextInputMode()
        case .languagePicker:
            presentLanguagePicker()
        case .keyboardList(let source, let event):
            presentSystemKeyboardList(from: source, event: event)
        case .clipboard:
            dismissEmojiPanel()
            toggleClipboardPanel()
        case .emoji:
            toggleEmojiPanel()
        case .switchLayer(let layer):
            logic.setLayer(layer)
        case .returnKey:
            typing.enter { insert("\n") }
            // Same rule as the space bar: back to the letters once a symbol was typed.
            if symbolMemory.returnsToLettersAfterSpace(on: logic.layer) {
                logic.setLayer(.letters)
            }
        }
    }

    /// While the emoji search is open the text keys type into it. Returns false for what works
    /// as usual (shift, pages, languages, keyboards).
    private func handleInSearch(_ action: KeyboardAction) -> Bool {
        switch action {
        case .insert(" "):
            typeSpaceIntoSearch()
        case .insert(let text):
            typeIntoSearch(text)
        case .backspace:
            deleteFromSearch()
        case .deleteWord:
            clearSearchQuery()
        case .returnKey:
            pickFirstSearchResult()
        case .emoji:
            closeEmojiSearch()
        case .moveCursor, .clipboard:
            break
        default:
            return false
        }
        return true
    }

    func keyboardViewDidRequestFeedback(_ view: KeyboardView) {
        feedback.play()
    }

    func keyboardViewHasMultipleLanguages(_ view: KeyboardView) -> Bool {
        preferences.enabledLanguages.count > 1
    }

    // MARK: - Editing

    /// What a key types in the current shift state.
    private func cased(_ text: String) -> String {
        logic.shift.isUppercase ? text.uppercased() : text
    }

    /// - Returns: what was really typed.
    @discardableResult
    func insert(_ text: String) -> String {
        let output = cased(text)
        textDocumentProxy.insertText(output)
        logic.consumeShiftAfterInsert()
        syncAutoCapitalize(after: output)
        return output
    }

    /// One press, or one repeat, of backspace.
    func deleteBackward() {
        // The repeat timer of a held backspace lands here too.
        if isSearchingEmoji {
            deleteFromSearch()
            return
        }
        typing.backspace { textDocumentProxy.deleteBackward() }
    }

    /// A space: a second one soon after the first turns the word's trailing space
    /// into `. ` (spec §3.3), and on a symbol page it goes back to the letters.
    func insertSpace() {
        let now = Date().timeIntervalSinceReferenceDate
        let type: UIKeyboardType = textDocumentProxy.keyboardType ?? .default
        // Always on (no setting): only the field type decides.
        let enabled = DoubleSpacePeriod.isFieldAllowed(keyboardType: type, isSecure: isSecureField)
        typing.space {
            // Read after a replacement: the word in front may just have been rewritten.
            let period = doubleSpace.onSpace(at: now,
                                             contextBefore: textDocumentProxy.documentContextBeforeInput,
                                             enabled: enabled)
            if period {
                textDocumentProxy.deleteBackward()
                textDocumentProxy.insertText(". ")
                syncAutoCapitalize()
            } else {
                insert(" ")
            }
            return period
        }
        if symbolMemory.returnsToLettersAfterSpace(on: logic.layer) {
            logic.setLayer(.letters)
        }
    }

    func deleteWord() {
        typing.deleteWord { deleteWordInText() }
        syncAutoCapitalize()
    }

    private func deleteWordInText() {
        let count = WordDeleter.deleteCount(before: textDocumentProxy.documentContextBeforeInput)
        if count == 0 {
            textDocumentProxy.deleteBackward()
        } else {
            for _ in 0..<count {
                textDocumentProxy.deleteBackward()
            }
        }
    }

    /// Spec §3.1 — capitalise the first letter of a sentence.
    /// - Parameter typed: what was just inserted. A letter or digit can never leave the cursor at
    ///   the start of a sentence, so the text before the cursor does not have to be read (a read
    ///   goes through the host app) for every letter typed.
    func syncAutoCapitalize(after typed: String? = nil) {
        // The editor is left alone while the keys type into the emoji search.
        if isSearchingEmoji { return }
        if capitalizesSentences, InputLogic.leavesCapsOff(typed) {
            logic.applyAutoCapitalize(false)
            return
        }
        TypingSignpost.contextReads += 1
        TypingSignpost.proxyReads += 1
        if capitalizesEveryCharacter {
            logic.applyAutoCapitalize(true)
            return
        }
        guard capitalizesSentences else {
            logic.applyAutoCapitalize(false)
            return
        }
        let shouldCapitalize = InputLogic.shouldAutoCapitalize(
            after: textDocumentProxy.documentContextBeforeInput
        )
        logic.applyAutoCapitalize(shouldCapitalize)
    }

    // MARK: - Languages (spec §5a)

    /// Globe tap: move to the next enabled language, wrapping round.
    func switchToNextLanguage() {
        let next = KeyboardPrefs.shared.languageAfterActive()
        guard next != preferences.activeLanguage else { return }
        KeyboardPrefs.shared.activeLanguage = next
        logic.setLayer(.letters)
        reloadPreferences(force: true)
        Log.debug("Language switched to \(next.rawValue)")
    }

    /// Globe long press with several languages enabled.
    func presentLanguagePicker() {
        guard languagePicker == nil else { return }
        let picker = LanguagePickerView(languages: preferences.enabledLanguages,
                                        active: preferences.activeLanguage,
                                        theme: theme)
        picker.frame = view.bounds
        picker.onSelect = { [weak self] language in
            guard let self else { return }
            self.dismissLanguagePicker()
            guard language != self.preferences.activeLanguage else { return }
            KeyboardPrefs.shared.activeLanguage = language
            self.logic.setLayer(.letters)
            self.reloadPreferences(force: true)
        }
        picker.onOtherKeyboard = { [weak self] in
            guard let self else { return }
            self.dismissLanguagePicker()
            // The originating `UIEvent` is long gone by now, so the system list
            // cannot be anchored — hand over to the next keyboard instead.
            self.advanceToNextInputMode()
        }
        picker.onDismiss = { [weak self] in
            self?.dismissLanguagePicker()
        }
        view.addSubview(picker)
        view.bringSubviewToFront(picker)
        languagePicker = picker
    }

    func dismissLanguagePicker() {
        languagePicker?.removeFromSuperview()
        languagePicker = nil
    }

    // MARK: - Clipboard (v1.3)

    /// Remembers whatever is on the pasteboard right now.
    ///
    /// Only possible with Full Access, and never from a password field — see
    /// `ClipboardStore`.
    func captureClipboard() {
        ClipboardStore.shared.invalidateCache()
        ClipboardStore.shared.captureFromPasteboard(hasFullAccess: hasFullAccess,
                                                    isSecureField: isSecureField)
    }

    func toggleClipboardPanel() {
        if clipboardPanel != nil {
            dismissClipboardPanel()
            return
        }
        presentClipboardPanel()
    }

    private func presentClipboardPanel() {
        dismissLanguagePicker()
        captureClipboard()
        let panel = ClipboardPanelView(entries: ClipboardStore.shared.entries(),
                                       theme: theme,
                                       hasFullAccess: hasFullAccess,
                                       columns: PanelMetrics.clipboardColumns(tablet: screenClass.isTablet))
        let targetFrame = clipboardPanelFrame()
        panel.frame = targetFrame
        panel.onInsert = { [weak self] entry in
            guard let self else { return }
            // Inserted verbatim: the stored text is not a key cap, so the
            // shift state must not change it.
            self.textDocumentProxy.insertText(entry.text)
            self.typing.textReplacedElsewhere()
            self.syncAutoCapitalize()
            self.dismissClipboardPanel()
        }
        panel.onTogglePin = { [weak self] entry in
            ClipboardStore.shared.togglePin(id: entry.id)
            self?.reloadClipboardPanel()
        }
        panel.onDelete = { [weak self] entry in
            ClipboardStore.shared.remove(id: entry.id)
            self?.reloadClipboardPanel()
        }
        panel.onClear = { [weak self] in
            ClipboardStore.shared.clear()
            self?.reloadClipboardPanel()
        }
        panel.onDismiss = { [weak self] in
            self?.dismissClipboardPanel()
        }
        view.addSubview(panel)
        view.bringSubviewToFront(panel)
        clipboardPanel = panel
        // The toolbar's clipboard key stays pressed while the panel is open.
        keyboardView?.setActiveKey(.clipboard)
        keyboardView?.setKeyRowsHidden(true)

        // The panel fades in under the toolbar (it must not slide over it).
        panel.alpha = 0
        UIView.animate(withDuration: 0.15, delay: 0, options: [.curveEaseOut]) {
            panel.alpha = 1
        }
    }

    private func reloadClipboardPanel() {
        clipboardPanel?.reload(entries: ClipboardStore.shared.entries())
    }

    /// - Parameter animated: `false` when the keyboard itself is about to
    ///   disappear (`viewDidDisappear`) — there is nothing left to animate
    ///   into.
    func dismissClipboardPanel(animated: Bool = true) {
        guard let panel = clipboardPanel else { return }
        clipboardPanel = nil
        keyboardView?.setActiveKey(nil)
        keyboardView?.setKeyRowsHidden(false)
        guard animated else {
            panel.removeFromSuperview()
            return
        }
        UIView.animate(
            withDuration: 0.18,
            delay: 0,
            options: [.curveEaseIn],
            animations: {
                panel.alpha = 0
            },
            completion: { _ in
                panel.removeFromSuperview()
            }
        )
    }

    /// Globe long press with a single language enabled (spec §3.4).
    func presentSystemKeyboardList(from source: UIView, event: UIEvent?) {
        guard let event else {
            // Without the originating event the system cannot anchor the list.
            Log.warning("No UIEvent for the globe long press — advancing instead.")
            advanceToNextInputMode()
            return
        }
        handleInputModeList(from: source, with: event)
    }
}
