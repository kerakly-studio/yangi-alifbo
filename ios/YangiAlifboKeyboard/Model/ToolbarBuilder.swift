import CoreGraphics
import Foundation

/// Builds the toolbar: the low strip above the keys, identical on every layer and
/// language so the keyboard never changes shape under the thumb (mirrors
/// `ToolbarBuilder.kt`).
///
/// Three slots, left to right: the emoji key, a centre group kept on the
/// screen's middle, and the clipboard key. The centre is where word suggestions
/// will appear later; today it holds the letters a layout moves up here, or stays
/// empty.
enum ToolbarBuilder {


    /// Same width budget as the 10-unit letter rows.
    private static let rowWeight: CGFloat = 10
    private static let iconWeight: CGFloat = 1.5

    static func emojiKey() -> Key {
        Key(label: "emoji", output: nil, weight: iconWeight, kind: .emojiPicker, flat: true)
    }

    static func clipboardKey() -> Key {
        Key(label: "clipboard", output: nil, weight: iconWeight, kind: .clipboard, flat: true)
    }

    static func build(center: [Key]) -> KeyRow {
        let centerWeight = center.reduce(CGFloat.zero) { $0 + $1.weight }
        // Gaps put the centre group on the middle of the row, whatever the slots hold.
        let leftGap = max(rowWeight / 2 - iconWeight - centerWeight / 2, 0)
        let rightGap = leftGap
        var keys: [Key] = [emojiKey()]
        if center.isEmpty {
            keys.append(.spacer(leftGap + rightGap))
        } else {
            keys.append(.spacer(leftGap))
            keys.append(contentsOf: center)
            keys.append(.spacer(rightGap))
        }
        keys.append(clipboardKey())
        return KeyRow(keys, isToolbar: true)
    }
}
