import UIKit

/// The "press `?123`, slide onto a symbol, lift" gesture (LAYOUT_SPEC.md §3.5).
extension KeyboardView {

    /// The finger travels at least this far before the symbol page opens, so a
    /// sloppy tap that drifts a little stays a tap.
    private var peekMinTravel: CGFloat { rowHeight * 0.5 }

    func handlePeekMove(at location: CGPoint) {
        if peek.isPeeking {
            highlightPeekTarget(at: location)
            return
        }
        let travelled = hypot(location.x - touchStartLocation.x, location.y - touchStartLocation.y)
        let overOtherKey = button(at: location).map { $0 !== activeButton } ?? false
        guard peek.onMove(travelled: travelled, minTravel: peekMinTravel, overOtherKey: overOtherKey) else {
            return
        }
        // The `?123` cap is about to be replaced by the symbol page's caps.
        activeButton?.setPressed(false)
        activeButton = nil
        hidePreviewBubble()
        delegate?.keyboardView(self, didTrigger: .switchLayer(.symbols1))
        // The new caps need frames before the finger can be hit-tested against them.
        layoutIfNeeded()
        highlightPeekTarget(at: location)
    }

    private func highlightPeekTarget(at location: CGPoint) {
        let target = button(at: location)
        guard target !== activeButton else { return }
        activeButton?.setPressed(false)
        activeButton = target
        delegate?.keyboardViewDidRequestFeedback(self)
        if let target, isSymbolKey(target) {
            target.setPressed(true)
            showPreviewBubble(for: target)
        } else {
            hidePreviewBubble()
        }
    }

    /// Lifted during a slide: type the symbol under the finger, then back to letters.
    func finishPeek() {
        let target = button(at: lastLocation)
        let overSymbol = target.map(isSymbolKey) ?? false
        let release = peek.onRelease(overSymbol: overSymbol)
        if release == .typeAndReturn, let output = target?.key.output {
            delegate?.keyboardView(self, didTrigger: .insert(output))
        }
        delegate?.keyboardView(self, didTrigger: .switchLayer(.letters))
        resetTouchState()
    }

    private func isSymbolKey(_ button: KeyButton) -> Bool {
        button.key.kind == .period || button.key.kind == .letter
    }
}
