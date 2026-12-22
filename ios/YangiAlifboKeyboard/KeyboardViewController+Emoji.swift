import UIKit

/// The emoji panel: opened by the toolbar's emoji key, over the whole keyboard with its search
/// field in the toolbar's place. Only a keyboard with no room there grows, by that one field.
extension KeyboardViewController {

    func toggleEmojiPanel() {
        typing.controller.drop()
        if emojiPanel != nil {
            dismissEmojiPanel()
            return
        }
        presentEmojiPanel()
    }

    private func presentEmojiPanel() {
        dismissLanguagePicker()
        dismissClipboardPanel(animated: false)
        let panel = EmojiPanelView(theme: theme, tablet: screenClass.isTablet)
        panel.onInsert = { [weak self] text in
            guard let self else { return }
            // Typed verbatim: shift must not change an emoji.
            self.textDocumentProxy.insertText(text)
            self.emojiGuard?.inserted(text, now: self.documentState)
            self.typing.textReplacedElsewhere()
            self.syncAutoCapitalize(after: text)
        }
        panel.onBackspace = { [weak self] in
            guard let self else { return }
            self.textDocumentProxy.deleteBackward()
            self.emojiGuard?.deletedBackward(now: self.documentState)
            self.typing.textReplacedElsewhere()
        }
        panel.onBackspaceEnded = { [weak self] in
            self?.syncAutoCapitalize()
        }
        panel.onAbc = { [weak self] in
            self?.dismissEmojiPanel()
        }
        panel.onSearch = { [weak self] in
            self?.openEmojiSearch()
        }
        panel.showsSearch = keyboardView?.hasSearchRoom ?? false
        panel.onFeedback = { [weak self] in
            self?.feedback.play()
        }
        view.addSubview(panel)
        view.bringSubviewToFront(panel)
        emojiPanel = panel
        emojiGuard = EmojiEditGuard(documentState)
        // Invisible, not removed: its height stays what the panel is measured by.
        keyboardView?.alpha = 0
        updateHeightConstraint()
        view.layoutIfNeeded()
        panel.frame = emojiPanelFrame()
        panel.setData(EmojiCatalog.shared.data)
        EmojiCatalog.shared.onReady = { [weak self] in
            self?.emojiPanel?.setData(EmojiCatalog.shared.data)
        }
        #if DEBUG
        // Footprint with the panel open (and again after the grid has laid out and drawn).
        DispatchQueue.main.async { MemoryProbe.log("emoji panel open") }
        #endif
    }

    var documentState: EmojiEditGuard.State {
        EmojiEditGuard.State(before: textDocumentProxy.documentContextBeforeInput ?? "",
                             after: textDocumentProxy.documentContextAfterInput ?? "")
    }

    /// A tap in the field, or the app changing it, means the emoji are not wanted any more.
    func closeEmojiIfChangedByOthers() {
        guard emojiPanel != nil || isSearchingEmoji else { return }
        let selected = textDocumentProxy.selectedText?.isEmpty == false
        guard emojiGuard?.isExternal(documentState, hasSelection: selected) == true else { return }
        dismissEmojiPanel()
        closeEmojiSearch()
        typing.textReplacedElsewhere()
    }

    func dismissEmojiPanel() {
        guard let panel = emojiPanel else { return }
        emojiPanel = nil
        panel.dismissPopups()
        panel.removeFromSuperview()
        keyboardView?.alpha = 1
        updateHeightConstraint()
    }
}
