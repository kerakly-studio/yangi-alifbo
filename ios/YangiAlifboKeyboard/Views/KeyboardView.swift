import UIKit

/// The keyboard surface: builds the caps and lays them out.
///
/// **Why manual frames instead of `UIStackView`?** Rows carry fractional
/// weights (1.5 for shift / backspace / `?123` / return, 4 for the space bar)
/// and different rows have different total weights — a `uz_cyrl` row is 12
/// units wide, an `en` row 10 (LAYOUT_SPEC.md §2 and §5a). `UIStackView` can
/// only express that with a web of multiplier constraints that has to be
/// rebuilt on every layer, language or layout switch. One `layoutSubviews` pass
/// over ~50 frames is exact, cheap, and leaves every cap frame ready for the
/// hit tester, the preview bubble and the popup anchor.
///
/// The custom background is **not** drawn here: it belongs to the controller's
/// view so it can bleed under the home indicator (v1.3).
///
/// Touch handling lives in `KeyboardView+Touches.swift`.
final class KeyboardView: UIView {

    weak var delegate: KeyboardViewDelegate?

    let suggestionStrip: SuggestionStrip
    /// The same three slots over the middle of the phone's toolbar, for a result (a shortcut's text) while the
    /// strip is not there. The toolbar's letter keys stay as they are, only hidden under it; nothing is rebuilt.
    let toolbarResults: SuggestionStrip
#if VOICE
    /// The voice key (🎤) at the right end of the suggestion bar; the keyboard only asks the app to listen.
    let dictationButton = UIButton(type: .custom)
    var onDictation: (() -> Void)?
    /// A tap on "Tinglayapman...".
    var onDictationStatus: (() -> Void)?
    /// The blue disc behind the 🎤 while it listens; it grows with the voice.
    private let dictationHalo = UIView()
    private let dictationStatus = DictationStatusButton(type: .custom)
    private var dictationActive = false
    /// How far the disc may grow and still stay inside the 🎤's row (`layoutDictationStatus`).
    private var dictationMaxScale: CGFloat = 1
    /// Model ready, Full Access on and a language the model knows: set by the controller.
    var offersDictation = false {
        didSet { if offersDictation != oldValue { setNeedsLayout() } }
    }
    private static let dictationWidth: CGFloat = 44
#endif
    #if DEBUG
    /// Debug builds draw the touch zones over the keys (`TouchTuning.showsZones`).
    private let zoneOverlay = TouchZoneOverlay()
    #endif

    private(set) var layout: KeyboardLayout
    private(set) var theme: KeyboardTheme
    private(set) var shiftState: ShiftState = .off
    /// A manual Shift waits: two-symbol keys (iPad) show and type their upper symbol.
    private(set) var upperSymbols = false
    private(set) var heightSetting: KeyboardHeight

    /// Row-major key views, mirroring `layout.rows`.
    private(set) var rows: [[KeyButton]] = []

    /// Maps the hidden lower Enter of a merged pair to the visible upper one, so presses on the lower area highlight the tall button.
    private var mergedLowerToUpper: [ObjectIdentifier: KeyButton] = [:]

    /// Cap frames, rebuilt once per layout pass and reused by every touch —
    /// `touchesMoved` must not allocate.
    private var cachedFrames: [[CGRect]] = []

    /// The toolbar key whose panel is open (clipboard); drawn as pressed.
    private(set) var activeKeyKind: Key.Kind?
    private var keyRowsHidden = false
    /// Extra room above the keys while the emoji panel or search is open (`PanelMetrics.emojiLift`).
    var emojiLift: CGFloat = 0 {
        didSet { if emojiLift != oldValue { setNeedsLayout() } }
    }

    /// The emoji search strip, over the toolbar and the suggestion strip while it is open.
    private(set) var searchBar: EmojiSearchBar?

    // MARK: - Touch state (used by the touches extension)

    var activeButton: KeyButton?
    /// Every finger on the keyboard, and who drives the gesture state below.
    var tracker = TouchTracker<KeyButton>()
    var touchIDs: [ObjectIdentifier: Int] = [:]
    var nextTouchID = 0
    var ownerID: Int?
    var secondaryButtons: [Int: KeyButton] = [:]
    /// Fingers whose key was already typed (early) and whose lift must do nothing.
    var detachedIDs: Set<Int> = []
    var touchStartLocation: CGPoint = .zero
    var longPressTimer: Timer?
    var globeTimer: Timer?
    var popupView: KeyPopupView?
    /// The emoji palette stays open after its tap and takes its own touches.
    var popupIsPinned = false
    var pinnedTouchActive = false
    /// The current touch only closed a palette: nothing else may happen to it.
    var ignoreCurrentTouch = false
    var paletteDrag = PaletteDrag()
    /// A downward drag on a key of an iPad types its upper symbol (`FlickDetector`).
    var flick = FlickDetector()
    var flickSymbol: String?
    var flickIntent = false
    var flickStart: CGPoint = .zero
    var peek = SymbolPeek()
    var lastLocation: CGPoint = .zero
    var previewView: KeyPreviewView?
    var accumulatedCursorDelta: CGFloat = 0
    var didDeleteWordForTouch = false
    var didMoveCursorForTouch = false
    var didOpenKeyboardList = false
    /// Live `UIEvent` of the current globe touch — `handleInputModeList` needs
    /// the event that started the touch sequence.
    var globeEvent: UIEvent?

    // MARK: - Init

    init(layout: KeyboardLayout, theme: KeyboardTheme, height: KeyboardHeight) {
        self.layout = layout
        self.theme = theme
        self.heightSetting = height
        self.suggestionStrip = SuggestionStrip(theme: theme)
        self.toolbarResults = SuggestionStrip(theme: theme)
        self.toolbarResults.sharesEmptySlots = true
        super.init(frame: .zero)
        backgroundColor = KeyboardView.touchBackdrop(theme.background)
        // Several fingers at once: two-handed typing overlaps presses (see `TouchTracker`).
        isMultipleTouchEnabled = true
        clipsToBounds = true
        addSubview(suggestionStrip)
        addSubview(toolbarResults)
#if VOICE
        // The accent colour tells it from the system's own dictation microphone below the keyboard.
        dictationButton.setImage(UIImage(systemName: "mic.fill",
                                         withConfiguration: UIImage.SymbolConfiguration(pointSize: 17, weight: .semibold)),
                                 for: .normal)
        dictationButton.tintColor = theme.accent
        dictationButton.accessibilityLabel = "mic"
        dictationButton.isHidden = true
        dictationButton.addTarget(self, action: #selector(dictationTapped), for: .touchUpInside)
        dictationHalo.isUserInteractionEnabled = false
        dictationHalo.backgroundColor = .systemBlue
        dictationHalo.isHidden = true
        addSubview(dictationHalo)
        addSubview(dictationButton)
        dictationStatus.titleLabel?.font = .systemFont(ofSize: 16, weight: .medium)
        dictationStatus.setTitleColor(.systemBlue, for: .normal)
        dictationStatus.isHidden = true
        dictationStatus.addTarget(self, action: #selector(dictationStatusTapped), for: .touchUpInside)
        addSubview(dictationStatus)
#endif
        rebuild()
        #if DEBUG
        addSubview(zoneOverlay)
        #endif
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("init(coder:) has not been implemented")
    }

    deinit {
        longPressTimer?.invalidate()
        globeTimer?.invalidate()
    }

    /// A fully transparent surface (the system look) is not given touches by the keyboard host
    /// outside the caps: a press in a gap never reached the extension. A barely visible
    /// backdrop makes the whole surface hit-testable.
    static func touchBackdrop(_ color: UIColor) -> UIColor {
        var alpha: CGFloat = 0
        color.getRed(nil, green: nil, blue: nil, alpha: &alpha)
        return alpha < 0.01 ? UIColor(white: 0.5, alpha: 0.01) : color
    }

    // MARK: - Screen class

    /// The class the caps were last drawn for.
    private var lastScreenClass: ScreenClass = .phone

    /// The screen's short side in points: what tells an 11 inch iPad in landscape from a 13 inch one.
    var screenShortSide: CGFloat {
        let screen = window?.windowScene?.screen ?? UIScreen.main
        return min(screen.bounds.width, screen.bounds.height)
    }

    /// Phone, 11 inch class iPad (B) or 13 inch class (A): from this view's width and the screen's short side.
    var screenClass: ScreenClass {
        LargeScreen.classOf(width: bounds.width, shortest: screenShortSide)
    }

    #if DEBUG
    private let classBadge = UILabel()
    private func updateClassBadge() {
        guard TouchTuning.showsScreenClass else { return }
        if classBadge.superview == nil {
            classBadge.font = .monospacedSystemFont(ofSize: 11, weight: .semibold)
            classBadge.textColor = .systemRed
            classBadge.backgroundColor = UIColor.systemBackground.withAlphaComponent(0.7)
            classBadge.isUserInteractionEnabled = false
            addSubview(classBadge)
        }
        let name = ["phone": "PHONE", "medium": "B (medium)", "large": "A (large)"]["\(screenClass)"] ?? "?"
        classBadge.text = " \(name)  W=\(Int(bounds.width)) sw=\(Int(screenShortSide)) "
        classBadge.sizeToFit()
        classBadge.frame.origin = CGPoint(x: 4, y: bounds.height - classBadge.frame.height - 2)
        bringSubviewToFront(classBadge)
    }
    #endif

    // MARK: - Sizing

    var rowHeight: CGFloat {
        KeyboardSizing.rowHeight(for: heightSetting, traits: traitCollection, screen: screenClass)
    }

    /// The centred plate in this view's coordinates: the panels over the keys stay inside it.
    var plateRect: CGRect {
        CGRect(x: plate.left, y: 0, width: plate.right - plate.left, height: bounds.height)
    }

    /// Where the centred plate starts and ends (the whole view on a phone).
    private var plate: (left: CGFloat, right: CGFloat) {
        let width = LargeScreen.plateWidth(width: bounds.width, shortest: screenShortSide)
        let left = ((bounds.width - width) / 2).rounded()
        return (left, left + width)
    }

    /// Space above the first row: on an iPad the system's shortcut bar sits right above this view, so the keys keep the
    /// gap the system keyboard leaves under it.
    private var topInset: CGFloat {
        screenClass.isTablet ? KeySizing.tablet(screenClass).topInset : Metrics.Layout.topInset
    }

    /// `true` on landscape phones, where caps are drawn with a smaller font.
    var isCompactHeight: Bool {
        KeyboardSizing.isCompact(traits: traitCollection)
    }

    /// Distance from the view's edge to the first cap (v1.3).
    ///
    /// Rounded screens clip their corners, so the caps stay clear of the edge;
    /// their *touch* area still reaches it (`HitTester`). The safe-area inset is
    /// added on top, which keeps the keys away from the notch in landscape.
    private var leadingPadding: CGFloat {
        let base = KeyboardSizing.sidePadding(traits: traitCollection, width: bounds.width,
                                              safeInset: safeAreaInsets.left, screen: screenClass)
        // On an iPad the keys move in with the plate; the safe area only matters when the plate fills the view.
        return screenClass.isTablet ? max(base, plate.left + KeySizing.tablet(screenClass).sidePadding) : base
    }

    private var trailingPadding: CGFloat {
        let base = KeyboardSizing.sidePadding(traits: traitCollection, width: bounds.width,
                                              safeInset: safeAreaInsets.right, screen: screenClass)
        return screenClass.isTablet ? max(base, (bounds.width - plate.right) + KeySizing.tablet(screenClass).sidePadding) : base
    }

    /// Gap between keys of a row, and between rows (the iPhone keyboard's own).
    private var keyGap: CGFloat { KeyboardSizing.keyGap(traits: traitCollection, screen: screenClass) }
    var rowGap: CGFloat { KeyboardSizing.rowGap(traits: traitCollection, screen: screenClass) }
    private var toolbarGap: CGFloat { KeyboardSizing.toolbarGap(traits: traitCollection) }

    // MARK: - Content

    /// True when the keys are those of an iPad page: a language key, if any, makes the globe the system one only.
    var hasLanguageKey: Bool {
        layout.rows.contains { $0.keys.contains { $0.kind == .language } }
    }

    /// Applies a new layer / language / shift state / palette / height.
    ///
    /// Views are only recreated when the *structure* changed; a plain shift tap
    /// just re-renders the existing caps.
    func update(layout newLayout: KeyboardLayout,
                shift: ShiftState,
                upperSymbols newUpperSymbols: Bool = false,
                theme newTheme: KeyboardTheme,
                height newHeight: KeyboardHeight) {
        // `textDidChange` fires on every keystroke; skip the work when the
        // visible state did not actually change.
        guard newLayout != layout
                || shift != shiftState
                || newUpperSymbols != upperSymbols
                || newTheme != theme
                || newHeight != heightSetting else {
            return
        }
        let structureChanged = newLayout != layout
        let themeChanged = newTheme != theme
        let heightChanged = newHeight != heightSetting

        layout = newLayout
        theme = newTheme
        shiftState = shift
        upperSymbols = newUpperSymbols
        heightSetting = newHeight

        if themeChanged {
            backgroundColor = KeyboardView.touchBackdrop(newTheme.background)
            suggestionStrip.apply(theme: newTheme)
            searchBar?.apply(theme: newTheme)
            toolbarResults.apply(theme: newTheme)
#if VOICE
            dictationButton.tintColor = dictationActive ? .white : newTheme.accent
#endif
        }
        if structureChanged {
            dismissPinnedPopup()
            // No layoutIfNeeded here: this runs inside the controller's layout pass
            // (viewWillLayoutSubviews -> refreshKeyboard) and would recurse.
            UIView.performWithoutAnimation {
                rebuild()
                setNeedsLayout()
            }
        } else {
            refreshCaps()
            if heightChanged {
                // The letters follow the key height.
                refreshCaps()
                setNeedsLayout()
            }
        }
    }

    private func rebuild() {
        rows.flatMap { $0 }.forEach { $0.removeFromSuperview() }
        rows = layout.rows.map { row in
            row.keys.map { key in
                let button = KeyButton(
                    key: key,
                    theme: theme,
                    cap: KeyCapPresenter.cap(for: key,
                                             shift: shiftState,
                                             keyHeight: rowHeight,
                                             screen: screenClass,
                                             upperSymbols: upperSymbols)
                )
                button.screenClass = screenClass
                addSubview(button)
                button.isHidden = !key.isTouchable || (row.isToolbar ? searchBar != nil : keyRowsHidden)
                button.setLatched(key.kind == activeKeyKind)
                return button
            }
        }
        cachedFrames = []
        hitTester = nil
        mergedLowerToUpper = [:]
        // The new caps went on top of the results: bring them back in front.
        bringSubviewToFront(toolbarResults)
        applyToolbarResults()
#if VOICE
        bringSubviewToFront(dictationStatus)
#endif
        if let searchBar { bringSubviewToFront(searchBar) }
    }

    // MARK: - Emoji search

    /// Where the first key row starts: everything above it can hold the search strip.
    private var keyRowsTop: CGFloat { stripsHeight + emojiLift }

    /// The height of what the layout itself has above its key rows.
    var stripsHeight: CGFloat {
        var y = topInset
        let hasToolbar = layout.rows.first?.isToolbar == true
        if suggestionStrip.isActive {
            y += Metrics.Layout.suggestionStripHeight
            if !hasToolbar, !screenClass.isTablet { y += Metrics.Layout.systemStripGap }
        }
        if hasToolbar { y += KeySizing.toolbarHeight + toolbarGap }
        return y
    }

    /// Every page with a space bar can search: where nothing is above the keys (`qwerty_en` with
    /// suggestions off) a phone's keyboard grows (`emojiLift`) and an iPad's rows make room.
    var hasSearchRoom: Bool {
        guard !layout.rows.isEmpty, layout.rows.contains(where: { row in row.keys.contains { $0.kind == .space } }) else {
            return false
        }
        return true
    }

    func openSearch(_ bar: EmojiSearchBar) {
        searchBar = bar
        addSubview(bar)
        applySearchVisibility()
    }

    func closeSearch() {
        searchBar?.removeFromSuperview()
        searchBar = nil
        applySearchVisibility()
    }

    private func applySearchVisibility() {
        if layout.rows.first?.isToolbar == true, let toolbar = rows.first {
            toolbar.forEach { $0.isHidden = searchBar != nil || !$0.key.isTouchable }
        }
        applyStripVisibility()
        applyToolbarResults()
        setNeedsLayout()
    }

    private func applyStripVisibility() {
        // An iPad has no toolbar: a panel covers the strip's place too.
        suggestionStrip.isHidden = !suggestionStrip.isActive || searchBar != nil
            || (keyRowsHidden && screenClass.isTablet)
    }

    /// Shows `bar` over the middle of the toolbar in place of its letters (a shortcut's text, a calculation),
    /// or puts the letters back when it is empty. Touches only these views: no layout is rebuilt, the letter
    /// keys keep their very objects, so a finger down on one is not disturbed.
    func showToolbarResults(_ bar: SuggestionBar) {
        toolbarResults.show(bar)
        applyToolbarResults()
    }

    private func applyToolbarResults() {
        #if VOICE
        // While dictating, "Tinglayapman..." takes the letters' place.
        let dictating = dictationActive
        #else
        let dictating = false
        #endif
        let results = !toolbarResults.bar.isEmpty && !dictating && !keyRowsHidden && searchBar == nil
            && layout.rows.first?.isToolbar == true
        toolbarResults.isActive = results
        let shows = results || dictating
        guard layout.rows.first?.isToolbar == true, let toolbar = rows.first else { return }
        for button in toolbar where button.key.kind == .letter {
            button.isHidden = shows || searchBar != nil || !button.key.isTouchable
        }
    }

    private func refreshCaps() {
        for row in rows {
            for button in row {
                button.apply(cap: KeyCapPresenter.cap(for: button.key,
                                                      shift: shiftState,
                                                      keyHeight: rowHeight,
                                                      screen: screenClass,
                                                      upperSymbols: upperSymbols),
                             theme: theme)
                button.screenClass = screenClass
                button.setLatched(button.key.kind == activeKeyKind)
            }
        }
    }

    /// Gives the suggestion strip its height, or takes it away.
    func setShowsSuggestions(_ shows: Bool) {
        guard shows != suggestionStrip.isActive else { return }
        suggestionStrip.isActive = shows
        applyStripVisibility()
        setNeedsLayout()
    }

    /// Hides every row but the toolbar while a panel covers them.
    func setKeyRowsHidden(_ hidden: Bool) {
        for (index, row) in rows.enumerated() where layout.rows.indices.contains(index)
            && !layout.rows[index].isToolbar {
            row.forEach { $0.isHidden = hidden || !$0.key.isTouchable }
        }
        keyRowsHidden = hidden
        applyToolbarResults()
        applyStripVisibility()
    }

    /// Draws the toolbar key of `kind` as pressed while its panel is open.
    func setActiveKey(_ kind: Key.Kind?) {
        guard kind != activeKeyKind else { return }
        activeKeyKind = kind
        for button in rows.flatMap({ $0 }) {
            button.setLatched(button.key.kind == kind)
        }
    }

    /// Spec §4 + v1.3 — the touch area is larger than the cap, the outermost
    /// caps reach the screen edge, and a near miss still picks the closest key.
    /// The rules live in `HitTester` (pure, testable).
    func button(at point: CGPoint) -> KeyButton? {
        guard let target = hitTester?.target(at: point),
              rows.indices.contains(target.row),
              rows[target.row].indices.contains(target.index) else {
            return nil
        }
        let button = rows[target.row][target.index]
        // If a hidden lower Enter was tapped, redirect to the visible merged upper Enter.
        return mergedLowerToUpper[ObjectIdentifier(button)] ?? button
    }

    /// Rebuilt once per layout pass, reused by every touch (`touchesMoved` must not allocate).
    private(set) var hitTester: HitTester?

    private func rebuildHitTester() {
        let hitRows: [HitTester.Row] = cachedFrames.enumerated().map { index, frames in
            guard layout.rows.indices.contains(index) else { return HitTester.Row(frames: frames) }
            let row = layout.rows[index]
            // The toolbar lies hidden under the search strip.
            let covered = row.isToolbar && searchBar != nil
            return HitTester.Row(frames: frames,
                                 touchable: row.keys.map { $0.isTouchable && !covered },
                                 isToolbar: row.isToolbar)
        }
        hitTester = HitTester(rows: hitRows,
                              viewWidth: bounds.width,
                              horizontalShift: TouchTuning.horizontalShift,
                              verticalShift: TouchTuning.verticalShift,
                              centerRamp: TouchTuning.centerRamp,
                              plateLeft: plate.left,
                              plateRight: plate.right)
        #if DEBUG
        bringSubviewToFront(zoneOverlay)
        zoneOverlay.update(zones: TouchTuning.showsZones ? (hitTester?.zones ?? []) : [])
        zoneOverlay.frame = bounds
        #endif
    }

    /// The y below the toolbar, where a panel (clipboard) starts: it covers the key
    /// rows only, so the toolbar stays visible and keeps working.
    var toolbarBottom: CGFloat {
        guard layout.rows.first?.isToolbar == true, let frame = cachedFrames.first?.first else {
            // A phone page without a toolbar (`qwerty_en`): the suggestion strip stays above the panel.
            if suggestionStrip.isActive, !screenClass.isTablet {
                return topInset + Metrics.Layout.suggestionStripHeight
            }
            return Metrics.Layout.topInset
        }
        return frame.maxY + toolbarGap
    }

    // MARK: - Touch forwarding

    // The implementations live in `KeyboardView+Touches.swift`. Only these
    // thin overrides stay in the class body, because overriding an inherited
    // method from an extension is not guaranteed to be allowed.

    override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent?) {
        handleTouchesBegan(touches, with: event)
    }

    override func touchesMoved(_ touches: Set<UITouch>, with event: UIEvent?) {
        handleTouchesMoved(touches, with: event)
    }

    override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent?) {
        handleTouchesEnded(touches, with: event)
    }

    override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent?) {
        handleTouchesCancelled(touches, with: event)
    }

    // MARK: - Layout

    /// After frames are computed, finds every `mergeWithBelow` Enter pair.
    /// Same-width pairs: extends the upper button to the lower's bottom and hides the lower (tall Enter).
    /// Different-width pairs (L-shape): both buttons stay visible and independent; no frame changes.
    private func applyMergedEnterFrames() {
        for (rowIndex, row) in layout.rows.enumerated() {
            for (keyIndex, key) in row.keys.enumerated() {
                guard key.mergeWithBelow, key.kind == .enter else { continue }
                guard rows.indices.contains(rowIndex), rows[rowIndex].indices.contains(keyIndex) else { continue }
                let upperButton = rows[rowIndex][keyIndex]
                let nextRow = rowIndex + 1
                guard layout.rows.indices.contains(nextRow) else { continue }
                guard let lowerKeyIndex = layout.rows[nextRow].keys.indices.first(where: {
                    layout.rows[nextRow].keys[$0].kind == .enter && !layout.rows[nextRow].keys[$0].mergeWithBelow
                }) else { continue }
                guard rows.indices.contains(nextRow), rows[nextRow].indices.contains(lowerKeyIndex) else { continue }
                let lowerButton = rows[nextRow][lowerKeyIndex]
                let upperKey = key
                let lowerKey = layout.rows[nextRow].keys[lowerKeyIndex]
                // L-shape: widths differ — both buttons remain visible and work independently
                if abs(upperKey.weight - lowerKey.weight) > 0.01 { continue }
                // Same-width: extend upper frame down to lower's bottom; hide lower
                let newBottom = lowerButton.frame.maxY
                upperButton.frame = CGRect(x: upperButton.frame.minX,
                                          y: upperButton.frame.minY,
                                          width: upperButton.frame.width,
                                          height: newBottom - upperButton.frame.minY)
                lowerButton.isHidden = true
                mergedLowerToUpper[ObjectIdentifier(lowerButton)] = upperButton
            }
        }
    }

#if VOICE
    @objc private func dictationTapped() { onDictation?() }
    @objc private func dictationStatusTapped() { onDictationStatus?() }

    /// `status == nil`: no dictation. Otherwise the 🎤 is blue, sized by `level` (0...1), and the status stands
    /// in the middle of the bar.
    func showDictation(status: String?, level: Double) {
        let active = status != nil
        dictationStatus.setTitle(status, for: .normal)
        if active != dictationActive {
            dictationActive = active
            dictationStatus.isHidden = !active
            dictationHalo.isHidden = !active || dictationButton.isHidden
            dictationButton.tintColor = active ? .white : theme.accent
            suggestionStrip.alpha = active ? 0 : 1
            suggestionStrip.isUserInteractionEnabled = !active
            applyToolbarResults()
            setNeedsLayout()
        }
        let scale = active ? 1 + (dictationMaxScale - 1) * CGFloat(min(max(level, 0), 1)) : 1
        UIView.animate(withDuration: 0.1, delay: 0, options: [.beginFromCurrentState, .allowUserInteraction]) {
            self.dictationHalo.transform = CGAffineTransform(scaleX: scale, y: scale)
        }
    }

    private func layoutDictationStatus() {
        let button = dictationButton.frame
        let side = bounds.width - button.minX
        dictationStatus.frame = CGRect(x: side, y: button.minY,
                                       width: max(bounds.width - 2 * side, 0), height: button.height)
        // The largest disc that stays in the row and inside the view, which clips: the strip touches the top edge.
        let room = max(min(button.width, button.height, 2 * button.midY, 2 * (bounds.width - button.midX)) - 6, 0)
        let size = min((room / 1.2).rounded(.down), 36)
        dictationMaxScale = size > 0 ? room / size : 1
        // bounds and centre, not the frame: the disc may be scaled.
        dictationHalo.bounds = CGRect(x: 0, y: 0, width: size, height: size)
        dictationHalo.center = CGPoint(x: button.midX, y: button.midY)
        dictationHalo.layer.cornerRadius = size / 2
        dictationHalo.isHidden = !dictationActive || dictationButton.isHidden
        if dictationActive {
            bringSubviewToFront(dictationHalo)
            bringSubviewToFront(dictationButton)
            bringSubviewToFront(dictationStatus)
        }
    }

    /// 🎤 sits at the right end of the toolbar (the clipboard key moves one key to the left), or, in a layout with
    /// no toolbar, at the right end of the suggestion bar, which keeps its three slots in the middle. Nothing is
    /// reserved while it is not offered.
    private func layoutDictationButton(toolbarMic: CGRect?) {
        let width = KeyboardView.dictationWidth
        var frame: CGRect?
        suggestionStrip.sideReserve = 0
        if offersDictation, searchBar == nil, !keyRowsHidden {
            if let toolbarMic {
                frame = toolbarMic
            } else if layout.rows.first?.isToolbar != true, suggestionStrip.isActive {
                let s = suggestionStrip.frame
                frame = CGRect(x: s.maxX - width, y: s.maxY - Metrics.Layout.suggestionStripHeight,
                               width: width, height: Metrics.Layout.suggestionStripHeight)
                suggestionStrip.sideReserve = width
            }
        }
        dictationButton.isHidden = frame == nil
        if let frame { dictationButton.frame = frame; bringSubviewToFront(dictationButton) }
        layoutDictationStatus()
    }
#endif

    override func layoutSubviews() {
        super.layoutSubviews()
        let leading = leadingPadding
        let trailing = trailingPadding
        var y = topInset
        if suggestionStrip.isActive {
            // The strip reaches the top edge, so a touch above the words is not taken for a toolbar key.
            y += Metrics.Layout.suggestionStripHeight
            suggestionStrip.frame = CGRect(x: leading, y: 0, width: bounds.width - leading - trailing, height: y)
            // Without a toolbar of ours (`qwerty_en`) the strip stands apart from the keys, like the system's bar.
            if layout.rows.first?.isToolbar != true, !screenClass.isTablet {
                y += Metrics.Layout.systemStripGap
            }
        }
        y += emojiLift
        var unitHeight = rowHeight
        // An iPad with suggestions off has nothing above its keys: the rows give up just enough for the search,
        // and the keyboard keeps its height.
        if searchBar != nil, screenClass.isTablet, keyRowsTop < EmojiSearchBar.minHeight {
            let missing = EmojiSearchBar.minHeight - keyRowsTop
            let units = layout.keyRowUnits
            if units > 0 { unitHeight -= missing / units }
            y += missing
        }
        var frames: [[CGRect]] = []
        for (rowIndex, row) in layout.rows.enumerated() {
            guard rows.indices.contains(rowIndex) else { continue }
            let height = row.isToolbar ? KeySizing.toolbarHeight : (unitHeight * row.heightFactor).rounded()
            let buttons = rows[rowIndex]
            let spacingTotal = keyGap * CGFloat(max(row.keys.count - 1, 0))
            let usable = bounds.width - leading - trailing - spacingTotal
            let unit = row.totalWeight > 0 ? usable / row.totalWeight : 0
            var x = leading
            let lastIndex = row.keys.count - 1
            var rowFrames: [CGRect] = []
            for (keyIndex, key) in row.keys.enumerated() {
                guard buttons.indices.contains(keyIndex) else { continue }
                // The last cap takes whatever is left, so the rounding of the
                // previous widths never shows up as an uneven right margin.
                let width = keyIndex == lastIndex
                    ? bounds.width - trailing - x
                    : (unit * key.weight).rounded()
                let frame = CGRect(x: x.rounded(),
                                   y: y.rounded(),
                                   width: max(width, 0).rounded(),
                                   height: height)
                // The toolbar row is as tall as the system's predictive bar; a drawn cap in it
                // (the `ö ğ ʼ` extras) keeps the height of a key and sits in the middle, and the
                // touch zone is the whole row.
                var drawn = frame
                if row.isToolbar, !key.flat {
                    let cap = min((unitHeight * 0.8).rounded(), height)
                    drawn = frame.insetBy(dx: 0, dy: (height - cap) / 2)
                }
                buttons[keyIndex].frame = drawn
                rowFrames.append(frame)
                x += width + keyGap
            }
            frames.append(rowFrames)
            y += height + (row.isToolbar ? toolbarGap : rowGap)
        }
#if VOICE
        // The voice key takes the toolbar's last place; the clipboard key moves one place in.
        var toolbarMic: CGRect?
        if offersDictation, searchBar == nil, !keyRowsHidden, layout.rows.first?.isToolbar == true,
           var toolbar = frames.first, toolbar.count >= 2, let last = toolbar.last,
           let clipboard = rows.first?.last, rows.first?.count == toolbar.count {
            toolbarMic = last
            let moved = last.offsetBy(dx: -last.width, dy: 0)
            toolbar[toolbar.count - 1] = moved
            frames[0] = toolbar
            clipboard.frame = moved
        }
#endif
        cachedFrames = frames
        if let searchBar {
            let first = layout.rows.indices.first { !layout.rows[$0].isToolbar && $0 < frames.count }
            // The plate on an iPad, the safe area on a phone in landscape.
            let rowTop = first.flatMap { frames[$0].first?.minY } ?? keyRowsTop
            let left = screenClass.isTablet ? leading : safeAreaInsets.left
            let right = screenClass.isTablet ? trailing : safeAreaInsets.right
            searchBar.frame = CGRect(x: left, y: 0, width: max(bounds.width - left - right, 0),
                                     height: max(rowTop - 2, 0))
        }
        if let toolbar = frames.first, layout.rows.first?.isToolbar == true, let first = toolbar.first, let last = toolbar.last {
            // Between the emoji key and the clipboard key, with the same room on both sides: the middle of the bar.
            let side = max(first.maxX - leading, bounds.width - trailing - last.minX)
            toolbarResults.frame = CGRect(x: leading + side, y: first.minY,
                                          width: max(bounds.width - leading - trailing - 2 * side, 0), height: first.height)
        }
#if VOICE
        layoutDictationButton(toolbarMic: toolbarMic)
#endif
        // Apply mergeWithBelow: extend the upper Enter's frame to the lower Enter's bottom and hide the lower one.
        applyMergedEnterFrames()
        rebuildHitTester()
        if lastScreenClass != screenClass {
            // The caps' fonts follow the class (an iPad draws bigger letters): redraw them once it is known.
            lastScreenClass = screenClass
            refreshCaps()
            setNeedsLayout()
        }
        #if DEBUG
        updateClassBadge()
        #endif
    }

    override func traitCollectionDidChange(_ previous: UITraitCollection?) {
        super.traitCollectionDidChange(previous)
        if previous?.verticalSizeClass != traitCollection.verticalSizeClass {
            refreshCaps()
            setNeedsLayout()
        }
    }

    override func safeAreaInsetsDidChange() {
        super.safeAreaInsetsDidChange()
        setNeedsLayout()
    }
}

#if VOICE
/// Swallows its touches, so none of them reaches the hidden letter keys under it.
private final class DictationStatusButton: UIButton {
    override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent?) {}
    override func touchesMoved(_ touches: Set<UITouch>, with event: UIEvent?) {}
    override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent?) {
        sendActions(for: .touchUpInside)
    }
    override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent?) {}
}
#endif
