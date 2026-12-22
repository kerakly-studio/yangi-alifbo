import UIKit

/// The keyboard extension's entry point (`NSExtensionPrincipalClass`).
///
/// Owns the text document proxy, the preference snapshot and the palette; the view
/// layer only reports `KeyboardAction`s and never touches the proxy or the file system.
///
/// Gesture handling → `KeyboardView+Touches.swift`.
/// Action handling  → `KeyboardViewController+Actions.swift`.
final class KeyboardViewController: UIInputViewController {

    let logic = InputLogic()
    /// Double-space state; reset by anything but a space.
    var doubleSpace = DoubleSpacePeriod.Tracker()
    var symbolMemory = SymbolPageMemory()
    let feedback = FeedbackEngine()
    private(set) var preferences = KeyboardPrefs.shared.snapshot()
    var theme: KeyboardTheme = .light
    private(set) var keyboardView: KeyboardView?

    /// The open language list, if any (spec §5a).
    var languagePicker: LanguagePickerView?
    /// The open clipboard panel, if any (v1.3).
    var clipboardPanel: ClipboardPanelView?
    /// The open emoji panel, if any.
    var emojiPanel: EmojiPanelView?
    /// The open emoji search, if any; see `KeyboardViewController+EmojiSearch.swift`.
    var emojiSearch: EmojiSearchSession?
    /// Watches for changes made behind our back while the panel or the search is open.
    var emojiGuard: EmojiEditGuard?
#if VOICE
    /// The dictation in progress; see `KeyboardViewController+Dictation.swift`.
    var dictationRun: DictationRun?
    /// The explanation before the app is opened for the first session.
    var voiceIntro: VoiceIntroPanel?
    /// A backspace that only stopped a dictation: holding it deletes nothing either.
    var swallowsBackspaceHold = false
#endif

    private(set) lazy var proxyEditor = ProxyEditor(controller: self)
    let wordStore = WordStore(folder: WordStore.defaultFolder)
    var isReadingWords = false
    /// Suggestions, replacement and learning; see `KeyboardViewController+Suggestions.swift`.
    private(set) lazy var typing: TypingSession = makeTypingSession()
    /// The shift state the next-word suggestions were last written in.
    private var suggestionShift: ShiftState = .off

    private let preferencesObserver = PreferencesObserver()
    /// One height for everybody: the same as the system keyboard.
    private static let fixedHeight = KeyboardHeight.normal
    private var heightConstraint: NSLayoutConstraint?
    /// Fixed height of the key area; the keys hang on the bottom edge (see `installKeyboardView`).
    private var keyboardHeightConstraint: NSLayoutConstraint?
    /// The last `needsInputModeSwitchKey` the layout was built for.
    private var lastNeedsInputModeSwitchKey: Bool?
    /// The class the layout was last built for (`LargeScreen`).
    private var lastScreenClass: ScreenClass = .phone

    /// Phone, 11 inch class iPad (B) or 13 inch class (A): from the width this keyboard is shown at and the
    /// screen's short side. A floating or narrow keyboard is a phone whatever the device.
    var screenClass: ScreenClass {
        let screen = view.window?.windowScene?.screen ?? UIScreen.main
        return LargeScreen.classOf(width: view.bounds.width,
                                   shortest: min(screen.bounds.width, screen.bounds.height))
    }

    // MARK: - Lifecycle

    override func loadView() {
        // The controller's view *is* the input view; a `UIInputView` subclass
        // gives us keyboard chrome plus `UIInputViewAudioFeedback`.
        view = KeyboardInputView(frame: .zero, inputViewStyle: .keyboard)
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        ExtensionCrashReporting.start()
        // Before anything is written: what is already there tells a new install from an update.
        KeyboardPrefs.shared.settleSuggestionsDefault(oldInstallKeys: [Self.bottomInsetKey])
        KeyboardPrefs.shared.keyboardUsed = true
        Log.debug("Keyboard loaded, full access: \(hasFullAccess)")
        logic.onStateChange = { [weak self] in
            guard let self else { return }
            self.refreshKeyboard()
            if self.logic.shift != self.suggestionShift {
                self.suggestionShift = self.logic.shift
                if !self.isSearchingEmoji { self.typing.controller.refresh() }
            }
        }
        logic.onLayerChanged = { [weak self] old, new in
            self?.symbolMemory.onLayerChanged(from: old, to: new)
        }
        logic.onBackspaceRepeat = { [weak self] in
            self?.deleteBackward()
        }
        preferencesObserver.onChange = { [weak self] in
            // A setting changed in the host app while the keyboard is on screen.
            guard let self else { return }
            self.reloadPreferences()
            // ...which includes the shortcuts: one added in the app works at once.
            AbbreviationStore.shared.reloadIfChanged()
            self.updateSuggestionOptions()
            // A changed row count changes the height the input view asks for; make
            // the system lay it out now instead of at the next presentation.
            self.view.setNeedsLayout()
            self.view.superview?.setNeedsLayout()
            self.view.layoutIfNeeded()
        }
        installKeyboardView()
        reloadPreferences(force: true)
        EmojiCatalog.shared.start()
        loadShortcuts()
    }

    override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated)
        // Never comes back into a search that was left open.
        closeEmojiSearch()
        // Tells the host app's status card whether Full Access is on (see `KeyboardSetupState`).
        KeyboardPrefs.shared.reportFullAccess(hasFullAccess)
        // ...and wakes the card at once if the app is open behind its own text field.
        KeyboardStatusSignal.post()
        preferencesObserver.start()
        // iOS 26: the height has to be set explicitly before the first frame, or the
        // keyboard is shown pushed up for a moment when switching keyboards.
        updateHeightConstraint()
        reloadPreferences(force: true)
        TypingLog.isEnabled = KeyboardPrefs.shared.typingLogEnabled
        TypingLog.write(typingLogHeader)
        syncAutoCapitalize()
        loadShortcuts()
        // A new presentation: the text in front of the caret may be anything.
        updateSuggestionOptions()
        typing.textReplacedElsewhere()
        captureClipboard()
#if VOICE
        updateDictationKey()
#endif
        #if DEBUG
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) { [weak self] in self?.runTypingBenchmark() }
        #endif
    }

    override func viewIsAppearing(_ animated: Bool) {
        super.viewIsAppearing(animated)
        updateHeightConstraint()
    }

    #if DEBUG
    /// Debug only: what one key press repeats on the main thread, timed in a loop (the host's
    /// text callbacks do not fire for the extension's own edits on the simulator, so a real
    /// press cannot show it). Logged as `TYPEPERF bench ...`.
    func runTypingBenchmark() {
        let runs = 300
        func time(_ work: () -> Void) -> Double {
            let t0 = CACurrentMediaTime()
            for _ in 0..<runs { work() }
            return (CACurrentMediaTime() - t0) / Double(runs) * 1_000_000
        }
        TypingSignpost.proxyReads = 0
        let layout = time { _ = makeLayout() }
        let reads = TypingSignpost.proxyReads / runs
        TypingSignpost.proxyReads = 0
        let sync = time { syncAutoCapitalize() }
        let syncReads = TypingSignpost.proxyReads / runs
        let refresh = time { refreshKeyboard() }
        Log.debug(String(format: "TYPEPERF bench makeLayout=%.1fus (%d proxy reads) syncAutoCapitalize=%.1fus (%d reads) refreshKeyboard=%.1fus",
                         layout, reads, sync, syncReads, refresh))
    }
    #endif

#if VOICE
    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        interruptDictation()
        dismissVoiceIntro()
    }
#endif

    override func viewDidDisappear(_ animated: Bool) {
        super.viewDidDisappear(animated)
        TypingLog.write("--- keyboard closed")
        typing.controller.drop()
        wordStore.endSession()
        wordStore.save()
        preferencesObserver.stop()
        logic.stopBackspaceRepeat()
        keyboardView?.resetAllTouches()
        keyboardView?.dismissPinnedPopup()
        dismissLanguagePicker()
        dismissClipboardPanel(animated: false)
        dismissEmojiPanel()
        closeEmojiSearch()
    }

    /// The extension's memory limit is low: the emoji grid is the one big thing, so it goes first.
    override func didReceiveMemoryWarning() {
        super.didReceiveMemoryWarning()
        dismissEmojiPanel()
        closeEmojiSearch()
        EmojiSearchCatalog.shared.release()
    }

    override func viewWillLayoutSubviews() {
        super.viewWillLayoutSubviews()
        // The system decides whether our keyboard needs its own globe; the answer
        // is only reliable here, and it can change (a hardware keyboard, rotation).
        if lastNeedsInputModeSwitchKey != needsInputModeSwitchKey {
            lastNeedsInputModeSwitchKey = needsInputModeSwitchKey
            refreshKeyboard()
        }
        // A rotation (or a floating keyboard) ends the emoji search, as on Android.
        if let search = emojiSearch, abs(search.width - view.bounds.width) > 0.5 {
            closeEmojiSearch()
        }
        // The width decides the layout family; it is only known once the view is laid out.
        if lastScreenClass != screenClass {
            lastScreenClass = screenClass
            refreshKeyboard()
        }
        languagePicker?.frame = view.bounds
        clipboardPanel?.frame = clipboardPanelFrame()
#if VOICE
        voiceIntro?.frame = voiceIntroFrame()
#endif
        updateHeightConstraint()
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        // The panel covers the whole keyboard, whose frame is only known now.
        emojiPanel?.frame = emojiPanelFrame()
    }

    /// The whole keyboard, toolbar included; on an iPad its plate.
    func emojiPanelFrame() -> CGRect {
        guard let keyboardView else { return view.bounds }
        let frame = keyboardView.frame
        guard screenClass.isTablet else { return frame }
        let plate = keyboardView.plateRect
        return CGRect(x: frame.minX + plate.minX, y: frame.minY, width: plate.width, height: frame.height)
    }

    override func viewSafeAreaInsetsDidChange() {
        super.viewSafeAreaInsetsDidChange()
        // The home-indicator strip changes the height the input view needs.
        updateHeightConstraint()
    }

    override func traitCollectionDidChange(_ previousTraitCollection: UITraitCollection?) {
        super.traitCollectionDidChange(previousTraitCollection)
        // Spec §3.9 — follow the system appearance, and resize on rotation.
        applyTheme()
        refreshKeyboard()
    }

    // MARK: - Text document callbacks

    override func textDidChange(_ textInput: UITextInput?) {
        super.textDidChange(textInput)
#if VOICE
        dictationTextChanged()
        // While words are being dictated the text is not the typing's business.
        if dictationRun != nil { return }
#endif
        closeEmojiIfChangedByOthers()
        if let search = emojiSearch {
            if search.document == textDocumentProxy.documentIdentifier {
                // Only the field's traits are looked at, never its text.
                applyTheme()
                refreshKeyboard()
                return
            }
            // Another field: the search was not meant for it.
            closeEmojiSearch()
        }
        TypingSignpost.measure("textDidChange") {
            applyTheme()
            syncAutoCapitalize()
            refreshKeyboard()
            updateSuggestionOptions()
            typing.textChanged()
        }
        // Moving from one field to another in the same web view reports the new
        // traits (URL, e-mail) only after this callback, so look once more.
        DispatchQueue.main.async { [weak self] in
            TypingSignpost.measure("asyncRefresh") {
                self?.refreshKeyboard()
                self?.updateSuggestionOptions()
            }
        }
    }

    override func selectionDidChange(_ textInput: UITextInput?) {
        super.selectionDidChange(textInput)
        closeEmojiIfChangedByOthers()
        // Cheap when nothing changed: `KeyboardView.update` compares first.
        TypingSignpost.measure("selectionDidChange") {
            refreshKeyboard()
            #if VOICE
            if dictationRun != nil { return }
            #endif
            if !isSearchingEmoji { typing.textChanged() }
        }
    }

    // MARK: - Setup

    private func installKeyboardView() {
        applyTheme()
        view.clipsToBounds = true

        // The caps stay inside the safe area; the system draws the keyboard chrome
        // behind them, home-indicator strip included.
        let keyboard = KeyboardView(layout: makeLayout(),
                                    theme: theme,
                                    height: Self.fixedHeight)
        keyboard.delegate = self
        keyboard.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(keyboard)
        // The keys hang on the bottom edge with a fixed height. While iOS shows the
        // input view taller than ours for a moment (switching keyboards), the extra
        // room is empty space above the keys instead of the keys riding up and then
        // dropping back (the "jump", worst with the smallest height setting).
        let keyboardHeight = keyboard.heightAnchor.constraint(equalToConstant: 200)
        keyboardHeightConstraint = keyboardHeight
        // Not required: while the keyboard grows for the emoji, the host resizes our view a moment later.
        let top = keyboard.topAnchor.constraint(greaterThanOrEqualTo: view.topAnchor)
        top.priority = UILayoutPriority(999)
        NSLayoutConstraint.activate([
            keyboard.leadingAnchor.constraint(equalTo: view.leadingAnchor),
            keyboard.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            keyboard.bottomAnchor.constraint(equalTo: view.safeAreaLayoutGuide.bottomAnchor),
            top,
            keyboardHeight
        ])
        keyboardView = keyboard
#if VOICE
        updateDictationKey()
#endif
        updateHeightConstraint()
    }

    /// - Parameter force: re-applies even when nothing changed (first load and
    ///   every time the keyboard comes back on screen).
    func reloadPreferences(force: Bool = false) {
        let latest = KeyboardPrefs.shared.snapshot()
        guard force || latest != preferences else { return }
        preferences = latest
        typing.controller.drop()
        feedback.isHapticsEnabled = preferences.hapticsEnabled
        feedback.isSoundEnabled = preferences.soundEnabled
        feedback.hasFullAccess = hasFullAccess
        feedback.prepare()
        applyTheme()
        clearLearnedWordsIfAsked()
        updateSuggestionStrip()
        refreshKeyboard()
        updateSuggestionOptions()
#if VOICE
        updateDictationKey()
#endif
    }

    /// The first line of each presentation in `TypingLog`: build, settings and size.
    private var typingLogHeader: String {
        let info = Bundle.main.infoDictionary
        let version = "\(info?["CFBundleShortVersionString"] as? String ?? "?") (\(info?["CFBundleVersion"] as? String ?? "?"))"
        let size = view.bounds.size
        return "--- keyboard opened v\(version) layout=\(preferences.layoutVariant.rawValue) "
            + "language=\(preferences.activeLanguage.rawValue) suggestions=\(preferences.suggestionsEnabled) "
            + "autoCorrect=\(preferences.autoCorrectEnabled) fullAccess=\(hasFullAccess) "
            + "size=\(Int(size.width))x\(Int(size.height)) keyboardType=\(textDocumentProxy.keyboardType?.rawValue ?? -1)"
    }

    // MARK: - Layout

    /// What the globe position of the bottom row holds, see `KeyboardLayout.GlobeKey`.
    private var globeKey: KeyboardLayout.GlobeKey {
        if needsInputModeSwitchKey {
            return .icon
        }
        // The system draws its own globe: ours would be a second one. With several
        // languages enabled the position still switches them, as a language code.
        return preferences.enabledLanguages.count > 1
            ? .languageCode(preferences.activeLanguage.code)
            : .hidden
    }

    /// The area under the toolbar down to the bottom of the key rows.
    func clipboardPanelFrame() -> CGRect {
        guard let keyboardView else { return view.bounds }
        let top = keyboardView.frame.minY + keyboardView.toolbarBottom
        // On an iPad the panels sit in the same centred plate as the keys.
        let plate = screenClass.isTablet ? keyboardView.plateRect : CGRect(x: 0, y: 0, width: keyboardView.frame.width, height: 0)
        return CGRect(x: keyboardView.frame.minX + plate.minX,
                      y: top,
                      width: plate.width,
                      height: max(keyboardView.frame.maxY - top, 0))
    }

    private func makeLayout() -> KeyboardLayout {
        TypingSignpost.layoutBuilds += 1
        let globe = globeKey
        let screen = screenClass
        // The code is on the key already, so the space bar does not repeat it. On an iPad the space bar carries the
        // code small in its corner, whatever the globe is.
        let spaceTitle: String
        if case .languageCode = globe, !screen.isTablet {
            spaceTitle = ""
        } else {
            spaceTitle = preferences.activeLanguage.code
        }
        // In the emoji search Return picks an emoji: it does not wear the field's "Send".
        let returnType = isSearchingEmoji ? .default : currentReturnKeyType
        return KeyboardLayout.make(language: preferences.activeLanguage,
                                   variant: preferences.layoutVariant,
                                   layer: logic.layer,
                                   // iOS has no digit row: digits are on the first row's long press.
                                   numberRow: false,
                                   returnKeyTitle: ReturnKeyTitle.title(for: returnType),
                                   returnKeyAccent: ReturnKeyTitle.isAccent(returnType),
                                   spaceTitle: spaceTitle,
                                   globeKey: globe,
                                   field: currentFieldKind,
                                   screen: screen,
                                   multiLanguage: preferences.enabledLanguages.count > 1)
    }

    func refreshKeyboard() {
        guard let keyboardView else { return }
        // The language and the screen class decide it, and both can change while the keyboard is up.
        keyboardView.setShowsSuggestions(SuggestionPolicy.showsStrip(enabled: preferences.suggestionsEnabled,
                                                                     language: preferences.activeLanguage,
                                                                     screen: screenClass))
        keyboardView.update(layout: makeLayout(),
                            shift: logic.shift,
                            upperSymbols: logic.upperSymbols,
                            theme: theme,
                            height: Self.fixedHeight)
        // A language or a field whose layout has no room for the search strip ends the search.
        if isSearchingEmoji, !keyboardView.hasSearchRoom { closeEmojiSearch() }
        updateHeightConstraint()
    }

    private static let bottomInsetKey = "last_bottom_inset"

    /// The home-indicator inset is 0 until the view is in a window, so the first height
    /// asked of the host was ~34pt too small and the host re-laid itself out a moment
    /// later (the keyboard "jumped"). Until the real value is known, use the one the
    /// last presentation measured.
    private func reliableBottomInset() -> CGFloat {
        let key = Self.bottomInsetKey
        if view.window != nil {
            let inset = view.safeAreaInsets.bottom
            // Only on change: every write posts a defaults notification, which the
            // preferences observer turns into a layout pass (-> endless loop).
            if abs(UserDefaults.standard.double(forKey: key) - Double(inset)) > 0.5 {
                UserDefaults.standard.set(Double(inset), forKey: key)
            }
            return inset
        }
        return CGFloat(UserDefaults.standard.double(forKey: key))
    }

    func updateHeightConstraint() {
        guard let keyboardView else { return }
        let inset = reliableBottomInset()
        let screen = screenClass
        let rowHeight = KeyboardSizing.rowHeight(for: Self.fixedHeight,
                                                 traits: traitCollection,
                                                 screen: screen)
        let usual = KeyboardSizing.totalHeight(
            layout: keyboardView.layout,
            rowHeight: rowHeight,
            traits: traitCollection,
            showsSuggestions: keyboardView.suggestionStrip.isActive,
            bottomInset: inset,
            screen: screen
        )
        let lift = emojiPanel != nil || isSearchingEmoji
            ? PanelMetrics.emojiLift(tablet: screen.isTablet, stripsHeight: keyboardView.stripsHeight,
                                     keyboardHeight: usual - inset)
            : 0
        keyboardView.emojiLift = lift
        let height = usual + lift
        let keysHeight = max(height - inset, 0)
        if let keyboardHeightConstraint, abs(keyboardHeightConstraint.constant - keysHeight) > 0.5 {
            keyboardHeightConstraint.constant = keysHeight
        }
        if let heightConstraint {
            if abs(heightConstraint.constant - height) > 0.5 {
                heightConstraint.constant = height
            }
            return
        }
        let constraint = view.heightAnchor.constraint(equalToConstant: height)
        // Required: at 999 the host's default-height constraint wins for the first
        // frames of a presentation (the keyboard jumps from ~444pt down to ours).
        constraint.priority = .required
        constraint.isActive = true
        heightConstraint = constraint
    }

    // MARK: - Host field traits
    //
    // `UITextInputTraits` members are optional Objective-C requirements, so
    // they may be imported as optionals. Comparing with `==` compiles in both
    // cases, unlike `if let` or `??`.

    private var currentReturnKeyType: UIReturnKeyType {
        let candidates: [UIReturnKeyType] = [
            .go, .google, .join, .next, .route, .search,
            .send, .yahoo, .done, .emergencyCall, .continue
        ]
        // One read of the host's trait, not one per candidate (every read is a round trip to
        // the host app).
        TypingSignpost.proxyReads += 1
        let current = textDocumentProxy.returnKeyType
        for candidate in candidates where current == candidate {
            return candidate
        }
        return .default
    }

    /// What the field expects: a URL or an e-mail address needs a period under
    /// the thumb instead of a comma. `==` as above, for the optional import.
    var currentFieldKind: FieldKind {
        TypingSignpost.proxyReads += 1
        let type = textDocumentProxy.keyboardType
        if type == UIKeyboardType.URL || type == UIKeyboardType.webSearch {
            return .url
        }
        if type == UIKeyboardType.emailAddress {
            return .email
        }
        return FieldKind.of(keyboardType: type ?? .default)
    }

    var capitalizesEveryCharacter: Bool {
        textDocumentProxy.autocapitalizationType == UITextAutocapitalizationType.allCharacters
    }

    var capitalizesSentences: Bool {
        textDocumentProxy.autocapitalizationType == UITextAutocapitalizationType.sentences
    }

    /// `true` while the user types into a password field — nothing copied there
    /// is ever remembered (v1.3 clipboard).
    var isSecureField: Bool {
        textDocumentProxy.isSecureTextEntry == true
    }
}
