import Foundation

/// Shift / caps-lock state machine (spec 3.1).
enum ShiftState: String, Equatable {
    case off
    case shifted
    case capsLocked

    /// Letters are drawn upper-case in both `shifted` and `capsLocked`.
    var isUppercase: Bool { self != .off }

    /// Plain single-tap transition. Caps lock is only reachable through a
    /// double tap, which `InputLogic` detects separately.
    var singleTapped: ShiftState {
        switch self {
        case .off: return .shifted
        case .shifted: return .off
        case .capsLocked: return .off
        }
    }
}
