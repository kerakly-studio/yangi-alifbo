import Foundation

/// The emoji used last, newest first, without repeats. Pure: the caller persists
/// `encoded` (a newline never occurs in an emoji) wherever it likes.
struct EmojiRecents: Equatable {
    static let limit = 30

    private(set) var list: [String]

    init(_ initial: [String] = []) {
        var seen = Set<String>()
        list = Array(initial.filter { seen.insert($0).inserted }.prefix(Self.limit))
    }

    /// Moves `emoji` to the front, dropping the oldest when the list is full.
    mutating func use(_ emoji: String) {
        list.removeAll { $0 == emoji }
        list.insert(emoji, at: 0)
        if list.count > Self.limit { list.removeLast(list.count - Self.limit) }
    }

    var encoded: String { list.joined(separator: "\n") }

    static func decode(_ raw: String?) -> EmojiRecents {
        EmojiRecents((raw ?? "").split(separator: "\n").map(String.init))
    }
}

/// The skin tone picked for each emoji, remembered per emoji (not as one global tone).
/// Keyed by the plain, yellow emoji; the value is the tone index 0...4 (light to dark).
/// Choosing the plain one forgets the choice. The least recently chosen go first once
/// more than `limit` are kept.
struct SkinChoices: Equatable {
    static let defaultLimit = 200

    private let limit: Int
    /// Oldest first: re-choosing moves an emoji to the end.
    private var order: [String] = []
    private var tones: [String: Int] = [:]

    init(limit: Int = SkinChoices.defaultLimit) {
        self.limit = limit
    }

    var count: Int { order.count }

    /// The remembered tone of `base`, or -1 for the plain emoji.
    func tone(of base: String) -> Int { tones[base] ?? -1 }

    /// Remembers `tone` (0...4) for `base`; -1 goes back to the plain emoji.
    mutating func choose(_ base: String, tone: Int) {
        order.removeAll { $0 == base }
        tones[base] = nil
        guard (0...4).contains(tone) else { return }
        order.append(base)
        tones[base] = tone
        while order.count > limit {
            tones[order.removeFirst()] = nil
        }
    }

    var encoded: String { order.map { "\($0)=\(tones[$0] ?? 0)" }.joined(separator: "\n") }

    static func decode(_ raw: String?, limit: Int = SkinChoices.defaultLimit) -> SkinChoices {
        var result = SkinChoices(limit: limit)
        for line in (raw ?? "").split(separator: "\n") {
            guard let at = line.lastIndex(of: "="), at != line.startIndex,
                  let tone = Int(line[line.index(after: at)...]) else { continue }
            result.choose(String(line[..<at]), tone: tone)
        }
        return result
    }
}
