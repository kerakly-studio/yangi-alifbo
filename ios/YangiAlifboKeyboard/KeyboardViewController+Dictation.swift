#if VOICE
import UIKit

/// Voice typing, the keyboard's half. The recognizer lives in the host app (an extension has too little memory
/// for it). While the app's warm session runs (`VoiceMailbox`), 🎤 dictates right here: the words come back as
/// they are spoken and are written into the field, by the Android keyboard's rules. Otherwise 🎤 opens the app at
/// `yangialifbo://dictate`, which starts the session.
extension KeyboardViewController {

    private static let listening = "Tinglayapman..."
    private static let finishing = "Yakunlanmoqda..."
    /// No answer to "start" within this: the session is gone, the app is opened.
    private static let answerTimeout: TimeInterval = 1.5
    /// The app reports ten times a second while it listens.
    private static let silentAppTimeout: TimeInterval = 3
    private static let finishTimeout: TimeInterval = 8

    /// The model's language of the active layout, or nil (Russian, Karakalpak: no microphone).
    var dictationLanguage: DictationHandoff.Language? {
        DictationHandoff.language(for: preferences.activeLanguage, variant: preferences.layoutVariant)
    }

    /// 🎤 shows when the app has the model, Full Access is on (both sides talk through the App Group) and the
    /// language is one the model knows.
    func updateDictationKey() {
        guard let keyboardView else { return }
        keyboardView.offersDictation = hasFullAccess && DictationHandoff.isModelReady() && dictationLanguage != nil
        if !keyboardView.offersDictation { dismissVoiceIntro() }
        keyboardView.onDictation = { [weak self] in self?.dictationKeyTapped() }
        keyboardView.onDictationStatus = { [weak self] in self?.interruptDictation() }
    }

    private func dictationKeyTapped() {
        feedback.play()
        doubleSpace.reset()
        if let run = dictationRun {
            if !run.finishing { stopDictation() }
            return
        }
        guard let language = dictationLanguage else { return }
        guard let mailbox = VoiceMailbox.shared, mailbox.isAlive() else {
            openSession(language: language)
            return
        }
        startDictation(language: language, mailbox: mailbox)
    }

    /// No session: the app has to be opened. The first time, the keyboard says why.
    private func openSession(language: DictationHandoff.Language) {
        guard !DictationHandoff.skipsExplanation() else {
            openHostApp(DictationHandoff.url(language: language))
            return
        }
        presentVoiceIntro(language: language)
    }

    private func presentVoiceIntro(language: DictationHandoff.Language) {
        guard voiceIntro == nil, let keyboardView else { return }
        dismissLanguagePicker()
        dismissClipboardPanel(animated: false)
        dismissEmojiPanel()
        closeEmojiSearch()
        keyboardView.resetAllTouches()
        let panel = VoiceIntroPanel(theme: theme, minutes: DictationHandoff.sessionMinutes())
        panel.onStart = { [weak self] skips in
            DictationHandoff.setSkipsExplanation(skips)
            self?.dismissVoiceIntro()
            self?.openHostApp(DictationHandoff.url(language: language))
        }
        panel.onClose = { [weak self] in self?.dismissVoiceIntro() }
        panel.frame = voiceIntroFrame()
        view.addSubview(panel)
        voiceIntro = panel
        // The panel has no paint of its own (the system backdrop stays): the keys make room for it.
        keyboardView.alpha = 0
    }

    func dismissVoiceIntro() {
        guard let panel = voiceIntro else { return }
        voiceIntro = nil
        panel.removeFromSuperview()
        keyboardView?.alpha = 1
    }

    /// The keyboard's place; on an iPad the centred plate of the keys.
    func voiceIntroFrame() -> CGRect {
        guard let keyboardView else { return view.bounds }
        guard screenClass.isTablet else { return keyboardView.frame }
        let plate = keyboardView.plateRect
        return CGRect(x: keyboardView.frame.minX + plate.minX, y: keyboardView.frame.minY,
                      width: plate.width, height: keyboardView.frame.height)
    }

    private func startDictation(language: DictationHandoff.Language, mailbox: VoiceMailbox) {
        dismissClipboardPanel(animated: false)
        dismissEmojiPanel()
        closeEmojiSearch()
        typing.controller.drop()
        let run = DictationRun(mailbox: mailbox, language: language,
                               document: textDocumentProxy.documentIdentifier)
        dictationRun = run
        run.signal = DarwinSignal(VoiceMailbox.stateSignal) { [weak self] in self?.dictationReported() }
        let watchdog = Timer(timeInterval: 0.25, repeats: true) { [weak self] _ in self?.checkDictation() }
        RunLoop.main.add(watchdog, forMode: .common)
        run.watchdog = watchdog
        keyboardView?.showDictation(status: Self.listening, level: 0)
        mailbox.send(.init(id: run.id, action: .start, language: language))
        DarwinSignal.post(VoiceMailbox.commandSignal)
    }

    /// 🎤 again: what was heard is finished and written.
    private func stopDictation() {
        guard let run = dictationRun else { return }
        run.finishing = true
        run.lastReport = Date()
        keyboardView?.showDictation(status: Self.finishing, level: 0)
        send(.stop, run)
    }

    /// A key, a switch or the keyboard going away: what is in the field stays, listening stops.
    func interruptDictation() {
        guard let run = dictationRun else { return }
        run.writer.freeze(field: ProxyVoiceField(textDocumentProxy))
        send(.cancel, run)
        endDictation()
    }

    /// The caret moved or the field changed under the dictation (`textDidChange`).
    func dictationTextChanged() {
        guard let run = dictationRun else { return }
        if textDocumentProxy.documentIdentifier != run.document {
            // Another field: nothing of this dictation goes into it.
            send(.cancel, run)
            endDictation()
        } else if Date().timeIntervalSince(run.lastWrite) > 1 {
            // Not an echo of our own writing: the person tapped into the text.
            interruptDictation()
        }
    }

    private func send(_ action: VoiceMailbox.Command.Action, _ run: DictationRun) {
        run.mailbox.send(.init(id: run.id, action: action, language: run.language))
        DarwinSignal.post(VoiceMailbox.commandSignal)
    }

    private func dictationReported() {
        guard let run = dictationRun, let state = run.mailbox.state(), state.id == run.id else { return }
        guard textDocumentProxy.documentIdentifier == run.document else {
            send(.cancel, run)
            endDictation()
            return
        }
        run.answered = true
        run.lastReport = Date()
        if state.committed != run.committed || state.text != run.text {
            run.committed = state.committed
            run.text = state.text
            run.lastWrite = Date()
            run.writer.update(committed: state.committed, text: state.text, field: ProxyVoiceField(textDocumentProxy))
        }
        switch state.phase {
        case .listening:
            keyboardView?.showDictation(status: Self.listening, level: state.level)
        case .finishing:
            run.finishing = true
            keyboardView?.showDictation(status: Self.finishing, level: 0)
        case .done:
            run.writer.freeze(field: ProxyVoiceField(textDocumentProxy))
            run.mailbox.clearState()
            feedback.play()
            endDictation()
        case .failed:
            run.mailbox.clearState()
            interruptDictation()
        }
    }

    private func checkDictation() {
        guard let run = dictationRun else { return }
        if !run.answered {
            guard Date().timeIntervalSince(run.started) > Self.answerTimeout else { return }
            send(.cancel, run)
            endDictation()
            openSession(language: run.language)
        } else if Date().timeIntervalSince(run.lastReport) > (run.finishing ? Self.finishTimeout : Self.silentAppTimeout) {
            interruptDictation()
        }
    }

    private func endDictation() {
        guard let run = dictationRun else { return }
        dictationRun = nil
        run.watchdog?.invalidate()
        run.signal = nil
        keyboardView?.showDictation(status: nil, level: 0)
        // The dictated words are not typed words: no replacement, no learning for them.
        typing.textReplacedElsewhere()
        syncAutoCapitalize()
    }

    /// An extension may not call `UIApplication.shared`; the app object is still on the responder chain, and
    /// `open(_:options:completionHandler:)` is its public method. The result of each try is logged.
    private func openHostApp(_ url: URL) {
        var responder: UIResponder? = self
        while let next = responder?.next {
            responder = next
            if let application = next as? UIApplication {
                let selector = NSSelectorFromString("openURL:options:completionHandler:")
                typealias Open = @convention(c) (AnyObject, Selector, URL, [UIApplication.OpenExternalURLOptionsKey: Any], ((Bool) -> Void)?) -> Void
                if let method = class_getInstanceMethod(UIApplication.self, selector) {
                    let open = unsafeBitCast(method_getImplementation(method), to: Open.self)
                    open(application, selector, url, [:]) { opened in Log.debug("Dictation: open app -> \(opened)") }
                }
                return
            }
        }
        Log.debug("Dictation: no UIApplication on the responder chain")
    }
}

/// One dictation, from 🎤 to the last word.
final class DictationRun {
    let id = UUID().uuidString
    let mailbox: VoiceMailbox
    let language: DictationHandoff.Language
    let document: UUID
    let started = Date()
    var writer = VoiceFieldWriter()
    var committed = ""
    var text = ""
    var answered = false
    var finishing = false
    var lastReport = Date()
    var lastWrite = Date()
    var signal: DarwinSignal?
    var watchdog: Timer?

    init(mailbox: VoiceMailbox, language: DictationHandoff.Language, document: UUID) {
        self.mailbox = mailbox
        self.language = language
        self.document = document
    }
}

private final class ProxyVoiceField: VoiceField {
    private let proxy: UITextDocumentProxy
    init(_ proxy: UITextDocumentProxy) { self.proxy = proxy }
    var charBeforeCaret: Character? { proxy.documentContextBeforeInput?.last }
    func setMarked(_ text: String) {
        proxy.setMarkedText(text, selectedRange: NSRange(location: (text as NSString).length, length: 0))
    }
    func unmark() { proxy.unmarkText() }
}
#endif
