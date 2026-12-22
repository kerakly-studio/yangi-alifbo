import UIKit

/// Reads the two signals iOS allows and turns them into a `KeyboardSetupState`
/// (v1.3 status card). Public API only: no private input-mode keys, no settings URLs.
enum KeyboardStatus {

    static func current() -> KeyboardSetupState {
        KeyboardSetupState.resolve(activeLanguages: activeLanguages(),
                                   reportedFullAccess: KeyboardPrefs.shared.reportedFullAccess)
    }

    /// `true` once the keyboard looks added, with or without Full Access.
    static func looksEnabled() -> Bool {
        current() != .notEnabled
    }

    /// Every enabled input mode's language, as iOS reports it.
    static func activeLanguages() -> [String] {
        UITextInputMode.activeInputModes.compactMap { $0.primaryLanguage }
    }
}
