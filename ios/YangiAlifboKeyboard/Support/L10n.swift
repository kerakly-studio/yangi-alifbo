import Foundation

/// Thin wrapper over `NSLocalizedString`.
///
/// Shared by both targets: each target looks the key up in its *own*
/// `Bundle.main`, which inside an app extension is the extension bundle, so
/// the keyboard reads `YangiAlifboKeyboard/Resources/*.lproj`.
enum L10n {

    static func text(_ key: String) -> String {
        NSLocalizedString(key, comment: "")
    }

    static func text(_ key: String, _ arguments: CVarArg...) -> String {
        String(format: NSLocalizedString(key, comment: ""), arguments: arguments)
    }
}
