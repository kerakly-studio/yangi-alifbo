import Foundation

/// One remembered clipboard item.
///
/// Text only — never images or files: the keyboard has no business storing
/// anything else, and the history lives in the App Group container as plain
/// JSON, so the less it holds the better.
struct ClipboardEntry: Codable, Equatable, Identifiable {

    let id: UUID
    let text: String
    /// When the text was captured; drives the one-hour expiry.
    let createdAt: Date
    /// Pinned entries stay on top and never expire.
    var isPinned: Bool

    /// Longer copies are truncated — a keyboard panel cannot show a novel, and
    /// the file stays small.
    static let maximumTextLength = 1000

    init(id: UUID = UUID(), text: String, createdAt: Date = Date(), isPinned: Bool = false) {
        self.id = id
        self.text = String(text.prefix(ClipboardEntry.maximumTextLength))
        self.createdAt = createdAt
        self.isPinned = isPinned
    }

    /// One-line form for the panel.
    var preview: String {
        text
            .replacingOccurrences(of: "\n", with: " ")
            .trimmingCharacters(in: .whitespacesAndNewlines)
    }
}
