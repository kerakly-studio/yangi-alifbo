import Foundation

/// The words the user has typed, as aged counts (mirrors `WordModel.kt`, without the touch-zone tree:
/// iOS has no "smart touch"). One thread.
struct UserWordModel {

    static let defaultCapacity = 20_000
    static let halfLifeDays = 60.0
    /// Faded words below this score are dropped.
    static let minScore = 0.5
    static let header = "#v1"

    struct Entry: Equatable {
        var count: Double
        var lastDay: Int
    }

    private(set) var entries: [String: Entry] = [:]
    private let capacity: Int

    init(capacity: Int = UserWordModel.defaultCapacity) {
        self.capacity = capacity
    }

    var size: Int { entries.count }

    static func decayed(_ entry: Entry, today: Int) -> Double {
        let days = max(today - entry.lastDay, 0)
        return days == 0 ? entry.count : entry.count * pow(0.5, Double(days) / halfLifeDays)
    }

    /// How often the user typed `word`, aged to `today`.
    func count(_ word: String, today: Int) -> Double {
        entries[word].map { UserWordModel.decayed($0, today: today) } ?? 0
    }

    /// The user's words that start with `prefix`, most used first. A plain scan: the list is bounded.
    func completions(_ prefix: String, limit: Int, today: Int) -> [(String, Double)] {
        var found: [(String, Double)] = []
        for (word, entry) in entries where word.hasPrefix(prefix) {
            found.append((word, UserWordModel.decayed(entry, today: today)))
        }
        found.sort { $0.1 != $1.1 ? $0.1 > $1.1 : $0.0 < $1.0 }
        return Array(found.prefix(limit))
    }

    mutating func add(_ word: String, today: Int) {
        if let entry = entries[word] {
            entries[word] = Entry(count: UserWordModel.decayed(entry, today: today) + 1, lastDay: today)
        } else {
            entries[word] = Entry(count: 1, lastDay: today)
        }
        if entries.count > capacity + capacity / 10 { compact(today: today) }
    }

    /// A word counted earlier was taken back.
    mutating func undo(_ word: String, today: Int) {
        guard let entry = entries[word] else { return }
        let count = UserWordModel.decayed(entry, today: today) - 1
        entries[word] = count <= 0.01 ? nil : Entry(count: count, lastDay: today)
    }

    mutating func clear() {
        entries = [:]
    }

    /// Ages the counts, drops faded words and, above the capacity, the least used ones.
    mutating func compact(today: Int) {
        var aged: [(String, Double)] = []
        aged.reserveCapacity(entries.count)
        for (word, entry) in entries {
            let count = UserWordModel.decayed(entry, today: today)
            if count >= UserWordModel.minScore { aged.append((word, count)) }
        }
        if aged.count > capacity {
            aged.sort { $0.1 > $1.1 }
            aged.removeSubrange(capacity...)
        }
        entries = Dictionary(uniqueKeysWithValues: aged.map { ($0.0, Entry(count: $0.1, lastDay: today)) })
    }

    /// File format (UTF-8): the first line `#v1`, then `word<TAB>count<TAB>day`. Android writes the same.
    func serialize() -> String {
        var out = UserWordModel.header + "\n"
        for (word, entry) in entries {
            out += "\(word)\t\((entry.count * 1000).rounded() / 1000)\t\(entry.lastDay)\n"
        }
        return out
    }

    /// Replaces everything with a saved file, aged to `today`. A line that does not parse is ignored.
    mutating func load(_ text: String, today: Int) {
        entries = [:]
        let lines = text.split(separator: "\n", omittingEmptySubsequences: false)
        guard lines.first.map(String.init) == UserWordModel.header else { return }
        for line in lines.dropFirst() {
            let parts = line.split(separator: "\t", omittingEmptySubsequences: false)
            guard parts.count == 3, let count = Double(parts[1]), let day = Int(parts[2]),
                  count > 0, WordRules.isStorable(String(parts[0])) else { continue }
            entries[String(parts[0])] = Entry(count: count, lastDay: day)
        }
        compact(today: today)
    }
}
