import Foundation

/// How far the user has got with turning the keyboard on (host app status card).
///
/// iOS gives an app two weak signals, and this type only combines them:
/// - `UITextInputMode.activeInputModes`: the enabled input modes' languages. Ours shows up
///   as `"uz"` (iOS drops the `-Latn` of our `PrimaryLanguage`), but so does Apple's own
///   Uzbek Latin keyboard, so `"uz"` alone means only "probably added".
/// - The keyboard's own report in the App Group (`KeyboardPrefs.reportFullAccess`). It can
///   only arrive with Full Access, so `true` there is the one sign of Full Access.
///
/// `ready` needs both: a stored `true` is not cleared when the keyboard is removed later
/// (without Full Access the keyboard cannot overwrite it), so without `"uz"` in the input
/// modes the keyboard counts as not enabled whatever the report says.
enum KeyboardSetupState: Equatable {
    case notEnabled
    case addedNeedsFullAccess
    case ready

    /// The language an enabled "Yangi alifbo" reports. Exactly `"uz"`: `"uz-Cyrl"` is
    /// Apple's Cyrillic keyboard.
    static let reportedLanguage = "uz"

    static func resolve(activeLanguages: [String], reportedFullAccess: Bool?) -> KeyboardSetupState {
        guard activeLanguages.contains(reportedLanguage) else {
            return .notEnabled
        }
        return reportedFullAccess == true ? .ready : .addedNeedsFullAccess
    }
}
