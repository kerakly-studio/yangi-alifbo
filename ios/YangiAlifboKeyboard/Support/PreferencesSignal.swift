import Foundation

/// A tap on the shoulder that crosses the process boundary.
///
/// `UserDefaults.didChangeNotification` only reports changes made inside the same
/// process, so a setting changed in the host app never reaches a keyboard extension
/// that is already on screen. A Darwin notification does cross it (it carries no data,
/// which is all that is needed: the receiver re-reads the shared preferences).
///
/// The host app posts after every write; the extension's `PreferencesObserver` listens.
enum PreferencesSignal {

    /// Name of the Darwin notification. Darwin names are global to the device, so it
    /// follows the App Group id: two installs with different prefixes do not wake each other.
    static let name = name(forGroup: AppGroupContainer.identifier)

    static func name(forGroup identifier: String) -> String {
        AppGroupContainer.scope(of: identifier) + ".preferences-changed"
    }

    /// Tells every running keyboard extension that the shared preferences changed.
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
