import CoreGraphics
import Foundation

/// A single horizontal row of keys.
struct KeyRow: Equatable {

    let keys: [Key]

    /// Height relative to a letter row. The toolbar is lower (`ToolbarBuilder`).
    let heightFactor: CGFloat

    /// The toolbar above the letters: touch rules differ there (no "nearest
    /// key" fallback, a reach of half the key's own width).
    let isToolbar: Bool

    init(_ keys: [Key], heightFactor: CGFloat = 1, isToolbar: Bool = false) {
        self.keys = keys
        self.heightFactor = heightFactor
        self.isToolbar = isToolbar
    }

    /// Sum of all key weights. Row widths are resolved against this value, so
    /// rows with different totals (a symbol row with its framing keys has 11
    /// units, a letter row 10) keep the proportions of LAYOUT_SPEC.md section 2.
    var totalWeight: CGFloat {
        keys.reduce(CGFloat.zero) { $0 + $1.weight }
    }

    var isEmpty: Bool { keys.isEmpty }
}
