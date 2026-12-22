/// While the emoji panel or search is open, tells a change the keyboard did not make (a tap in the
/// field, the app rewriting it) from the host reporting our own edits.
///
/// A host may report late, in steps or with a shortened context, so every state the field went
/// through since the panel opened counts as ours. In doubt it is ours: a panel that closes by
/// itself after a pick is worse than one that stays open.
struct EmojiEditGuard {

    /// The text around the caret, as the document proxy shows it.
    struct State: Equatable {
        var before: String
        var after: String
    }

    private static let capacity = 32

    private var known: [State]
    /// Set when an edit's outcome cannot be predicted: the next report is taken as it is.
    private var acceptsNext = false

    init(_ state: State) {
        known = [state]
    }

    /// The keyboard inserted `text`; `now` is what the proxy shows right after.
    mutating func inserted(_ text: String, now: State) {
        if var next = known.last {
            next.before += text
            remember(next)
        }
        remember(now)
    }

    /// The keyboard pressed backspace once; `now` is what the proxy shows right after.
    mutating func deletedBackward(now: State) {
        if var next = known.last, !next.before.isEmpty {
            // A host deletes the whole emoji or only its last code point.
            var scalars = next.before.unicodeScalars
            scalars.removeLast()
            remember(State(before: String(scalars), after: next.after))
            next.before.removeLast()
            remember(next)
        } else {
            // Nothing is visible before the caret, so the host may now show the line above.
            acceptsNext = true
        }
        remember(now)
    }

    /// The host reports the field. True when this is not something the keyboard did.
    mutating func isExternal(_ now: State, hasSelection: Bool) -> Bool {
        if hasSelection { return true }
        if acceptsNext {
            acceptsNext = false
            remember(now)
            return false
        }
        return !known.contains { Self.same($0, now) }
    }

    private mutating func remember(_ state: State) {
        guard state != known.last else { return }
        known.append(state)
        if known.count > Self.capacity { known.removeFirst() }
    }

    /// Equal, allowing for a host that shows less of the text: two non-empty contexts of which one
    /// is the end (before the caret) or the start (after it) of the other.
    private static func same(_ a: State, _ b: State) -> Bool {
        let before = a.before == b.before
            || (!a.before.isEmpty && !b.before.isEmpty && (a.before.hasSuffix(b.before) || b.before.hasSuffix(a.before)))
        let after = a.after == b.after
            || (!a.after.isEmpty && !b.after.isEmpty && (a.after.hasPrefix(b.after) || b.after.hasPrefix(a.after)))
        return before && after
    }
}
