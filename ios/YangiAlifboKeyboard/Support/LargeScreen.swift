import CoreGraphics
import Foundation

/// Picks the `ScreenClass` and the width of the keyboard plate. Pure arithmetic, so the thresholds are unit
/// tested; the same rules and numbers as `LargeScreen.kt` on Android.
///
/// Two measures, both in points: the **width** of the keyboard view (a floating keyboard or a narrow Stage Manager
/// window is narrow whatever the device) and the **shortest side** of the screen (an 11 inch iPad in landscape is
/// wider than a 13 inch one in portrait, but it is still the smaller device).
enum LargeScreen {

    /// Below this width, or on a screen whose short side is below `minTabletShort`, it is a phone.
    static let minTabletWidth: CGFloat = 600
    static let minTabletShort: CGFloat = 600

    /// `ScreenClass.large` needs both the view width and the screen's short side at least this wide.
    static let largeMinWidth: CGFloat = 900
    static let largeMinShort: CGFloat = 900

    static func classify(width: CGFloat, shortest: CGFloat) -> ScreenClass {
        if width < minTabletWidth || shortest < minTabletShort { return .phone }
        if width >= largeMinWidth && shortest >= largeMinShort { return .large }
        return .medium
    }

    /// `classify` for a view not measured yet counts as a phone.
    static func classOf(width: CGFloat, shortest: CGFloat) -> ScreenClass {
        width <= 0 || shortest <= 0 ? .phone : classify(width: width, shortest: shortest)
    }

    /// Widest the keyboard may be, in points; unlimited on a phone.
    static func plateMaxWidth(_ screen: ScreenClass) -> CGFloat {
        switch screen {
        case .phone: return .greatestFiniteMagnitude
        case .medium: return TouchTuning.plateMedium
        case .large: return TouchTuning.plateLarge
        }
    }

    /// Width of the centred keyboard plate: the view width, narrowed to the class's maximum.
    /// Exactly `width` on a phone, so nothing changes there.
    static func plateWidth(width: CGFloat, shortest: CGFloat) -> CGFloat {
        if width <= 0 || shortest <= 0 { return width }
        return min(width, plateMaxWidth(classOf(width: width, shortest: shortest)))
    }
}
