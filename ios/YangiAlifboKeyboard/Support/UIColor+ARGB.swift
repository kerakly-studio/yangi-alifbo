import UIKit

/// `bg_color` is stored as an `0xAARRGGBB` integer, the same on Android
/// (spec §5b). Lives in `Support/` because both targets need it: the keyboard
/// paints with it and the host app's colour picker reads and writes it.
extension UIColor {
    /// `0xAARRGGBB` — the format `bg_color` is stored in (spec §5b).
    convenience init(argb value: UInt32) {
        self.init(red: CGFloat((value & 0x00FF0000) >> 16) / 255,
                  green: CGFloat((value & 0x0000FF00) >> 8) / 255,
                  blue: CGFloat(value & 0x000000FF) / 255,
                  alpha: CGFloat((value & 0xFF000000) >> 24) / 255)
    }

    /// The `0xAARRGGBB` value for this colour.
    var argbValue: UInt32 {
        var red: CGFloat = 0
        var green: CGFloat = 0
        var blue: CGFloat = 0
        var alpha: CGFloat = 0
        getRed(&red, green: &green, blue: &blue, alpha: &alpha)
        let clamp: (CGFloat) -> UInt32 = { UInt32(max(0, min(1, $0)) * 255) }
        return (clamp(alpha) << 24) | (clamp(red) << 16) | (clamp(green) << 8) | clamp(blue)
    }
}
