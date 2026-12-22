import Foundation

/// Which emoji this phone can draw (an older iOS shows a box for a new emoji, which must
/// never be offered). Working it out costs thousands of glyph look-ups, so it is done once
/// per OS version and cached as a string of indices into `EmojiData.flat`.
struct EmojiSupport: Equatable {
    /// Emoji with no glyph: hidden altogether.
    let missing: Set<Int>
    /// Emoji that is drawn while its toned forms are not: offered without tones.
    let noSkins: Set<Int>

    /// `data` without what cannot be drawn; categories left empty are dropped.
    func filter(_ data: EmojiData) -> EmojiData {
        var index = 0
        var sections: [EmojiData.Section] = []
        for section in data.sections {
            var kept: [Emoji] = []
            kept.reserveCapacity(section.emojis.count)
            for emoji in section.emojis {
                defer { index += 1 }
                if missing.contains(index) { continue }
                if noSkins.contains(index) {
                    kept.append(Emoji(text: emoji.text, version: emoji.version, skins: []))
                } else {
                    kept.append(emoji)
                }
            }
            if !kept.isEmpty { sections.append(EmojiData.Section(category: section.category, emojis: kept)) }
        }
        return EmojiData(sections: sections)
    }

    var encoded: String {
        "\(missing.sorted().map(String.init).joined(separator: ","));\(noSkins.sorted().map(String.init).joined(separator: ","))"
    }

    /// Reads `encoded`; nil when malformed (the caller recomputes).
    static func decode(_ raw: String?) -> EmojiSupport? {
        guard let raw else { return nil }
        let parts = raw.split(separator: ";", omittingEmptySubsequences: false)
        guard parts.count == 2, let missing = ints(parts[0]), let noSkins = ints(parts[1]) else { return nil }
        return EmojiSupport(missing: missing, noSkins: noSkins)
    }

    private static func ints(_ text: Substring) -> Set<Int>? {
        if text.isEmpty { return [] }
        var result = Set<Int>()
        for piece in text.split(separator: ",") {
            guard let value = Int(piece) else { return nil }
            result.insert(value)
        }
        return result
    }

    /// Runs `hasGlyph` over every emoji (and its toned forms) of `data`.
    static func compute(_ data: EmojiData, hasGlyph: (String) -> Bool) -> EmojiSupport {
        var missing = Set<Int>()
        var noSkins = Set<Int>()
        for (index, emoji) in data.flat.enumerated() {
            if !hasGlyph(emoji.text) {
                missing.insert(index)
            } else if !emoji.skins.isEmpty, !emoji.skins.allSatisfy(hasGlyph) {
                noSkins.insert(index)
            }
        }
        return EmojiSupport(missing: missing, noSkins: noSkins)
    }
}
