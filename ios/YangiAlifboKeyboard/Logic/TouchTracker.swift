import Foundation

/// The rules for several fingers on the keyboard at once (rollover).
///
/// Pure: it knows touch ids and an opaque `Key` per touch, nothing about UIKit, so the order
/// in which letters are typed can be tested without a screen. The view translates UITouches
/// into calls and runs the returned outputs.
///
/// Rules (the system keyboard's and Gboard's):
/// * a plain key (letter, period, shift, space, return …) is typed when its finger lifts;
/// * when another finger lands while it is still down, it is typed **at that moment**, before
///   the new finger does anything, so two overlapping presses always come out in the order
///   they began;
/// * a touch that is doing something of its own (long-press palette, cursor drag on the space
///   bar, backspace repeat, a language list) is *special*: another finger neither types it
///   early nor cancels it, and its own result is left to the view;
/// * every touch has its own state, none cancels another.
struct TouchTracker<Key> {

    enum Output {
        /// Type this key now.
        case commit(id: Int, key: Key)
    }

    private enum Mode { case pending, special, done }

    private struct Press {
        var key: Key?
        var early: Bool
        var mode: Mode
        var order: Int
    }

    private var presses: [Int: Press] = [:]
    private var counter = 0

    /// `true` while some finger is doing something of its own.
    var hasSpecial: Bool { presses.values.contains { $0.mode == .special } }

    /// Touches that are down and not yet typed, oldest first.
    var pendingIDs: [Int] {
        presses.filter { $0.value.mode == .pending }.sorted { $0.value.order < $1.value.order }.map { $0.key }
    }

    var isEmpty: Bool { presses.isEmpty }

    /// A finger landed.
    /// - Parameters:
    ///   - key: what is under it (`nil`: nothing, the touch is tracked but never types).
    ///   - early: `true` when the key may be typed before its finger lifts (plain keys).
    ///   - special: the key acts at once on its own (backspace, globe …).
    mutating func began(id: Int, key: Key?, early: Bool, special: Bool = false) -> [Output] {
        var outputs: [Output] = []
        for other in pendingIDs where other != id {
            guard var press = presses[other], press.early, let pressKey = press.key else { continue }
            press.mode = .done
            presses[other] = press
            outputs.append(.commit(id: other, key: pressKey))
        }
        counter += 1
        presses[id] = Press(key: key, early: early, mode: special ? .special : .pending, order: counter)
        return outputs
    }

    /// The finger slid onto another key (only while nothing was typed for it).
    mutating func moved(id: Int, to key: Key?, early: Bool) {
        guard var press = presses[id], press.mode == .pending else { return }
        press.key = key
        press.early = early
        presses[id] = press
    }

    /// The touch started doing something of its own (popup opened, cursor drag, peek …).
    mutating func markSpecial(id: Int) {
        guard var press = presses[id], press.mode != .done else { return }
        press.mode = .special
        presses[id] = press
    }

    /// The finger lifted.
    mutating func ended(id: Int) -> [Output] {
        guard let press = presses.removeValue(forKey: id) else { return [] }
        if press.mode == .pending, let key = press.key {
            return [.commit(id: id, key: key)]
        }
        return []
    }

    /// The system took the touch away: nothing is typed for it.
    mutating func cancelled(id: Int) {
        presses.removeValue(forKey: id)
    }

    /// Forget everything (keyboard hidden, layer switched).
    mutating func reset() {
        presses.removeAll()
    }

    func isTracking(_ id: Int) -> Bool { presses[id] != nil }

    /// `true` when the touch was already typed early (its lift must do nothing).
    func isDone(_ id: Int) -> Bool { presses[id]?.mode == .done }
}
