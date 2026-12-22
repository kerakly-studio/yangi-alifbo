#if VOICE
import Foundation

/// The text field as the writer needs it; the keyboard backs it with the text document proxy.
protocol VoiceField: AnyObject {
    /// The character right before the caret, or nil at the start of the field.
    var charBeforeCaret: Character? { get }
    /// Replaces the marked (underlined) text, or starts it at the caret.
    func setMarked(_ text: String)
    /// Makes the marked text ordinary text.
    func unmark()
}

/// Writes recognized words into a field while they are spoken, by the Android keyboard's `DictationWriter` rules:
/// the words still open are the field's marked text and are replaced on every update; what the model closes is
/// frozen, and the next words start a new marked text after it.
///
/// The app reports the whole text each time (`committed`, and `text` = committed + open words), so a lost or
/// merged notification loses nothing.
struct VoiceFieldWriter {
    /// What of this dictation is already frozen in the field, as the app last wrote it.
    private var frozen = ""
    private var marked = ""
    /// A space in front of the dictation's first words, decided once.
    private var lead: String?

    var hasMarkedText: Bool { !marked.isEmpty }

    mutating func update(committed: String, text: String, field: VoiceField) {
        if committed != frozen {
            let piece = Self.rest(of: committed, after: frozen)
            if !piece.isEmpty {
                put(piece, field: field)
                freeze(field: field)
            }
            frozen = committed
        }
        let open = Self.rest(of: text, after: committed)
        if !open.isEmpty {
            put(open, field: field)
        } else if !marked.isEmpty {
            field.setMarked("")
            field.unmark()
            marked = ""
        }
    }

    /// What is marked now stays, as ordinary text.
    mutating func freeze(field: VoiceField) {
        guard !marked.isEmpty else { return }
        field.unmark()
        marked = ""
    }

    private mutating func put(_ piece: String, field: VoiceField) {
        var body = piece
        if frozen.isEmpty {
            // Read before the marked text exists: afterwards the caret is behind it.
            if lead == nil { lead = Self.space(before: piece, after: field.charBeforeCaret) }
            body = (lead ?? "") + piece
        }
        guard body != marked else { return }
        marked = body
        field.setMarked(body)
    }

    /// The words of `full` that come after `done`, with the space that joins them to it. When the model rewrote
    /// what was already frozen, the same number of words is skipped.
    static func rest(of full: String, after done: String) -> String {
        if done.isEmpty { return full }
        if full.hasPrefix(done) { return String(full.dropFirst(done.count)) }
        let words = full.split(separator: " ").dropFirst(done.split(separator: " ").count)
        return words.isEmpty ? "" : " " + words.joined(separator: " ")
    }

    static func space(before piece: String, after c: Character?) -> String {
        guard let c, !c.isWhitespace, let first = piece.first, !".,;:!?".contains(first) else { return "" }
        return c.isLetter || c.isNumber || ".,;:!?".contains(c) ? " " : ""
    }
}
#endif
