import Foundation

/// One emoji of the shared `emoji/emoji.txt` (made by `tools/emoji/build_emoji.py`,
/// the same file Android reads).
struct Emoji: Equatable {
    /// The emoji as it is typed.
    let text: String
    /// The Unicode emoji version it was added in.
    let version: Float
    /// The five skin-toned forms (light to dark), empty when it has none.
    let skins: [String]
}

/// The panel's sections in display order. `recents` is filled at run time.
enum EmojiCategory: Int, CaseIterable {
    case recents, faces, people, animals, food, travel, activities, objects, symbols, flags

    var fileID: String? {
        switch self {
        case .recents: return nil
        case .faces: return "faces"
        case .people: return "people"
        case .animals: return "animals"
        case .food: return "food"
        case .travel: return "travel"
        case .activities: return "activities"
        case .objects: return "objects"
        case .symbols: return "symbols"
        case .flags: return "flags"
        }
    }

    static func fromFileID(_ id: String) -> EmojiCategory? {
        allCases.first { $0.fileID == id }
    }
}

/// Everything the emoji list holds, category by category, in file order.
struct EmojiData {
    struct Section {
        let category: EmojiCategory
        let emojis: [Emoji]
    }

    let sections: [Section]

    /// Every emoji in one fixed order; indices into it are what `EmojiSupport` caches.
    var flat: [Emoji] { sections.flatMap { $0.emojis } }

    /// Reads the file format; unknown categories and malformed lines are skipped.
    static func parse(_ text: String) -> EmojiData {
        var order: [EmojiCategory] = []
        var lists: [EmojiCategory: [Emoji]] = [:]
        var current: EmojiCategory?
        text.enumerateLines { line, _ in
            if line.isEmpty || line.hasPrefix("#") { return }
            if line.hasPrefix("@ ") {
                current = EmojiCategory.fromFileID(String(line.dropFirst(2)).trimmingCharacters(in: .whitespaces))
                if let category = current, lists[category] == nil {
                    lists[category] = []
                    order.append(category)
                }
                return
            }
            guard let category = current, let emoji = parseEmoji(line) else { return }
            lists[category, default: []].append(emoji)
        }
        return EmojiData(sections: order.map { Section(category: $0, emojis: lists[$0] ?? []) })
    }

    private static func parseEmoji(_ line: String) -> Emoji? {
        let parts = line.split(separator: "|", omittingEmptySubsequences: false)
        guard parts.count >= 3,
              let text = fromHex(parts[0]),
              let version = Float(parts[1]) else { return nil }
        var skins: [String] = []
        if !parts[2].isEmpty {
            for form in parts[2].split(separator: ";") {
                guard let skin = fromHex(form) else { return nil }
                skins.append(skin)
            }
        }
        return Emoji(text: text, version: version, skins: skins)
    }

    private static func fromHex(_ hex: Substring) -> String? {
        var scalars = String.UnicodeScalarView()
        for code in hex.split(separator: " ") {
            guard let value = UInt32(code, radix: 16), let scalar = Unicode.Scalar(value) else { return nil }
            scalars.append(scalar)
        }
        return scalars.isEmpty ? nil : String(scalars)
    }
}
