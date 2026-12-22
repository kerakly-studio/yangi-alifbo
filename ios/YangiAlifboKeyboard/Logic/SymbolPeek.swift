import CoreGraphics
import Foundation

/// The "press `?123`, slide onto a symbol, lift" gesture of the iPhone keyboard: the
/// symbol page shows while the finger is down, the symbol under the finger is typed
/// on lift, and the keyboard goes back to the letters. A plain tap on `?123` keeps
/// the symbol page open. Mirrors `SymbolPeek.kt`.
struct SymbolPeek {

    private enum State { case idle, candidate, peeking }
    private var state = State.idle

    var isPeeking: Bool { state == .peeking }
    var isCandidate: Bool { state == .candidate }

    /// Only the letter layer's `?123` is eligible: on a symbol page the same key
    /// switches to the other page, and that stays a plain tap.
    mutating func begin(eligible: Bool) {
        state = eligible ? .candidate : .idle
    }

    /// The finger moved. The symbol page opens once it travelled at least `minTravel`
    /// and is over a key other than `?123`.
    /// - Returns: `true` exactly once, when the symbol page must be mounted now.
    mutating func onMove(travelled: CGFloat, minTravel: CGFloat, overOtherKey: Bool) -> Bool {
        guard state == .candidate, travelled >= minTravel, overOtherKey else { return false }
        state = .peeking
        return true
    }

    enum Release: Equatable {
        /// Not a peek: handle the touch as usual (a tap).
        case none
        /// Type the symbol under the finger, then go back to the letters.
        case typeAndReturn
        /// Nothing worth typing under the finger: just go back to the letters.
        case returnToLetters
    }

    mutating func onRelease(overSymbol: Bool) -> Release {
        let wasPeeking = isPeeking
        state = .idle
        if !wasPeeking { return .none }
        return overSymbol ? .typeAndReturn : .returnToLetters
    }

    /// The gesture was cancelled; `true` when the letters must be put back.
    mutating func cancel() -> Bool {
        let wasPeeking = isPeeking
        state = .idle
        return wasPeeking
    }
}
