import Foundation

/// `theme_mode` preference (spec 5). Raw values must stay in sync with the
/// Android implementation: `system | light | dark`.
enum ThemeMode: String, CaseIterable, Identifiable {
    case system
    case light
    case dark

    var id: String { rawValue }

    /// Localisation key for the host app's picker.
    var titleKey: String { "theme.\(rawValue)" }
}
