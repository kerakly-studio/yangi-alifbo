import UIKit

/// The clipboard history, persisted as JSON in the App Group container.
///
/// **iOS limitation, by design:** an app extension can only read
/// `UIPasteboard` when the user has granted **Full Access**. Without it this
/// store simply never captures anything and the panel explains why — the
/// keyboard does not pretend to work. Nothing is ever captured from a secure
/// (password) field either.
final class ClipboardStore {

    static let shared = ClipboardStore()

    private let fileName = "clipboard.json"
    private let queue = DispatchQueue(label: AppGroupContainer.scope() + ".clipboard")
    private var cache: [ClipboardEntry]?

    /// Text only, so the JSON cannot grow unbounded.
    private var fileURL: URL? {
        AppGroupContainer.fileURL(named: fileName)
    }

    // MARK: - Reading

    /// The history in display order (pinned first, newest first), pruned.
    func entries(now: Date = Date()) -> [ClipboardEntry] {
        let stored = load()
        let pruned = ClipboardPruner.pruned(stored, now: now)
        if pruned.count != stored.count {
            save(pruned)
        }
        return ClipboardPruner.sorted(pruned)
    }

    var isEmpty: Bool { entries().isEmpty }

    // MARK: - Writing

    /// Captures the current pasteboard text.
    ///
    /// - Parameters:
    ///   - hasFullAccess: the extension's `hasFullAccess`; without it the
    ///     pasteboard is not even touched.
    ///   - isSecureField: `true` while the user types into a password field —
    ///     nothing copied there is remembered.
    /// - Returns: `true` when something new was stored.
    @discardableResult
    func captureFromPasteboard(hasFullAccess: Bool,
                               isSecureField: Bool,
                               now: Date = Date()) -> Bool {
        guard hasFullAccess, !isSecureField else { return false }
        // Whatever was on the pasteboard when the history was cleared must not come
        // back at the next capture: the pasteboard still holds it. Only a new copy
        // (a new change count) is remembered again.
        let changeCount = UIPasteboard.general.changeCount
        if changeCount == clearedChangeCount { return false }
        guard UIPasteboard.general.hasStrings,
              let text = UIPasteboard.general.string else { return false }
        return add(text, now: now)
    }

    @discardableResult
    func add(_ text: String, now: Date = Date()) -> Bool {
        let stored = load()
        let updated = ClipboardPruner.inserting(text, into: stored, now: now)
        guard updated != stored else { return false }
        save(updated)
        return true
    }

    func togglePin(id: UUID) {
        var stored = load()
        guard let index = stored.firstIndex(where: { $0.id == id }) else { return }
        stored[index].isPinned.toggle()
        save(stored)
    }

    func remove(id: UUID) {
        let stored = load().filter { $0.id != id }
        save(stored)
    }

    /// "Clear clipboard", in the host app and in the panel. Also remembers the
    /// pasteboard's change count (it is system wide, so both processes agree), so
    /// the text that is still on the pasteboard is not captured again.
    func clear() {
        save([])
        clearedChangeCount = UIPasteboard.general.changeCount
    }

    private static let clearedKey = "clipboard_cleared_change_count"

    private var clearedChangeCount: Int {
        get { sharedDefaults?.object(forKey: Self.clearedKey) as? Int ?? -1 }
        set { sharedDefaults?.set(newValue, forKey: Self.clearedKey) }
    }

    private var sharedDefaults: UserDefaults? {
        UserDefaults(suiteName: AppGroupContainer.identifier)
    }

    // MARK: - Persistence

    private func load() -> [ClipboardEntry] {
        if let cache {
            return cache
        }
        guard let fileURL, let data = try? Data(contentsOf: fileURL) else {
            cache = []
            return []
        }
        let decoded = (try? JSONDecoder().decode([ClipboardEntry].self, from: data)) ?? []
        cache = decoded
        return decoded
    }

    private func save(_ entries: [ClipboardEntry]) {
        cache = entries
        guard let fileURL else { return }
        queue.async {
            guard let data = try? JSONEncoder().encode(entries) else { return }
            do {
                try data.write(to: fileURL, options: .atomic)
            } catch {
                Log.error("Clipboard history could not be saved: \(error)")
            }
        }
    }

    /// Drops the in-memory copy so the next read sees what the other process
    /// wrote.
    func invalidateCache() {
        cache = nil
    }
}
