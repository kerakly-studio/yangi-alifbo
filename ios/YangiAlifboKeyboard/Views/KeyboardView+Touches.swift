import UIKit

/// All gesture handling for the keyboard surface.
///
/// `KeyboardView` owns the whole touch sequence (see the class comment): a
/// finger may press a cap, slide onto a neighbour, open a long-press popup and
/// pick a variant inside it — one owner is the only way to model that.
extension KeyboardView {

    // MARK: - Touch down

    func handleTouchesBegan(_ touches: Set<UITouch>, with event: UIEvent?) {
        for touch in touches.sorted(by: { $0.timestamp < $1.timestamp }) {
            beginTouch(touch, with: event)
        }
    }

    /// One finger landed. Several fingers are tracked at once (`TouchTracker`): the first
    /// one (or, when the earlier one is done, the newest) drives the single-owner gesture
    /// logic below; fingers that land while that one is busy are plain presses.
    private func beginTouch(_ touch: UITouch, with event: UIEvent?) {
        let id = touchID(for: touch)
        let location = touch.location(in: self)
        let target = popupIsPinned ? nil : button(at: location)
        if TypingLog.isEnabled { logTouch(at: location, target: target) }
        let kind = target?.key.kind
        if popupIsPinned {
            // A pinned palette takes the next touch itself (pick an entry or close it).
            ownerID = id
            _ = tracker.began(id: id, key: nil, early: false, special: true)
            beginOwnerTouch(touch, id: id, with: event)
            return
        }
        if let owner = ownerID, ownerIsBusy {
            tracker.markSpecial(id: owner)
        }
        let outputs = tracker.began(id: id,
                                    key: target,
                                    early: kind.map { KeyboardView.commitsEarly($0) } ?? false,
                                    special: kind == .backspace || kind == .globe || kind == .language)
        run(outputs)
        if ownerID == nil, !tracker.hasSpecial || kind == .backspace || kind == .globe || kind == .language {
            ownerID = id
            beginOwnerTouch(touch, id: id, with: event)
            if activeButton == nil, popupView == nil, !pinnedTouchActive, !ignoreCurrentTouch {
                ownerID = nil   // nothing under the finger: it owns nothing
            }
        } else if let target {
            // Another finger is busy (palette, cursor drag, backspace …): a plain press.
            secondaryButtons[id] = target
            target.setPressed(true)
            delegate?.keyboardViewDidRequestFeedback(self)
            if target.key.showsPreviewBubble {
                showPreviewBubble(for: target)
            }
        }
    }

    /// `TypingLog`: where the finger landed, the key the hit test chose (with its frame) and the key whose
    /// drawn frame holds the point, when that is another one or none (a gap).
    private func logTouch(at point: CGPoint, target: KeyButton?) {
        let under = rows.joined().first { $0.frame.contains(point) }
        let frame = target?.frame ?? .zero
        let label = target.map { TypingLog.shown($0.key.output ?? $0.key.label) } ?? "nil"
        var line = "tap \(Int(point.x)),\(Int(point.y)) -> \(label) "
            + "[\(Int(frame.minX)) \(Int(frame.minY)) \(Int(frame.width))x\(Int(frame.height))]"
        if under !== target {
            line += " drawnUnder=" + (under.map { TypingLog.shown($0.key.output ?? $0.key.label) } ?? "gap")
        }
        TypingLog.write(line)
    }

    /// Plain keys are typed the moment another finger lands, so overlapping presses come
    /// out in the order they began.
    static func commitsEarly(_ kind: Key.Kind) -> Bool {
        switch kind {
        case .letter, .period, .punctuation, .shift, .space, .enter: return true
        default: return false
        }
    }

    /// The owner finger is doing something of its own, which another finger must not cut short.
    var ownerIsBusy: Bool {
        if popupView != nil || peek.isPeeking || peek.isCandidate || pinnedTouchActive
            || didMoveCursorForTouch || didDeleteWordForTouch || ignoreCurrentTouch {
            return true
        }
        switch activeButton?.key.kind {
        case .some(.backspace), .some(.globe), .some(.language), .some(.emojiPicker), .some(.clipboard), .some(.symbols):
            return true
        default:
            return false
        }
    }

    private func touchID(for touch: UITouch) -> Int {
        let key = ObjectIdentifier(touch)
        if let id = touchIDs[key] { return id }
        nextTouchID += 1
        touchIDs[key] = nextTouchID
        return nextTouchID
    }

    /// Types what the tracker released, and lets go of those fingers.
    private func run(_ outputs: [TouchTracker<KeyButton>.Output]) {
        for case .commit(let id, let button) in outputs {
            commitTap(button)
            if id == ownerID {
                ownerID = nil
                resetTouchState()
            } else if let secondary = secondaryButtons.removeValue(forKey: id) {
                secondary.setPressed(false)
                hidePreviewBubble()
            }
            detachedIDs.insert(id)
        }
    }

    /// What lifting a plain key does.
    func commitTap(_ button: KeyButton, spaceMoved: Bool = false) {
        switch button.key.kind {
        case .letter, .period, .punctuation:
            if let output = button.key.resolvedOutput(upperSymbols: upperSymbols) {
                delegate?.keyboardView(self, didTrigger: .insert(output))
            }
        case .shift:
            delegate?.keyboardView(self, didTrigger: .shift)
        case .space:
            if !spaceMoved {
                delegate?.keyboardView(self, didTrigger: .insert(" "))
            }
        case .enter:
            delegate?.keyboardView(self, didTrigger: .returnKey)
        default:
            break
        }
    }

    private func beginOwnerTouch(_ touch: UITouch, id: Int, with event: UIEvent?) {
        let location = touch.location(in: self)
        lastLocation = location

        // A pinned palette (the emoji key's) is open: a touch on it picks an entry,
        // a touch anywhere else closes it and then acts as an ordinary press.
        if let popup = popupView, popupIsPinned {
            if popup.frame.contains(location) {
                pinnedTouchActive = true
                popup.setSelected(popup.exactIndex(at: popup.convert(location, from: self)))
                return
            }
            dismissPinnedPopup()
            // Pressing the emoji key again only closes the palette.
            if button(at: location)?.key.kind == .emojiPicker {
                ignoreCurrentTouch = true
                return
            }
        }

        guard let button = button(at: location) else { return }

        resetTouchState()
        activeButton = button
        touchStartLocation = location
        flick.reset()
        flickIntent = false
        flickStart = location
        flickSymbol = screenClass.isTablet ? button.key.flickSymbol(tablet: true, upperSymbols: upperSymbols) : nil
        button.setPressed(true)
        delegate?.keyboardViewDidRequestFeedback(self)
        // Only the letter layer's `?123` can turn into a slide onto a symbol.
        peek.begin(eligible: layout.layer == .letters && button.key.kind == .symbols)

        if button.key.showsPreviewBubble {
            showPreview(for: button)
        }

        switch button.key.kind {
        case .backspace:
            delegate?.keyboardView(self, didTrigger: .backspace)
            delegate?.keyboardView(self, didTrigger: .backspaceRepeatBegan)
        case .globe, .language:
            globeEvent = event
            startGlobeTimer(for: button)
        default:
            break
        }

        if !button.key.longPress.isEmpty {
            startLongPressTimer(for: button)
        }
    }

    // MARK: - Touch move

    func handleTouchesMoved(_ touches: Set<UITouch>, with event: UIEvent?) {
        // Only the owner finger slides, drags a palette or the caret; the others are plain presses.
        guard let owner = ownerID,
              let touch = touches.first(where: { touchIDs[ObjectIdentifier($0)] == owner }) else { return }
        let location = touch.location(in: self)
        lastLocation = location
        if ignoreCurrentTouch { return }
        if pinnedTouchActive, let popup = popupView {
            popup.setSelected(popup.exactIndex(at: popup.convert(location, from: self)))
            return
        }
        if peek.isPeeking || peek.isCandidate {
            handlePeekMove(at: location)
            return
        }
        guard let button = activeButton else { return }

        // 1. A popup is open: the finger only picks a variant (spec 2).
        if let popup = popupView {
            paletteDrag.update(to: location, threshold: Metrics.Gesture.longPressSlop)
            popup.updateSelection(at: popup.convert(location, from: self))
            return
        }

        if handleFlickMove(at: location, button: button) { return }

        let dx = location.x - touchStartLocation.x
        let dy = location.y - touchStartLocation.y

        switch button.key.kind {
        case .space:
            // Spec 3.3 — slide the caret character by character.
            accumulatedCursorDelta += dx
            touchStartLocation = location
            let step = Metrics.Gesture.spaceCursorStep
            while abs(accumulatedCursorDelta) >= step {
                let offset = accumulatedCursorDelta > 0 ? 1 : -1
                accumulatedCursorDelta -= CGFloat(offset) * step
                didMoveCursorForTouch = true
                delegate?.keyboardView(self, didTrigger: .moveCursor(offset))
            }
            cancelLongPressTimer()
            return
        case .backspace:
            // Spec 3.2 — swipe left to delete a whole word.
            if !didDeleteWordForTouch, dx <= -Metrics.Gesture.deleteWordThreshold {
                didDeleteWordForTouch = true
                delegate?.keyboardView(self, didTrigger: .backspaceRepeatEnded)
                delegate?.keyboardView(self, didTrigger: .deleteWord)
            }
            return
        default:
            break
        }

        // 2. Sliding between character keys moves the highlight with the finger.
        if abs(dx) > Metrics.Gesture.longPressSlop || abs(dy) > Metrics.Gesture.longPressSlop {
            cancelLongPressTimer()
        }
        guard let moved = self.button(at: location), moved !== button else { return }
        guard moved.key.kind == .letter || moved.key.kind == .period else { return }
        guard button.key.kind == .letter || button.key.kind == .period else { return }
        guard KeyboardView.slidesOnto(moved.frame, at: location, travel: hypot(dx, dy)) else { return }
        TypingLog.write("slide \(TypingLog.shown(button.key.output ?? button.key.label)) -> "
                        + "\(TypingLog.shown(moved.key.output ?? moved.key.label)) at \(Int(location.x)),\(Int(location.y))")
        button.setPressed(false)
        moved.setPressed(true)
        activeButton = moved
        if let owner = ownerID {
            tracker.moved(id: owner, to: moved, early: KeyboardView.commitsEarly(moved.key.kind))
        }
        touchStartLocation = location
        // A new key under the finger: its own flick starts here.
        button.setFlickProgress(0)
        flick.reset()
        flickIntent = false
        flickStart = location
        flickSymbol = screenClass.isTablet ? moved.key.flickSymbol(tablet: true, upperSymbols: upperSymbols) : nil
        if moved.key.showsPreviewBubble {
            showPreview(for: moved)
        } else {
            hidePreview()
        }
        if !moved.key.longPress.isEmpty {
            startLongPressTimer(for: moved)
        }
    }

    /// True when a finger that has travelled `travel` points to `point` really slid onto the key drawn at `frame`.
    static func slidesOnto(_ frame: CGRect, at point: CGPoint, travel: CGFloat) -> Bool {
        travel >= Metrics.Gesture.slideSwitchDistance && frame.contains(point)
    }

    /// A drag straight down on a key with a flick symbol arms the flick: the symbol shows in the preview and is
    /// typed on release. While it is armed the finger does not slide onto the key below. Returns true when the
    /// move belongs to the flick and the other gestures must not see it.
    private func handleFlickMove(at location: CGPoint, button: KeyButton) -> Bool {
        guard flickSymbol != nil else { return false }
        let wasArmed = flick.armed
        let dx = location.x - flickStart.x
        let dy = location.y - flickStart.y
        let armed = flick.update(dx: dx, dy: dy, keyHeight: button.frame.height, minAbs: TouchTuning.flickMinDistanceAbs)
        // A flick in the making cancels the key's long press, so a slow drag does not open a palette under the finger.
        let progress = FlickDetector.progress(dx: dx, dy: dy, keyHeight: button.frame.height,
                                              minAbs: TouchTuning.flickMinDistanceAbs)
        button.setFlickProgress(progress)
        let intent = progress >= TouchTuning.flickIntentFraction
        if intent && !flickIntent {
            flickIntent = true
            cancelLongPressTimer()
        } else if !intent && flickIntent && !armed {
            flickIntent = false
            if !button.key.longPress.isEmpty { startLongPressTimer(for: button) }
        }
        if armed && !wasArmed { cancelLongPressTimer() }
        return armed
    }

    // MARK: - Touch up

    func handleTouchesEnded(_ touches: Set<UITouch>, with event: UIEvent?) {
        for touch in touches.sorted(by: { $0.timestamp < $1.timestamp }) {
            guard let id = touchIDs.removeValue(forKey: ObjectIdentifier(touch)) else { continue }
            if id == ownerID {
                ownerID = nil
                _ = tracker.ended(id: id)
                endOwnerTouch(with: event)
            } else if detachedIDs.remove(id) != nil {
                _ = tracker.ended(id: id)
            } else if let button = secondaryButtons.removeValue(forKey: id) {
                button.setPressed(false)
                hidePreviewBubble()
                run(tracker.ended(id: id))
                detachedIDs.remove(id)
            } else {
                _ = tracker.ended(id: id)
            }
        }
    }

    private func endOwnerTouch(with event: UIEvent?) {
        if ignoreCurrentTouch {
            ignoreCurrentTouch = false
            return
        }
        if pinnedTouchActive {
            pinnedTouchActive = false
            finishPinnedTouch()
            return
        }
        if peek.isPeeking {
            finishPeek()
            return
        }
        peek = SymbolPeek()
        defer { resetTouchState() }
        guard let button = activeButton else { return }
        cancelLongPressTimer()
        cancelGlobeTimer()

        if let popup = popupView {
            switch paletteDrag.releaseAction(pinnable: button.key.isPinnedPalette) {
            case .pin:
                // Held on the emoji key without sliding: the palette stays open.
                popupIsPinned = true
                popup.clearSelection()
            case .commit:
                if let option = popup.selectedOption {
                    delegate?.keyboardView(self, didTrigger: .insert(option))
                }
            }
            return
        }

        // A flick is typed instead of the tap.
        if flick.armed, let symbol = flickSymbol {
            delegate?.keyboardView(self, didTrigger: .insert(symbol))
            return
        }

        switch button.key.kind {
        case .letter, .period, .punctuation, .shift, .space, .enter:
            commitTap(button, spaceMoved: didMoveCursorForTouch)
        case .emojiPicker:
            delegate?.keyboardView(self, didTrigger: .emoji)
        case .spacer:
            break
        case .tab:
            delegate?.keyboardView(self, didTrigger: .insert("\t"))
        case .capsLock:
            delegate?.keyboardView(self, didTrigger: .capsLock)
        case .hideKeyboard:
            delegate?.keyboardView(self, didTrigger: .dismissKeyboard)
        case .language:
            if !didOpenKeyboardList {
                delegate?.keyboardView(self, didTrigger: .nextLanguage)
            }
        case .backspace:
            delegate?.keyboardView(self, didTrigger: .backspaceRepeatEnded)
        case .clipboard:
            delegate?.keyboardView(self, didTrigger: .clipboard)
        case .symbols:
            if let raw = button.key.output, let target = LayerState(rawValue: raw) {
                delegate?.keyboardView(self, didTrigger: .switchLayer(target))
            }
        case .globe:
            // Spec §5a — with several languages enabled the globe cycles
            // through them; otherwise it behaves like the system globe.
            if !didOpenKeyboardList {
                // With a language key on the page the globe is only the system keyboard switch.
                if delegate?.keyboardViewHasMultipleLanguages(self) == true, !hasLanguageKey {
                    delegate?.keyboardView(self, didTrigger: .nextLanguage)
                } else {
                    delegate?.keyboardView(self, didTrigger: .nextKeyboard(button, event))
                }
            }
        }
    }

    func handleTouchesCancelled(_ touches: Set<UITouch>, with event: UIEvent?) {
        for touch in touches {
            guard let id = touchIDs.removeValue(forKey: ObjectIdentifier(touch)) else { continue }
            tracker.cancelled(id: id)
            detachedIDs.remove(id)
            if let button = secondaryButtons.removeValue(forKey: id) {
                button.setPressed(false)
            }
            if id == ownerID {
                ownerID = nil
                cancelOwnerTouch()
            }
        }
    }

    private func cancelOwnerTouch() {
        ignoreCurrentTouch = false
        if pinnedTouchActive {
            pinnedTouchActive = false
            dismissPinnedPopup()
        }
        if peek.cancel() {
            delegate?.keyboardView(self, didTrigger: .switchLayer(.letters))
        }
        if activeButton?.key.kind == .backspace {
            delegate?.keyboardView(self, didTrigger: .backspaceRepeatEnded)
        }
        resetTouchState()
    }

    // MARK: - Timers

    private func startLongPressTimer(for button: KeyButton) {
        cancelLongPressTimer()
        let timer = Timer(timeInterval: Metrics.Timing.longPressDelay, repeats: false) {
            [weak self, weak button] _ in
            guard let self, let button else { return }
            self.showPopup(for: button)
        }
        RunLoop.main.add(timer, forMode: .common)
        longPressTimer = timer
    }

    func cancelLongPressTimer() {
        longPressTimer?.invalidate()
        longPressTimer = nil
    }

    private func startGlobeTimer(for button: KeyButton) {
        cancelGlobeTimer()
        let timer = Timer(timeInterval: Metrics.Timing.globeLongPressDelay, repeats: false) {
            [weak self, weak button] _ in
            guard let self, let button else { return }
            self.didOpenKeyboardList = true
            // Spec §5a — long press opens our own language list; with a single
            // language there is nothing to choose, so the *system* list is
            // shown instead (spec §3.4). The iPad's language key opens the list, its globe the system one.
            if button.key.kind == .language
                || (self.delegate?.keyboardViewHasMultipleLanguages(self) == true && !self.hasLanguageKey) {
                self.delegate?.keyboardView(self, didTrigger: .languagePicker)
            } else {
                self.delegate?.keyboardView(self,
                                            didTrigger: .keyboardList(button, self.globeEvent))
            }
        }
        RunLoop.main.add(timer, forMode: .common)
        globeTimer = timer
    }

    func cancelGlobeTimer() {
        globeTimer?.invalidate()
        globeTimer = nil
    }

    // MARK: - Preview bubble & popup

    func showPreviewBubble(for button: KeyButton) { showPreview(for: button) }
    func hidePreviewBubble() { hidePreview() }

    private func showPreview(for button: KeyButton, text override: String? = nil) {
        // An iPad draws no preview bubble on a plain press, like the system keyboard: the key only darkens.
        guard !screenClass.isTablet else { return }
        let cap = KeyCapPresenter.cap(for: button.key,
                                      shift: shiftState,
                                      keyHeight: rowHeight,
                                      screen: screenClass)
        let view = previewView ?? KeyPreviewView(theme: theme)
        view.apply(theme: theme)
        view.text = override ?? (upperSymbols ? (button.key.top ?? cap.text) : cap.text)
        // The toolbar is the topmost row: nothing fits above it, so the bubble
        // goes below its key.
        view.frame = isInToolbar(button)
            ? KeyPreviewView.preferredFrame(below: button.frame, in: bounds)
            : KeyPreviewView.preferredFrame(above: button.frame, in: bounds)
        if view.superview == nil {
            addSubview(view)
        }
        bringSubviewToFront(view)
        view.isHidden = false
        previewView = view
    }

    private func isInToolbar(_ button: KeyButton) -> Bool {
        guard let first = layout.rows.first, first.isToolbar, let row = rows.first else {
            return false
        }
        return row.contains { $0 === button }
    }

    private func hidePreview() {
        previewView?.isHidden = true
    }

    /// Opens the long-press palette of `button`.
    ///
    /// - Parameter pinned: the emoji key's palette after a plain tap: it takes its
    ///   own touches, has nothing selected and stays until something is picked.
    func showPopup(for button: KeyButton, pinned: Bool = false) {
        guard !button.key.longPress.isEmpty, popupView == nil else { return }
        hidePreview()
        // A letter's own letter is part of its palette, above the finger and selected.
        let palette = LongPressPalette.of(button.key)
        let popup = KeyPopupView(options: palette.entries,
                                 key: button.key,
                                 keyFrame: button.frame,
                                 theme: theme,
                                 shift: shiftState,
                                 maxWidth: bounds.width)
        popup.frame = popup.preferredFrame(over: button.frame,
                                           in: bounds,
                                           anchorIndex: palette.anchor)
        addSubview(popup)
        bringSubviewToFront(popup)
        popupView = popup
        popupIsPinned = pinned
        if pinned {
            popup.clearSelection()
        } else {
            if button.key.longPressColumns > 0 {
                // The punctuation key's palette: a still finger types the anchor (`.`,
                // `/`, `@`), even when the palette had to move in from the screen edge
                // and the anchor is no longer exactly above the key.
                popup.setSelected(min(palette.anchor, palette.entries.count - 1))
            } else {
                popup.selectInitial(atX: lastLocation.x - popup.frame.minX)
            }
            paletteDrag.start(at: lastLocation)
        }
        delegate?.keyboardViewDidRequestFeedback(self)
    }

    private func dismissPopup() {
        popupView?.removeFromSuperview()
        popupView = nil
        popupIsPinned = false
    }

    /// Closes a pinned palette without picking anything.
    func dismissPinnedPopup() {
        guard popupIsPinned else { return }
        dismissPopup()
    }

    /// A touch that started on the pinned palette ended: pick the entry under the
    /// finger, or keep the palette open when the finger lifted between cells.
    private func finishPinnedTouch() {
        guard let popup = popupView else { return }
        let index = popup.exactIndex(at: popup.convert(lastLocation, from: self))
        guard popup.options.indices.contains(index) else {
            popup.clearSelection()
            return
        }
        let pick = popup.options[index]
        dismissPopup()
        delegate?.keyboardView(self, didTrigger: .insert(pick))
    }

    // MARK: - Clean-up

    /// Forgets every finger (the keyboard is going away).
    func resetAllTouches() {
        tracker.reset()
        touchIDs.removeAll()
        detachedIDs.removeAll()
        secondaryButtons.values.forEach { $0.setPressed(false) }
        secondaryButtons.removeAll()
        ownerID = nil
        resetTouchState()
    }

    func resetTouchState() {
        activeButton?.setFlickProgress(0)
        flick.reset()
        flickIntent = false
        flickSymbol = nil
        cancelLongPressTimer()
        cancelGlobeTimer()
        // A pinned palette outlives the touch that opened it.
        if !popupIsPinned {
            dismissPopup()
        }
        hidePreview()
        activeButton?.setPressed(false)
        activeButton = nil
        globeEvent = nil
        accumulatedCursorDelta = 0
        didDeleteWordForTouch = false
        didMoveCursorForTouch = false
        didOpenKeyboardList = false
    }
}
