import Foundation

/// Which page of the keyboard is visible (spec 3.5).
enum LayerState: String, Equatable {
    case letters
    case symbols1
    case symbols2

    var isSymbols: Bool { self != .letters }

    // The `?123` / `ABC` / `#+=` keys carry their destination layer in
    // `Key.output`, so no transition helpers are needed here.
}
