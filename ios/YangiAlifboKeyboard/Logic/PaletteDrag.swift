import CoreGraphics
import Foundation

/// Tracks whether a finger has travelled since a long-press palette opened and
/// decides what lifting it means (mirrors `PaletteDrag.kt`).
///
/// A still finger on an ordinary key keeps the entry that was above it when the
/// palette opened. On the toolbar's emoji key a still finger instead leaves the
/// palette open, exactly as a plain tap does; only a finger that slid picks.
struct PaletteDrag {
    private var anchor: CGPoint = .zero

    /// `true` once the finger has moved further than the threshold; stays true.
    private(set) var moved = false

    mutating func start(at point: CGPoint) {
        anchor = point
        moved = false
    }

    @discardableResult
    mutating func update(to point: CGPoint, threshold: CGFloat) -> Bool {
        if abs(point.x - anchor.x) > threshold || abs(point.y - anchor.y) > threshold {
            moved = true
        }
        return moved
    }

    enum Release: Equatable {
        /// Type the selected entry and close the palette.
        case commit
        /// Leave the palette open and wait for a tap on an entry.
        case pin
    }

    func releaseAction(pinnable: Bool) -> Release {
        pinnable && !moved ? .pin : .commit
    }
}
