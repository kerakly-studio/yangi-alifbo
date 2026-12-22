import Foundation

/// Which word the user types behind which, as aged counts, and the spellings whose correction the user took
/// back. Bounded, one thread (mirrors `UserBigrams.kt`, same file format: `b<TAB>previous<TAB>next<TAB>
/// count<TAB>day` and `k<TAB>spelling` under `#v1`).
struct UserBigrams {

    static let defaultCapacity = 20_000
    static let keptCapacity = 1_000
    /// A correction taken back this many times is never made again. Once may be a slip of the thumb (or a
    /// test): the word is only left alone until the keyboard goes.
    static let refusalsToKeep = 2

    private var pairs: [String: [String: UserWordModel.Entry]] = [:]
    /// Kept spellings, oldest first.
    private var kept: [String] = []
    private var keptSet: Set<String> = []
    /// Kept only until the keyboard goes: from a field that must not be learned from.
    private var keptForNow: Set<String> = []
    /// Taken back fewer than `refusalsToKeep` times: how often, while the extension lives.
    private var refusals: [String: Int] = [:]
    /// Refused once: left alone until the keyboard goes.
    private var refusedForNow: Set<String> = []
    private(set) var size = 0
    private let capacity: Int

    init(capacity: Int = UserBigrams.defaultCapacity) {
        self.capacity = capacity
    }

    mutating func add(_ previous: String, _ next: String, today: Int) {
        if let entry = pairs[previous]?[next] {
            pairs[previous]?[next] = .init(count: UserWordModel.decayed(entry, today: today) + 1, lastDay: today)
        } else {
            pairs[previous, default: [:]][next] = .init(count: 1, lastDay: today)
            size += 1
            if size > capacity + capacity / 10 { compact(today: today) }
        }
    }

    mutating func undo(_ previous: String, _ next: String, today: Int) {
        guard let entry = pairs[previous]?[next] else { return }
        let count = UserWordModel.decayed(entry, today: today) - 1
        if count <= 0.01 {
            pairs[previous]?[next] = nil
            size -= 1
            if pairs[previous]?.isEmpty == true { pairs[previous] = nil }
        } else {
            pairs[previous]?[next] = .init(count: count, lastDay: today)
        }
    }

    /// The words typed behind `previous`, most used first.
    func following(_ previous: String, today: Int) -> [(String, Double)] {
        guard let followers = pairs[previous] else { return [] }
        return followers.map { ($0.key, UserWordModel.decayed($0.value, today: today)) }
            .sorted { $0.1 != $1.1 ? $0.1 > $1.1 : $0.0 < $1.0 }
    }

    mutating func keep(_ spelling: String, remember: Bool) {
        guard UserBigrams.isStorableSpelling(spelling) else { return }
        guard remember else {
            keptForNow.insert(spelling)
            return
        }
        guard !keptSet.contains(spelling) else { return }
        let times = (refusals[spelling] ?? 0) + 1
        guard times >= UserBigrams.refusalsToKeep else {
            refusals[spelling] = times
            refusedForNow.insert(spelling)
            return
        }
        refusals[spelling] = nil
        refusedForNow.remove(spelling)
        keptSet.insert(spelling)
        kept.append(spelling)
        if kept.count > UserBigrams.keptCapacity { keptSet.remove(kept.removeFirst()) }
    }

    func isKept(_ spelling: String) -> Bool {
        keptSet.contains(spelling) || keptForNow.contains(spelling) || refusedForNow.contains(spelling)
    }

    /// The keyboard went away: what was left alone only for now is corrected again.
    mutating func endSession() {
        keptForNow = []
        refusedForNow = []
    }

    mutating func clear() {
        pairs = [:]
        kept = []
        keptSet = []
        keptForNow = []
        refusals = [:]
        refusedForNow = []
        size = 0
    }

    /// Drops faded pairs and, above the capacity, the least used ones.
    mutating func compact(today: Int) {
        var all: [(String, String, Double)] = []
        for (previous, followers) in pairs {
            for (next, entry) in followers {
                let count = UserWordModel.decayed(entry, today: today)
                if count >= UserWordModel.minScore { all.append((previous, next, count)) }
            }
        }
        if all.count > capacity {
            all.sort { $0.2 > $1.2 }
            all.removeSubrange(capacity...)
        }
        pairs = [:]
        for (previous, next, count) in all { pairs[previous, default: [:]][next] = .init(count: count, lastDay: today) }
        size = all.count
    }

    func serialize() -> String {
        var out = UserWordModel.header + "\n"
        for (previous, followers) in pairs {
            for (next, entry) in followers {
                out += "b\t\(previous)\t\(next)\t\((entry.count * 1000).rounded() / 1000)\t\(entry.lastDay)\n"
            }
        }
        for spelling in kept { out += "k\t\(spelling)\n" }
        return out
    }

    mutating func load(_ text: String, today: Int) {
        clear()
        let lines = text.split(separator: "\n", omittingEmptySubsequences: false)
        guard lines.first.map(String.init) == UserWordModel.header else { return }
        for line in lines.dropFirst() {
            let parts = line.split(separator: "\t", omittingEmptySubsequences: false).map(String.init)
            if parts.count == 2, parts[0] == "k" {
                keep(parts[1], remember: true)
            } else if parts.count == 5, parts[0] == "b" {
                guard let count = Double(parts[3]), let day = Int(parts[4]), count > 0,
                      UserBigrams.isWord(parts[1]), UserBigrams.isWord(parts[2]) else { continue }
                if pairs[parts[1]]?[parts[2]] == nil { size += 1 }
                pairs[parts[1], default: [:]][parts[2]] = .init(count: count, lastDay: day)
            }
        }
        compact(today: today)
    }

    /// Like `WordRules.isStorable`, but one letter is a word here too (`u`).
    private static func isWord(_ word: String) -> Bool {
        if WordRules.isStorable(word) { return true }
        let scalars = word.unicodeScalars
        return scalars.count == 1 && WordRules.isLatinLetter(scalars.first!)
    }

    private static func isStorableSpelling(_ s: String) -> Bool {
        let scalars = s.unicodeScalars
        return (1...WordTracker.maxTracked).contains(scalars.count)
            && scalars.allSatisfy { WordRules.isLetter($0) || WordRules.isApostrophe($0) }
    }
}
