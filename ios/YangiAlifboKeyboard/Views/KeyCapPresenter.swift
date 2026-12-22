import UIKit

/// Turns a `Key` into a drawable `KeyCap`.
///
/// Kept apart from `KeyButton` so that the popup and the preview bubble can
/// render exactly the same glyphs as the cap itself.
enum KeyCapPresenter {

    /// - Parameter keyHeight: the current key height; the fonts follow it
    ///   (`KeySizing`), so a compact keyboard draws smaller letters than a tall one.
    static func cap(for key: Key, shift: ShiftState, keyHeight: CGFloat, screen: ScreenClass = .phone,
                    upperSymbols: Bool = false) -> KeyCap {
        let letterSize = KeySizing.letterFont(keyHeight: keyHeight, screen: screen)
        let functional = KeySizing.functionalFont(keyHeight: keyHeight, screen: screen)
        let hintSize = KeySizing.hintFont(keyHeight: keyHeight, screen: screen)
        // Both symbols of a two-symbol key are drawn the same size, like the system's: smaller in the number row.
        let twoSymbolSize = key.isNumberRowKey ? KeySizing.tablet(screen).numberFont : KeySizing.tablet(screen).symbolFont
        switch key.kind {
        case .letter where key.top != nil:
            // A two-symbol key: neither Shift nor Caps Lock changes its symbols; only a manual Shift swaps which
            // of the two a tap types.
            return KeyCap(text: key.label,
                          icon: nil,
                          hint: nil,
                          fontSize: twoSymbolSize,
                          hintFontSize: hintSize,
                          fontWeight: .regular,
                          accessibilityLabel: key.label,
                          top: key.top,
                          upperSymbols: upperSymbols)
        case .punctuation where key.top != nil:
            return KeyCap(text: key.label,
                          icon: nil,
                          hint: nil,
                          fontSize: twoSymbolSize,
                          hintFontSize: hintSize,
                          fontWeight: .regular,
                          accessibilityLabel: key.label,
                          top: key.top,
                          upperSymbols: upperSymbols)
        case .tab:
            return KeyCap(text: nil, icon: symbol("arrow.right.to.line"), hint: nil,
                          fontSize: functional, hintFontSize: hintSize, fontWeight: .regular,
                          accessibilityLabel: L10n.text("key.tab"))
        case .capsLock:
            return KeyCap(text: nil,
                          icon: symbol(shift == .capsLocked ? "capslock.fill" : "capslock"),
                          hint: nil,
                          fontSize: functional, hintFontSize: hintSize, fontWeight: .regular,
                          accessibilityLabel: L10n.text("key.shift"))
        case .language:
            return KeyCap(text: key.label, icon: nil, hint: nil,
                          fontSize: functional, hintFontSize: hintSize, fontWeight: .medium,
                          accessibilityLabel: L10n.text("key.language"))
        case .hideKeyboard:
            return KeyCap(text: nil, icon: symbol("keyboard.chevron.compact.down"), hint: nil,
                          fontSize: functional, hintFontSize: hintSize, fontWeight: .regular,
                          accessibilityLabel: L10n.text("key.hideKeyboard"))
        case .letter:
            return KeyCap(text: display(key.label, shift: shift),
                          icon: nil,
                          hint: key.hint.map { display($0, shift: shift) },
                          fontSize: letterSize,
                          hintFontSize: hintSize,
                          fontWeight: .regular,
                          accessibilityLabel: display(key.label, shift: shift))
        case .spacer:
            return KeyCap(text: nil, icon: nil, hint: nil,
                          fontSize: functional,
                          hintFontSize: hintSize,
                          fontWeight: .regular, accessibilityLabel: "")
        case .emojiPicker:
            return KeyCap(text: nil,
                          icon: symbol("face.smiling"),
                          hint: nil,
                          fontSize: functional,
                          hintFontSize: hintSize,
                          fontWeight: .regular,
                          accessibilityLabel: L10n.text("key.emoji"))
        case .period, .punctuation:
            return KeyCap(text: key.label,
                          icon: nil,
                          hint: nil,
                          fontSize: letterSize,
                          hintFontSize: hintSize,
                          fontWeight: .regular,
                          accessibilityLabel: key.label)
        case .shift:
            return KeyCap(text: nil,
                          icon: symbol(shiftSymbolName(for: shift)),
                          hint: nil,
                          fontSize: functional,
                          hintFontSize: hintSize,
                          fontWeight: .regular,
                          accessibilityLabel: L10n.text("key.shift"))
        case .backspace:
            return KeyCap(text: nil,
                          icon: symbol("delete.left"),
                          hint: nil,
                          fontSize: functional,
                          hintFontSize: hintSize,
                          fontWeight: .regular,
                          accessibilityLabel: L10n.text("key.backspace"))
        case .clipboard:
            // On an iPad the system's own shortcut bar above the keyboard already has a "paste" clipboard, so the key
            // that opens the clipboard history looks like a list on a clipboard instead (a clock before iOS 17).
            return KeyCap(text: nil,
                          icon: screen.isTablet ? symbol("list.clipboard") ?? symbol("clock.arrow.circlepath")
                                                : symbol("doc.on.clipboard"),
                          hint: nil,
                          fontSize: functional,
                          hintFontSize: hintSize,
                          fontWeight: .regular,
                          accessibilityLabel: L10n.text("key.clipboard"))
        case .globe:
            // The language-code variant (`KeyboardLayout.GlobeKey.languageCode`) reuses the
            // globe's behaviour with the code as its label instead of the icon.
            if key.label != KeyboardLayout.globeLabel {
                return KeyCap(text: key.label,
                              icon: nil,
                              hint: nil,
                              fontSize: functional,
                          hintFontSize: hintSize,
                              fontWeight: .medium,
                              accessibilityLabel: L10n.text("key.language"))
            }
            return KeyCap(text: nil,
                          icon: symbol("globe"),
                          hint: nil,
                          fontSize: functional,
                          hintFontSize: hintSize,
                          fontWeight: .regular,
                          accessibilityLabel: L10n.text("key.globe"))
        case .space:
            // On an iPad the language code sits small and dim in the corner of the space bar (`hint`).
            return KeyCap(text: key.label.isEmpty ? nil : key.label,
                          icon: nil,
                          hint: key.hint,
                          fontSize: functional,
                          hintFontSize: hintSize,
                          fontWeight: .medium,
                          accessibilityLabel: L10n.text("key.space"))
        case .symbols:
            return KeyCap(text: key.label,
                          icon: nil,
                          hint: nil,
                          fontSize: functional,
                          hintFontSize: hintSize,
                          fontWeight: .medium,
                          accessibilityLabel: key.label)
        case .enter:
            let isGlyph = key.label == ReturnKeyTitle.defaultGlyph
            return KeyCap(text: isGlyph ? nil : key.label,
                          icon: isGlyph ? symbol("return") : nil,
                          hint: nil,
                          fontSize: functional,
                          hintFontSize: hintSize,
                          fontWeight: .semibold,
                          accessibilityLabel: isGlyph ? L10n.text("key.return") : key.label)
        }
    }

    /// Letter caps follow the shift state (spec 4 — "Q/q").
    static func display(_ label: String, shift: ShiftState) -> String {
        shift.isUppercase ? label.uppercased() : label
    }

    private static func shiftSymbolName(for shift: ShiftState) -> String {
        switch shift {
        case .off: return "shift"
        case .shifted: return "shift.fill"
        case .capsLocked: return "capslock.fill"
        }
    }

    private static func symbol(_ name: String) -> UIImage? {
        let configuration = UIImage.SymbolConfiguration(pointSize: 19, weight: .regular)
        let image = UIImage(systemName: name, withConfiguration: configuration)
        if image == nil {
            Log.error("SF Symbol \(name) is missing — the key will render empty.")
        }
        return image
    }
}
