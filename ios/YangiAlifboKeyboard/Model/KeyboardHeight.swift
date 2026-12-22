import CoreGraphics
import Foundation

/// `keyboard_height` preference (spec §4).
///
/// The raw values and the point sizes are identical on Android, so a user who
/// moves between platforms gets the same keyboard.
enum KeyboardHeight: String, CaseIterable, Identifiable {
    case compact
    case normal
    case tall
    case xtall

    var id: String { rawValue }

    /// Share of the "normal" key height. `normal` is the iPhone keyboard's own key
    /// (`KeySizing.keyHeight`, 42pt); the others are percentages of it.
    var scale: CGFloat {
        switch self {
        case .compact: return 0.86
        case .normal: return 1
        case .tall: return 1.12
        case .xtall: return 1.22
        }
    }

    /// Key height for a phone in portrait. Landscape and iPad scale this by
    /// `KeySizing.landscapeKeyFactor` / `Metrics.Layout.padHeightFactor`.
    var baseRowHeight: CGFloat {
        (KeySizing.keyHeight * scale).rounded()
    }
}
