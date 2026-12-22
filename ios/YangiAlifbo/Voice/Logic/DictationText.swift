#if VOICE
import Foundation

/// The words tinyasr streams out, and the text they make. Same rules as the Android keyboard's `VoiceRecognizer`.
struct DictationText {
    struct Word { let text: String; let join: Bool }

    private(set) var committed: [Word] = []
    private var open: [Word] = []
    private(set) var endOfTurn = false

    /// What the person has said so far: the final words plus the still-open ones.
    var text: String { Self.join(committed + open) }
    /// Only the final words (after `finish` this is the whole result).
    var finalText: String { Self.join(committed) }

    /// Takes the JSON array of events one push or finish returned.
    mutating func handle(_ json: String?) {
        guard let json, let data = json.data(using: .utf8),
              let events = (try? JSONSerialization.jsonObject(with: data)) as? [[String: Any]] else { return }
        var freshCommit = false
        var newOpen: [Word]?
        endOfTurn = false
        for e in events {
            switch e["type"] as? String {
            case "commit": committed += Self.words(e["words"]); freshCommit = true
            case "replace": committed = Self.words(e["words"])
            case "partial": newOpen = Self.words(e["open"]) + Self.words(e["tail"])
            case "eou": if (e["p"] as? Double ?? 0) > 0.5 { endOfTurn = true }
            default: break
            }
        }
        open = newOpen ?? (freshCommit ? [] : open)
    }

    /// Everything still open becomes final (the audio ended).
    mutating func closeOpen() { open = [] }

    private static func words(_ any: Any?) -> [Word] {
        (any as? [[String: Any]] ?? []).compactMap { w in
            guard let t = w["text"] as? String else { return nil }
            return Word(text: t, join: w["join"] as? Bool ?? false)
        }
    }

    static func join(_ words: [Word]) -> String {
        var s = ""
        for w in words {
            if !s.isEmpty && !w.join { s += " " }
            s += w.text
        }
        return s.replacingOccurrences(of: " \n", with: "\n").replacingOccurrences(of: "\n ", with: "\n")
    }
}
#endif
