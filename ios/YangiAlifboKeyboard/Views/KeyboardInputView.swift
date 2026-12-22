import UIKit

/// The extension's root view.
///
/// Must be a `UIInputView` so the system draws it with keyboard chrome, and it
/// has to adopt `UIInputViewAudioFeedback` for `playInputClick()` to produce
/// the key click without Full Access.
final class KeyboardInputView: UIInputView, UIInputViewAudioFeedback {

    var enableInputClicksWhenVisible: Bool { true }

    override init(frame: CGRect, inputViewStyle: UIInputView.Style) {
        super.init(frame: frame, inputViewStyle: inputViewStyle)
        // Let the input host honour our own height constraint.
        allowsSelfSizing = true
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("init(coder:) has not been implemented")
    }
}
