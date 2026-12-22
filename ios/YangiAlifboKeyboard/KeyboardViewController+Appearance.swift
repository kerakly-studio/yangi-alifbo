import UIKit

/// Palette resolution: light, dark or system (spec §3.9).
extension KeyboardViewController {

    func applyTheme() {
        theme = resolvedTheme()
#if VOICE
        voiceIntro?.apply(theme: theme)
#endif
        // The backdrop of the input view follows the interface style, so a forced
        // light or dark palette has to force the backdrop too.
        switch preferences.themeMode {
        case .light:
            view.overrideUserInterfaceStyle = .light
        case .dark:
            view.overrideUserInterfaceStyle = .dark
        case .system:
            view.overrideUserInterfaceStyle = .unspecified
        }
    }

    /// `theme_mode` decides the palette.
    func resolvedTheme() -> KeyboardTheme {
        baseTheme()
    }

    /// The system-like palette, light or
    /// dark by `theme_mode`, the host field's `keyboardAppearance` and the
    /// current interface style.
    func baseTheme() -> KeyboardTheme {
        if preferences.themeMode == .system,
           textDocumentProxy.keyboardAppearance == UIKeyboardAppearance.dark {
            return .systemDark
        }
        return .system(isDark: KeyboardTheme.resolve(mode: preferences.themeMode,
                                                     style: traitCollection.userInterfaceStyle).isDark)
    }
}
