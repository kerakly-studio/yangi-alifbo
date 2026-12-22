import UIKit

/// The controller side of the keyboard view.
protocol KeyboardViewDelegate: AnyObject {

    /// A gesture produced an action (see `KeyboardAction`).
    func keyboardView(_ view: KeyboardView, didTrigger action: KeyboardAction)

    /// A key went down: play the click / haptic (spec §3.7).
    func keyboardViewDidRequestFeedback(_ view: KeyboardView)

    /// `true` when more than one language is enabled, which decides what the
    /// globe key does (spec §5a): cycle languages, or hand over to the next
    /// system keyboard.
    func keyboardViewHasMultipleLanguages(_ view: KeyboardView) -> Bool
}
