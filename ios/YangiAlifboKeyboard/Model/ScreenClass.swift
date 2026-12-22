import Foundation

/// Which family of layout the keyboard uses. Decided from the keyboard view's width and the screen's short side
/// (`LargeScreen`); the same rules and numbers as `ScreenClass.kt` on Android (IPAD_PLAN.md, section 3).
enum ScreenClass: Equatable {
    /// iPhone, a floating or split iPad keyboard, a narrow window: the phone layout, untouched.
    case phone
    /// An 11 inch class iPad (layout B: 4 rows, corner symbols).
    case medium
    /// A 13 inch class iPad (layout A: number row of two-symbol keys).
    case large

    var isTablet: Bool { self != .phone }
}
