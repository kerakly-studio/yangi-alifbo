import CoreGraphics
import Foundation

/// Sizes of the emoji and clipboard panels on an iPad (the same numbers as `PanelMetrics.kt`, IPAD_PLAN.md I4).
/// The panels cover the keys, so they sit in the same centred plate; a phone keeps its own numbers.
enum PanelMetrics {

    /// Emoji cell width and height in points: bigger on an iPad, where the keys are bigger too.
    static func emojiCellWidth(tablet: Bool) -> CGFloat { tablet ? 54 : 42 }
    static func emojiCellHeight(tablet: Bool) -> CGFloat { tablet ? 54 : 44 }

    /// The row of the emoji search field, at the top of the panel and of the search.
    static let emojiFieldRow: CGFloat = 44

    /// The least the panel's grid may be on a phone: a section title and two rows of emoji.
    static let emojiMinimumGrid: CGFloat = 30 + 2 * 44

    /// How much taller the keyboard gets for the emoji panel and search, one row at most: what a
    /// phone's strips above the keys lack to hold the search field, or what its grid would lack to show
    /// two rows (landscape). `keyboardHeight` is the usual one, `barHeight` the panel's bottom row.
    /// An iPad keeps its height.
    static func emojiLift(tablet: Bool, stripsHeight: CGFloat, keyboardHeight: CGFloat) -> CGFloat {
        guard !tablet else { return 0 }
        let barHeight: CGFloat = 44
        let gridLacks = emojiMinimumGrid - (keyboardHeight - emojiFieldRow - barHeight)
        return min(emojiFieldRow, max(0, emojiFieldRow - stripsHeight, gridLacks))
    }

    /// Emoji glyph size in points.
    static func emojiFont(tablet: Bool) -> CGFloat { tablet ? 32 : 28 }

    /// How many emoji fit side by side in `width` (the panel without the empty sides).
    static func emojiColumns(width: CGFloat, cellWidth: CGFloat, minimum: Int) -> Int {
        max(minimum, Int(width / cellWidth))
    }

    /// Clipboard entries side by side: long entries get a full line on a phone, two columns on an iPad.
    static func clipboardColumns(tablet: Bool) -> Int { tablet ? 2 : 1 }
}
