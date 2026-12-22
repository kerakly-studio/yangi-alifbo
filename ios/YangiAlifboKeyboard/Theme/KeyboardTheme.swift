import UIKit

/// Colour palette of the keyboard (spec 4).
///
/// Resolved eagerly into concrete `UIColor` values rather than using dynamic
/// colours, because the `theme_mode` preference can override the system
/// appearance — a dynamic colour would ignore that override.
struct KeyboardTheme: Equatable {

    let background: UIColor
    /// Normal letter cap.
    let keyBackground: UIColor
    /// Shift / backspace / globe / space / `?123`.
    let specialKeyBackground: UIColor
    /// Return key.
    let accent: UIColor
    let text: UIColor
    /// Text on the accent-coloured return key.
    let accentText: UIColor
    /// Row-1 number hints and the space-bar label.
    let secondaryText: UIColor
    let popupBackground: UIColor
    let popupSelection: UIColor
    let shadow: UIColor
    let isDark: Bool

    // MARK: - Spec palettes

    static let light = KeyboardTheme(
        background: .hex(0xD5D8DF),
        keyBackground: .hex(0xFFFFFF),
        specialKeyBackground: .hex(0xD8DCE4),
        accent: .hex(0x2E6BE6),
        text: .hex(0x1B1B1F),
        accentText: .hex(0xFFFFFF),
        secondaryText: UIColor.hex(0x1B1B1F).withAlphaComponent(0.55),
        popupBackground: .hex(0xE6E6E6),
        popupSelection: .hex(0x2E6BE6),
        shadow: UIColor.black.withAlphaComponent(0.20),
        isDark: false
    )

    static let dark = KeyboardTheme(
        background: .hex(0x1B1C1F),
        keyBackground: .hex(0x2C2F34),
        specialKeyBackground: .hex(0x3A3E45),
        accent: .hex(0x4C8DFF),
        text: .hex(0xF2F2F7),
        accentText: .hex(0x0B0B0D),
        secondaryText: UIColor.hex(0xF2F2F7).withAlphaComponent(0.55),
        popupBackground: .hex(0x272A2E),
        popupSelection: .hex(0x4C8DFF),
        shadow: UIColor.black.withAlphaComponent(0.60),
        isDark: true
    )

    // MARK: - System-like palettes (theme mode)

    /// The keyboard should look like it belongs to the system one: no painted
    /// rectangle of its own, so the `UIInputView` backdrop (the same material the
    /// system keyboard sits on, bottom strip included) shows through, with keys that
    /// follow the system's look.
    static let systemLight = KeyboardTheme(
        background: .clear,
        keyBackground: .white,
        specialKeyBackground: .hex(0xADB3BC),
        accent: .hex(0x2E6BE6),
        text: .black,
        accentText: .white,
        secondaryText: UIColor.black.withAlphaComponent(0.5),
        popupBackground: .hex(0xE6E6E6),
        popupSelection: .hex(0x2E6BE6),
        shadow: UIColor.black.withAlphaComponent(0.30),
        isDark: false
    )

    static let systemDark = KeyboardTheme(
        background: .clear,
        keyBackground: UIColor.white.withAlphaComponent(0.30),
        specialKeyBackground: UIColor.white.withAlphaComponent(0.17),
        accent: .hex(0x4C8DFF),
        text: .white,
        accentText: .hex(0x0B0B0D),
        secondaryText: UIColor.white.withAlphaComponent(0.55),
        popupBackground: .hex(0x54565A),
        popupSelection: .hex(0x4C8DFF),
        shadow: UIColor.black.withAlphaComponent(0.50),
        isDark: true
    )

    static func system(isDark: Bool) -> KeyboardTheme {
        isDark ? .systemDark : .systemLight
    }

    /// Spec 3.9 + 5 — follow the system unless the user forced a mode.
    static func resolve(mode: ThemeMode, style: UIUserInterfaceStyle) -> KeyboardTheme {
        switch mode {
        case .light:
            return .light
        case .dark:
            return .dark
        case .system:
            return style == .dark ? .dark : .light
        }
    }

    /// Every key has the same colour (like the iPhone's); a pressed key is a little
    /// darker. Only an action return key (Go / Search / Send / Done) is accent.
    func background(for key: Key, isPressed: Bool) -> UIColor {
        if key.kind == .enter && key.accent {
            return isPressed ? accent.withAlphaComponent(0.75) : accent
        }
        return isPressed ? specialKeyBackground : keyBackground
    }

    func foreground(for key: Key) -> UIColor {
        key.kind == .enter && key.accent ? accentText : text
    }
}

extension UIColor {
    /// `0xRRGGBB` convenience initialiser — the spec gives hex values.
    static func hex(_ value: UInt32) -> UIColor {
        UIColor(
            red: CGFloat((value & 0xFF0000) >> 16) / 255,
            green: CGFloat((value & 0x00FF00) >> 8) / 255,
            blue: CGFloat(value & 0x0000FF) / 255,
            alpha: 1
        )
    }
}
