import Foundation

/// The emoji search over `emoji/emoji_search.txt` (made by `tools/emoji/build_search.py`).
/// Pure: no views, no files, nothing remembered about a query. Mirrors `EmojiSearch.kt`.
struct EmojiSearch {

    static let uz = "uz"
    static let limit = 30
    /// The language fields of a line, in file order.
    static let languages = ["en", uz, "ru"]

    private struct Entry {
        let emoji: Emoji
        /// One buffer per `languages` entry: normalised phrases, the name first, joined by `;`.
        /// A flat UTF-16 buffer keeps the index small, and compares like Kotlin's strings.
        let words: [[UInt16]]
    }

    private static let whole = 0
    private static let prefix = 1
    private static let inside = 2
    private static let minInside = 3
    private static let noMatch = Int.max
    private static let separator: UInt16 = 0x3B

    private let entries: [Entry]

    /// The emoji matching `query`, best first, each once, at most `limit`.
    ///
    /// Order: a whole word, then the start of a word, then inside a word; among equals the
    /// `preferred` language, then Uzbek, then the others; the emoji named exactly so; then
    /// the order of the panel (faces first). A Cyrillic query also searches the Uzbek words, turned into Latin.
    func search(_ query: String, preferred: String = EmojiSearch.uz, limit: Int = EmojiSearch.limit) -> [Emoji] {
        let plain = Self.normalize(query)
        if plain.isEmpty { return [] }
        let cyrillic = query.unicodeScalars.contains { (0x400...0x4FF).contains($0.value) }
        let latin = cyrillic ? Self.normalize(Self.toLatin(query)) : plain
        var order: [Int] = []
        for language in [preferred, Self.uz] + Self.languages {
            if let index = Self.languages.firstIndex(of: language), !order.contains(index) { order.append(index) }
        }
        let needles = Self.languages.map { Array(($0 == Self.uz ? latin : plain).utf16) }

        var found: [(key: Int, position: Int)] = []
        for (position, entry) in entries.enumerated() {
            var best = Self.noMatch
            for (rank, language) in order.enumerated() {
                let match = Self.match(entry.words[language], needles[language])
                if match.tier != Self.noMatch {
                    best = min(best, match.tier * 100 + rank * 2 + (match.named ? 0 : 1))
                }
            }
            if best != Self.noMatch { found.append((best, position)) }
        }
        // Equals stay in the order of the panel.
        found.sort { $0.key != $1.key ? $0.key < $1.key : $0.position < $1.position }
        return found.prefix(limit).map { entries[$0.position].emoji }
    }

    /// The best tier of `needle` over the phrases of `words`, and whether the name (the first
    /// phrase) is exactly `needle` in that tier.
    private static func match(_ words: [UInt16], _ needle: [UInt16]) -> (tier: Int, named: Bool) {
        var best = noMatch
        var named = false
        // A phrase never holds the separator.
        if needle.isEmpty || needle.count > words.count || needle.contains(separator) { return (best, named) }
        words.withUnsafeBufferPointer { text in
            needle.withUnsafeBufferPointer { wanted in
                let first = wanted[0]
                for at in 0...(text.count - wanted.count) where text[at] == first {
                    var i = 1
                    while i < wanted.count, text[at + i] == wanted[i] { i += 1 }
                    if i < wanted.count { continue }
                    let end = at + wanted.count
                    let startsWord = at == 0 || !isLetterOrDigit(text[at - 1])
                    let endsWord = end == text.count || !isLetterOrDigit(text[end])
                    let tier: Int
                    if startsWord && endsWord {
                        tier = whole
                    } else if startsWord {
                        tier = prefix
                    } else if wanted.count >= minInside {
                        tier = inside
                    } else {
                        continue
                    }
                    let isName = at == 0 && (end == text.count || text[end] == separator)
                    if tier < best || (tier == best && isName) {
                        best = tier
                        named = isName
                    }
                }
            }
        }
        return (best, named)
    }

    private static func isLetterOrDigit(_ unit: UInt16) -> Bool {
        guard let scalar = Unicode.Scalar(unit) else { return false }
        switch scalar.properties.generalCategory {
        case .uppercaseLetter, .lowercaseLetter, .titlecaseLetter, .modifierLetter, .otherLetter, .decimalNumber:
            return true
        default:
            return false
        }
    }

    // MARK: - Reading

    /// Reads the file, keeping only the emoji of `shown` (what this phone can draw),
    /// in the order of `shown`.
    static func parse(_ text: String, shown: [Emoji]) -> EmojiSearch {
        var byText: [String: [[UInt16]]] = [:]
        text.enumerateLines { line, _ in
            if line.isEmpty || line.hasPrefix("#") { return }
            let parts = line.split(separator: "|", omittingEmptySubsequences: false)
            guard parts.count == languages.count + 1, let emoji = fromHex(parts[0]) else { return }
            byText[emoji] = parts.dropFirst().map { field in
                let phrases = field.split(separator: ";").map { normalize(String($0)) }.filter { !$0.isEmpty }
                return Array(phrases.joined(separator: ";").utf16)
            }
        }
        return EmojiSearch(entries: shown.compactMap { emoji in
            byText[emoji.text].map { Entry(emoji: emoji, words: $0) }
        })
    }

    private static func fromHex(_ hex: Substring) -> String? {
        var scalars = String.UnicodeScalarView()
        for code in hex.split(separator: " ") {
            guard let value = UInt32(code, radix: 16), let scalar = Unicode.Scalar(value) else { return nil }
            scalars.append(scalar)
        }
        return scalars.isEmpty ? nil : String(scalars)
    }

    // MARK: - Normalising

    /// Every apostrophe-like mark; all are dropped, so `o'zbek`, `oʻzbek` and `ozbek` are one word.
    private static let apostrophes = Set("'ʼʻ`‘’´".unicodeScalars)

    /// Lower case, the new letters in their old spelling, no apostrophes, `ё` as `е`, single spaces.
    static func normalize(_ text: String) -> String {
        var out = String.UnicodeScalarView()
        for scalar in text.lowercased().unicodeScalars {
            if apostrophes.contains(scalar) { continue }
            switch scalar {
            case "ş": out.append(contentsOf: "sh".unicodeScalars)
            case "ç": out.append(contentsOf: "ch".unicodeScalars)
            case "ö": out.append("o")
            case "ğ": out.append("g")
            case "ё": out.append("е")
            case " ": if let last = out.last, last != " " { out.append(" ") }
            default: out.append(scalar)
            }
        }
        while let last = out.last, last.properties.isWhitespace { out.removeLast() }
        return String(out)
    }

    private static let cyrillicVowels = Set("аеёиоуўэюя".unicodeScalars)

    private static let latinOf: [Unicode.Scalar: String] = [
        "а": "a", "б": "b", "в": "v", "г": "g", "д": "d", "ё": "yo", "ж": "j",
        "з": "z", "и": "i", "й": "y", "к": "k", "л": "l", "м": "m", "н": "n",
        "о": "o", "п": "p", "р": "r", "с": "s", "т": "t", "у": "u", "ф": "f",
        "х": "x", "ч": "ch", "ш": "sh", "щ": "sh", "ъ": "", "ы": "i", "ь": "",
        "э": "e", "ю": "yu", "я": "ya", "ў": "o", "қ": "q", "ғ": "g", "ҳ": "h"
    ]

    /// Uzbek Cyrillic as Uzbek Latin; other characters pass through.
    static func toLatin(_ text: String) -> String {
        var out = ""
        var previous: Unicode.Scalar?
        for scalar in text.lowercased().unicodeScalars {
            let opens = previous.map { !$0.properties.isAlphabetic } ?? true
            switch scalar {
            case "е": out += opens || previous.map(cyrillicVowels.contains) == true ? "ye" : "e"
            case "ц": out += opens ? "s" : "ts"
            default: out += latinOf[scalar] ?? String(scalar)
            }
            previous = scalar
        }
        return out
    }
}

/// What is being typed into the search. Held in memory only; `clear` forgets it.
struct EmojiQuery {
    private static let max = 40

    private(set) var text = ""

    mutating func type(_ input: String) {
        if text.utf16.count + input.utf16.count <= Self.max { text += input }
    }

    /// Removes the last code point; nothing happens when already empty.
    mutating func backspace() {
        if !text.isEmpty { text.unicodeScalars.removeLast() }
    }

    mutating func clear() {
        text = ""
    }
}
