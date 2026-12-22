import UIKit

/// Everything the view layer can ask the controller to do.
///
/// One enum instead of a dozen delegate methods: adding a gesture later means
/// adding a case, and the compiler then points at the single `switch` that has
/// to handle it.
enum KeyboardAction {

    /// Insert literal text (letter, symbol, long-press variant, newline …).
    case insert(String)

    /// The iPad's Caps Lock key.
    case capsLock

    /// The iPad's hide-keyboard key.
    case dismissKeyboard

    /// Shift cap tapped — `InputLogic` decides shift vs. caps lock.
    case shift

    /// One single character delete.
    case backspace

    /// Finger is being held on backspace: start the accelerating repeat.
    case backspaceRepeatBegan

    /// Finger lifted / cancelled.
    case backspaceRepeatEnded

    /// Backspace swiped to the left — delete the whole word (spec 3.2).
    case deleteWord

    /// Space bar swiped — move the caret by `offset` characters (spec 3.3).
    case moveCursor(Int)

    /// Globe tapped with several languages enabled: move to the next one
    /// (spec §5a).
    case nextLanguage

    /// Globe tapped with a single language enabled: hand over to the next
    /// system keyboard. Carries the source view and the live `UIEvent`, both
    /// required by `handleInputModeList(from:with:)`.
    case nextKeyboard(UIView, UIEvent?)

    /// Globe held with several languages enabled: show our own language list
    /// (spec §5a), which also offers "another keyboard".
    case languagePicker

    /// Globe held with a single language enabled: present the *system*
    /// keyboard list, which needs the originating event.
    case keyboardList(UIView, UIEvent?)

    /// Clipboard key tapped: show the history panel (v1.3).
    case clipboard

    /// Emoji key tapped: show the emoji panel.
    case emoji

    /// `?123` / `ABC` / `#+=` — switch to the given layer.
    case switchLayer(LayerState)

    /// Return key — the controller maps it onto the host's `returnKeyType`.
    case returnKey
}
