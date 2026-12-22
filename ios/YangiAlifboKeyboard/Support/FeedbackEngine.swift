import UIKit

/// Key-press feedback (spec 3.7).
///
/// Two independent channels, because a keyboard extension without **Full
/// Access** cannot vibrate:
///
/// * `UIImpactFeedbackGenerator` — real haptics, silently does nothing when
///   Full Access is off (it never throws, so no capability check is needed to
///   stay safe, only to decide whether a fallback is useful);
/// * `UIDevice.current.playInputClick()` — the system key click. It works
///   *without* Full Access, but only while the visible input view conforms to
///   `UIInputViewAudioFeedback` (see `KeyboardInputView`), and it honours the
///   user's global "Keyboard Clicks" switch.
///
/// So: haptics when we can, a click as the audible channel, and a click as the
/// fallback when haptics were requested but the extension has no Full Access.
final class FeedbackEngine {

    var isHapticsEnabled = true
    var isSoundEnabled = false
    /// Mirrors `UIInputViewController.hasFullAccess`.
    var hasFullAccess = false

    private lazy var impact = UIImpactFeedbackGenerator(style: .light)

    /// Warm the Taptic Engine up; cheap and removes the first-tap latency.
    func prepare() {
        guard isHapticsEnabled, hasFullAccess else { return }
        impact.prepare()
    }

    func play() {
        if isSoundEnabled {
            UIDevice.current.playInputClick()
        }
        guard isHapticsEnabled else { return }
        if hasFullAccess {
            impact.impactOccurred(intensity: 0.7)
            impact.prepare()
        } else if !isSoundEnabled {
            // No Full Access: the click is the only feedback we can produce.
            UIDevice.current.playInputClick()
        }
    }
}
