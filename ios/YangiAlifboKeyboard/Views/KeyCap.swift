import UIKit

/// Everything needed to *draw* one key — the result of applying the current
/// shift state and the size class to a `Key`.
///
/// Not `Equatable`: `UIImage` has no cheap value equality, and the caps are
/// re-applied wholesale (a handful of label assignments) whenever the shift
/// state or the layer changes, so nothing ever needs to diff them.
struct KeyCap {
    let text: String?
    let icon: UIImage?
    let hint: String?
    let fontSize: CGFloat
    /// Corner hint size, scaled with the key (`KeySizing.hintFont`).
    let hintFontSize: CGFloat
    let fontWeight: UIFont.Weight
    let accessibilityLabel: String
    /// A two-symbol key of an iPad: the upper symbol drawn over `text`, and whether it is the one a tap
    /// types now (a manual Shift waits for it).
    let top: String?
    let upperSymbols: Bool

    init(text: String?, icon: UIImage?, hint: String?, fontSize: CGFloat, hintFontSize: CGFloat,
         fontWeight: UIFont.Weight, accessibilityLabel: String, top: String? = nil, upperSymbols: Bool = false) {
        self.text = text
        self.icon = icon
        self.hint = hint
        self.fontSize = fontSize
        self.hintFontSize = hintFontSize
        self.fontWeight = fontWeight
        self.accessibilityLabel = accessibilityLabel
        self.top = top
        self.upperSymbols = upperSymbols
    }
}
