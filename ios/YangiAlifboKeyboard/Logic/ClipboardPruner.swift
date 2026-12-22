import Foundation

/// All of the clipboard history's rules, as pure functions.
///
/// Keeping them out of the store means the expiry, the cap and the ordering can
/// be unit tested with a fixed `now` instead of waiting an hour.
enum ClipboardPruner {

    /// Unpinned entries disappear after an hour.
    static let unpinnedLifetime: TimeInterval = 60 * 60
    /// At most this many unpinned entries are kept (newest win).
    static let maximumUnpinned = 20

    /// Drops expired and surplus unpinned entries. Pinned ones always survive.
    static func pruned(_ entries: [ClipboardEntry],
                       now: Date,
                       lifetime: TimeInterval = unpinnedLifetime,
                       maximumUnpinned: Int = maximumUnpinned) -> [ClipboardEntry] {
        let pinned = entries.filter { $0.isPinned }
        let fresh = entries
            .filter { !$0.isPinned && now.timeIntervalSince($0.createdAt) < lifetime }
            .sorted { $0.createdAt > $1.createdAt }
            .prefix(maximumUnpinned)
        return pinned + Array(fresh)
    }

    /// Display order: pinned first, newest first inside each group.
    static func sorted(_ entries: [ClipboardEntry]) -> [ClipboardEntry] {
        entries.sorted { lhs, rhs in
            if lhs.isPinned != rhs.isPinned {
                return lhs.isPinned
            }
            return lhs.createdAt > rhs.createdAt
        }
    }

    /// Adds `text` to the history.
    ///
    /// Blank text is ignored, and an exact repeat is *moved* to the top instead
    /// of being stored twice (its pin is kept).
    static func inserting(_ text: String,
                          into entries: [ClipboardEntry],
                          now: Date = Date()) -> [ClipboardEntry] {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return entries }
        var result = entries
        var wasPinned = false
        if let index = result.firstIndex(where: { $0.text == text }) {
            wasPinned = result[index].isPinned
            result.remove(at: index)
        }
        let entry = ClipboardEntry(text: text, createdAt: now, isPinned: wasPinned)
        result.insert(entry, at: 0)
        return pruned(result, now: now)
    }
}
