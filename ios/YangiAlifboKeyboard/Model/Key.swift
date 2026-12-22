import CoreGraphics
import Foundation

/// One physical key cap.
///
/// `Key` is an immutable value type: a layout is rebuilt (cheaply, it is only a
/// handful of structs) whenever the layer, the shift state or the
/// `number_row_enabled` preference changes. Nothing mutable lives here, so the
/// same instance can be shared by the layout builder and the view layer.
struct Key: Equatable {

    /// Functional role of the key. The case names are intentionally identical
    /// to the Android implementation — see LAYOUT_SPEC.md, section 6.
    enum Kind: String, Equatable {
        case letter
        case shift
        case backspace
        case space
        case enter
        case symbols
        case globe
        /// Toolbar key that opens the emoji palette.
        case emojiPicker
        /// The clipboard panel key; lives in the toolbar.
        case clipboard
        /// The bottom row's one punctuation key: a comma (a period in URL and
        /// e-mail fields); a long press offers the other marks.
        case punctuation
        /// Punctuation and every symbol-layer character. Named `period` in the
        /// shared vocabulary; it covers `.`, `,`, `$`, `#` and friends.
        case period
        /// Empty space inside a row. It takes its `weight` of the row's width
        /// but is never drawn and never touchable.
        case spacer
        /// iPad only (IPAD_PLAN.md): Tab at the start of the first row.
        case tab
        /// iPad, one language enabled: Caps Lock at the start of the second row.
        case capsLock
        /// iPad, several languages enabled: the language switch (tap: next language, long press: the list).
        case language
        /// iPad: hides the keyboard.
        case hideKeyboard
    }

    /// Lowercase cap text. Letter caps are upper-cased for *display only* by
    /// `KeyCapPresenter`, according to the current `ShiftState`.
    let label: String

    /// Text handed to the text document proxy.
    ///
    /// `nil` for keys that have no textual output (shift, backspace, globe …).
    /// For `.symbols` keys this field carries the *target* `LayerState`
    /// raw value (`"letters"` / `"symbols1"` / `"symbols2"`), which keeps the
    /// `Kind` vocabulary identical to the Android side while still allowing
    /// three different destinations.
    let output: String?

    /// Relative width inside its row; `1.0` is one standard letter key.
    let weight: CGFloat

    let kind: Kind

    /// Small digit printed in the upper-right corner (row 1 number hints).
    let hint: String?

    /// Long-press alternatives, ordered left to right in the popup.
    let longPress: [String]

    /// The entry of `longPress` that sits right above the key when the popup
    /// opens (and is typed by a finger that never moved).
    let longPressAnchor: Int

    /// Popup columns; `0` means one plain row. A positive count lays the
    /// entries out as a bottom-aligned grid (`PaletteGrid`).
    let longPressColumns: Int

    /// Popup cell width relative to a one-unit key; `1` uses the key's own width.
    let longPressCellScale: CGFloat

    /// Drawn without a cap surface (toolbar icons); only a pressed key shows one.
    let flat: Bool

    /// The return key of Go / Search / Send / Done: the only key drawn in the accent colour.
    let accent: Bool

    /// iPad: the upper symbol of a two-symbol key (`!` over `1`). A tap types `output` (the bottom symbol);
    /// a manual Shift, and later a downward flick, type this one.
    let top: String?

    /// iPad: when true this Enter visually merges with the Enter directly below it, forming one tall key.
    /// The renderer draws a single rounded rect from this key's top to the lower Enter's bottom; the lower
    /// Enter is not drawn individually. Hit-testing is unchanged: each Enter works in its own row.
    let mergeWithBelow: Bool

    init(label: String,
         output: String?,
         weight: CGFloat = 1,
         kind: Kind = .letter,
         hint: String? = nil,
         longPress: [String] = [],
         longPressAnchor: Int = 0,
         longPressColumns: Int = 0,
         longPressCellScale: CGFloat = 1,
         flat: Bool = false,
         accent: Bool = false,
         top: String? = nil,
         mergeWithBelow: Bool = false) {
        self.label = label
        self.output = output
        self.weight = weight
        self.kind = kind
        self.hint = hint
        self.longPress = longPress
        self.longPressAnchor = longPressAnchor
        self.longPressColumns = longPressColumns
        self.longPressCellScale = longPressCellScale
        self.flat = flat
        self.accent = accent
        self.top = top
        self.mergeWithBelow = mergeWithBelow
    }

    /// A plain letter key whose output equals its label.
    static func letter(_ value: String,
                       hint: String? = nil,
                       longPress: [String] = [],
                       longPressAnchor: Int = 0) -> Key {
        Key(label: value,
            output: value,
            weight: 1,
            kind: .letter,
            hint: hint,
            longPress: longPress,
            longPressAnchor: longPressAnchor)
    }

    /// Blank space inside a row.
    static func spacer(_ weight: CGFloat) -> Key {
        Key(label: "", output: nil, weight: weight, kind: .spacer)
    }

    /// A punctuation / symbol key. Behaves like a letter but is never shifted.
    static func symbol(_ value: String,
                       weight: CGFloat = 1,
                       longPress: [String] = []) -> Key {
        Key(label: value,
            output: value,
            weight: weight,
            kind: .period,
            hint: nil,
            longPress: longPress)
    }

    /// A layer-switch key. `target` becomes the new `LayerState`.
    static func layerSwitch(label: String,
                            target: LayerState,
                            weight: CGFloat = 1.5) -> Key {
        Key(label: label,
            output: target.rawValue,
            weight: weight,
            kind: .symbols)
    }

    /// What this key types: the upper symbol of a two-symbol key while Shift waits for it, else `output`.
    func resolvedOutput(upperSymbols: Bool) -> String? {
        if upperSymbols, let top { return top }
        return output
    }

    /// What a flick (a drag straight down) on this key types, or nil when it has none. A two-symbol key flicks its
    /// other symbol: the top one, or the bottom one while Shift waits for it. On an iPad a letter key flicks its
    /// corner symbol (the medium layout). The same as `Key.flickSymbol` on Android.
    func flickSymbol(tablet: Bool, upperSymbols: Bool) -> String? {
        if let top { return upperSymbols ? output : top }
        if tablet && kind == .letter { return hint }
        return nil
    }

    /// Spec 3.8 — the preview bubble is shown for the character keys only.
    var showsPreviewBubble: Bool { kind == .letter || kind == .period }

    /// `false` for blanks: they are never hit.
    var isTouchable: Bool { kind != .spacer }

    /// Typed on release when the finger never moved (a plain tap).
    var typesOutputOnTap: Bool {
        switch kind {
        case .letter, .period, .punctuation: return true
        default: return false
        }
    }

    /// The emoji key's palette stays open after a tap.
    var isPinnedPalette: Bool { kind == .emojiPicker }
}
