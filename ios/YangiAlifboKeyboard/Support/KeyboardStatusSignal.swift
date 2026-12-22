import Foundation

/// The keyboard -> host app counterpart of `PreferencesSignal`.
///
/// The keyboard posts it right after writing its Full Access report to the App Group
/// (`KeyboardPrefs.reportFullAccess`); the host app's status card listens and works out
/// `KeyboardSetupState` again. So switching to "Yangi alifbo" in the app's own text field
/// turns the card to "ready" at once, without leaving the app.
///
/// Like `PreferencesSignal` it carries no data, and if it never arrives nothing breaks:
/// the card also re-reads when the app comes back to the foreground.
enum KeyboardStatusSignal {

    static let name = name(forGroup: AppGroupContainer.identifier)

    static func name(forGroup identifier: String) -> String {
        AppGroupContainer.scope(of: identifier) + ".keyboardStatusChanged"
    }

    static func post() {
        CFNotificationCenterPostNotification(
            CFNotificationCenterGetDarwinNotifyCenter(),
            CFNotificationName(name as CFString),
            nil,
            nil,
            true
        )
    }
}
