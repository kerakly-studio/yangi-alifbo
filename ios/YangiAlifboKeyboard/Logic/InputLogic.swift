import Foundation

/// Pure input state machine: shift / caps lock, auto-capitalisation and the
/// accelerating backspace repeat (spec 3.1 and 3.2).
///
/// Deliberately free of UIKit so it can be unit tested on its own; the
/// controller owns every `UITextDocumentProxy` call.
final class InputLogic {

    // MARK: - Observable state

    private(set) var shift: ShiftState = .off
    private(set) var layer: LayerState = .letters

    /// Fired whenever `shift` or `layer` changed and the caps have to be
    /// redrawn.
    var onStateChange: (() -> Void)?

    /// Fired when the visible page changes (old, new).
    var onLayerChanged: ((LayerState, LayerState) -> Void)?

    /// Fired by the backspace repeat timer.
    var onBackspaceRepeat: (() -> Void)?

    /// `true` while the user keeps the backspace key pressed.
    private(set) var isRepeatingBackspace = false

    /// The one-shot shift was pressed by hand, not set by auto-capitalisation: only then do the two-symbol keys of
    /// an iPad type their upper symbol (a sentence start must not turn `1` into `!`).
    private(set) var shiftByHand = false

    /// The upper symbol of two-symbol keys is typed now.
    var upperSymbols: Bool { shift == .shifted && shiftByHand }

    private var lastShiftTap: TimeInterval?
    private var backspaceDelayTimer: Timer?
    private var backspaceRepeatTimer: Timer?

    deinit {
        stopBackspaceRepeat()
    }

    // MARK: - Shift (spec 3.1)

    /// One tap on the shift cap.
    ///
    /// * `off` → `shifted`
    /// * `shifted` → `off`
    /// * two taps inside `Metrics.Timing.doubleTapWindow` → `capsLocked`
    /// * any tap while `capsLocked` → `off`
    func handleShiftTap(at time: TimeInterval = Date().timeIntervalSinceReferenceDate) {
        defer { onStateChange?() }
        if shift == .capsLocked {
            shift = .off
            lastShiftTap = nil
            shiftByHand = false
            return
        }
        if let last = lastShiftTap, time - last <= Metrics.Timing.doubleTapWindow {
            shift = .capsLocked
            lastShiftTap = nil
            shiftByHand = false
            return
        }
        shift = shift.singleTapped
        shiftByHand = shift == .shifted
        lastShiftTap = time
    }

    /// The iPad's Caps Lock key: on, or off when it is on. Caps Lock only changes letters, never the
    /// digit or symbol of a two-symbol key.
    func handleCapsLockTap() {
        shift = shift == .capsLocked ? .off : .capsLocked
        shiftByHand = false
        lastShiftTap = nil
        onStateChange?()
    }

    /// Called after text was inserted: a one-shot shift falls back to
    /// lowercase, caps lock stays on.
    func consumeShiftAfterInsert() {
        guard shift == .shifted else { return }
        shift = .off
        shiftByHand = false
        lastShiftTap = nil
        onStateChange?()
    }

    /// Applies the auto-capitalisation decision without disturbing caps lock.
    func applyAutoCapitalize(_ shouldCapitalize: Bool) {
        guard shift != .capsLocked else { return }
        let next: ShiftState = shouldCapitalize ? .shifted : .off
        guard next != shift else { return }
        shift = next
        shiftByHand = false
        lastShiftTap = nil
        onStateChange?()
    }

    /// `true` when the text just typed ends in a letter or a digit: the cursor cannot be at the
    /// start of a sentence then, so auto-capitalisation is off without reading the document.
    static func leavesCapsOff(_ typed: String?) -> Bool {
        guard let last = typed?.last else { return false }
        return last.isLetter || last.isNumber
    }

    /// Spec 3.1 — upper-case at the start of a sentence.
    ///
    /// `nil` or empty context counts as the beginning of the text. A new line
    /// always starts a new sentence (as on the system keyboard), also with
    /// spaces or tabs after it. Otherwise a sentence terminator followed by at
    /// least one space starts one.
    static func shouldAutoCapitalize(after context: String?) -> Bool {
        guard let context, !context.isEmpty else { return true }
        var sawWhitespace = false
        for character in context.reversed() {
            // Checked first: a newline is whitespace too.
            if character.isNewline { return true }
            if character.isWhitespace {
                sawWhitespace = true
                continue
            }
            if character == "." || character == "!" || character == "?" {
                return sawWhitespace
            }
            return false
        }
        // Whitespace only — still the beginning of a sentence.
        return true
    }

    // MARK: - Layers (spec 3.5)

    /// After a symbol was typed we stay on the symbol page; `ABC` returns to the
    /// letters, and so does the space bar once a symbol was typed
    /// (`SymbolPageMemory`).
    func setLayer(_ newValue: LayerState) {
        guard layer != newValue else { return }
        let old = layer
        layer = newValue
        onLayerChanged?(old, newValue)
        onStateChange?()
    }

    // MARK: - Backspace repeat (spec 3.2)

    /// Starts the 500 ms delay; afterwards `onBackspaceRepeat` fires every
    /// 50 ms until `stopBackspaceRepeat()`.
    func startBackspaceRepeat() {
        stopBackspaceRepeat()
        isRepeatingBackspace = true
        let timer = Timer(timeInterval: Metrics.Timing.backspaceInitialDelay,
                          repeats: false) { [weak self] _ in
            self?.beginRepeatingPhase()
        }
        RunLoop.main.add(timer, forMode: .common)
        backspaceDelayTimer = timer
    }

    func stopBackspaceRepeat() {
        isRepeatingBackspace = false
        backspaceDelayTimer?.invalidate()
        backspaceDelayTimer = nil
        backspaceRepeatTimer?.invalidate()
        backspaceRepeatTimer = nil
    }

    private func beginRepeatingPhase() {
        backspaceDelayTimer = nil
        guard isRepeatingBackspace else { return }
        let timer = Timer(timeInterval: Metrics.Timing.backspaceRepeatInterval,
                          repeats: true) { [weak self] _ in
            guard let self, self.isRepeatingBackspace else { return }
            self.onBackspaceRepeat?()
        }
        RunLoop.main.add(timer, forMode: .common)
        backspaceRepeatTimer = timer
    }
}
