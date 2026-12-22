import CoreGraphics
import Foundation

/// Decides whether a finger that went down on a key has flicked it: a drag mostly straight down, far enough,
/// which types the key's upper symbol (iPads only, IPAD_PLAN.md section 7). The same rule and constants as
/// `FlickDetector.kt`. It looks at the distance and the direction, never at time, and allocates nothing: it is
/// fed every move event.
///
/// Once armed it disarms again when the finger comes back up past `TouchTuning.flickReleaseDistance` or leaves
/// the cone, so a drag that overshoots and returns is a plain tap.
struct FlickDetector {

    private(set) var armed = false

    mutating func reset() {
        armed = false
    }

    /// The distance at which the flick arms.
    static func distance(keyHeight: CGFloat, minAbs: CGFloat) -> CGFloat {
        max(TouchTuning.flickMinDistance * keyHeight, minAbs)
    }

    /// How far along the flick is, 0 to 1: the drag's distance over `distance`, or 0 when the finger is not inside the
    /// cone (sideways, upwards). Drives the animation of the symbols, so it follows the finger both ways.
    static func progress(dx: CGFloat, dy: CGFloat, keyHeight: CGFloat, minAbs: CGFloat) -> CGFloat {
        guard dy > 0, abs(dx) <= TouchTuning.flickMaxSidewaysRatio * dy else { return 0 }
        return min(dy / distance(keyHeight: keyHeight, minAbs: minAbs), 1)
    }

    /// - Parameters:
    ///   - dx, dy: the finger's travel since it went down (`dy` grows downwards), in points.
    ///   - keyHeight: height of the pressed key.
    ///   - minAbs: the smallest distance that counts, whatever the key height.
    /// - Returns: whether the flick is armed after this move.
    @discardableResult
    mutating func update(dx: CGFloat, dy: CGFloat, keyHeight: CGFloat, minAbs: CGFloat) -> Bool {
        let inCone = dy > 0 && abs(dx) <= TouchTuning.flickMaxSidewaysRatio * dy
        if !armed {
            let minimum = FlickDetector.distance(keyHeight: keyHeight, minAbs: minAbs)
            if inCone && dy >= minimum { armed = true }
        } else if !inCone || dy < TouchTuning.flickReleaseDistance * keyHeight {
            armed = false
        }
        return armed
    }
}
