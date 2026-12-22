import Foundation

/// The built-in word list with the words that follow each word, read from `uz.bin` (the same file the
/// Android app ships; format: SUGGESTIONS_PLAN.md, written by `tools/lexicon/build.py`). Immutable, so it
/// can be built on one thread and read on another. Mirrors `Lexicon.kt`.
///
/// A word is known by its id, its place in the list, which is sorted by the lower-case spelling in UTF-16
/// order: all words with one prefix are neighbours.
///
/// The extension's memory is limited: the file stays mapped (its pages are clean and can be dropped by the
/// system), the words as shown are decoded from it only when asked for, and only the lower-case spellings
/// and the numbers are copied into flat arrays. No 60 000 `String`s.
final class Lexicon {

    enum FormatError: Error { case invalid(String) }

    static let resourceName = "uz"
    static let resourceExtension = "bin"
    static let foreignResourceName = "foreign"

    private static let magic: UInt32 = 0x584C_5A55 // "UZLX", little-endian
    private static let version: UInt16 = 1
    private static let frequencyScale = 2048.0
    private static let headerSize = 20

    private let data: Data
    private let textAt: Int
    /// Byte offsets of the words in the text block.
    private let byteStarts: [UInt32]
    /// All words in lower case, back to back, with their offsets.
    private let lower: [UInt16]
    private let starts: [UInt32]
    private let frequencies: [UInt16]
    private let nextStarts: [UInt32]
    private let next: [UInt16]

    /// The counts of all words together.
    let totalCount: Double

    var count: Int { starts.count - 1 }

    /// Parses the file. Throws on anything that is not a whole version 1 file.
    init(data source: Data) throws {
        // Offsets below assume a zero-based buffer.
        let data = source.startIndex == 0 ? source : Data(source)
        let size = data.count
        guard size >= Lexicon.headerSize else { throw FormatError.invalid("not a lexicon") }

        var byteStarts: [UInt32] = []
        var lower: [UInt16] = []
        var starts: [UInt32] = []
        var frequencies: [UInt16] = []
        var nextStarts: [UInt32] = []
        var next: [UInt16] = []
        var textAt = 0
        var total = 0.0

        try data.withUnsafeBytes { (raw: UnsafeRawBufferPointer) throws -> Void in
            let bytes = raw.bindMemory(to: UInt8.self)
            func u16(_ at: Int) -> UInt16 { UInt16(bytes[at]) | UInt16(bytes[at + 1]) << 8 }
            func u32(_ at: Int) -> UInt32 { UInt32(u16(at)) | UInt32(u16(at + 2)) << 16 }

            guard u32(0) == Lexicon.magic else { throw FormatError.invalid("not a lexicon") }
            guard u16(4) == Lexicon.version else { throw FormatError.invalid("unknown lexicon version") }
            let words = Int(u32(8))
            let textBytes = Int(u32(12))
            let bigrams = Int(u32(16))
            guard words <= 0xFFFF, textBytes <= size, bigrams <= size,
                  size == Lexicon.headerSize + words * 4 + textBytes + bigrams * 2 else {
                throw FormatError.invalid("truncated lexicon")
            }

            let lengthsAt = Lexicon.headerSize
            textAt = lengthsAt + words
            byteStarts = [UInt32](repeating: 0, count: words + 1)
            starts = [UInt32](repeating: 0, count: words + 1)
            lower.reserveCapacity(textBytes)
            var offset = 0
            for id in 0..<words {
                var left = Int(bytes[lengthsAt + id])
                guard offset + left <= textBytes else { throw FormatError.invalid("bad word length") }
                while left > 0 {
                    let lead = bytes[textAt + offset]
                    var scalar: UInt32
                    if lead < 0x80 {
                        scalar = UInt32(lead)
                        offset += 1
                        left -= 1
                    } else {
                        // The alphabet needs one- and two-byte sequences only (ö ğ ş ç ʼ).
                        guard lead >= 0xC2, lead < 0xE0, left >= 2 else { throw FormatError.invalid("unexpected character") }
                        scalar = UInt32(lead & 0x1F) << 6 | UInt32(bytes[textAt + offset + 1] & 0x3F)
                        offset += 2
                        left -= 2
                    }
                    lower.append(Lexicon.lowercased(scalar))
                }
                byteStarts[id + 1] = UInt32(offset)
                starts[id + 1] = UInt32(lower.count)
            }
            guard offset == textBytes else { throw FormatError.invalid("bad word length") }

            let frequencyAt = textAt + textBytes
            frequencies = [UInt16](repeating: 0, count: words)
            for id in 0..<words {
                frequencies[id] = u16(frequencyAt + id * 2)
                total += exp(Double(frequencies[id]) / Lexicon.frequencyScale)
            }
            let countsAt = frequencyAt + words * 2
            nextStarts = [UInt32](repeating: 0, count: words + 1)
            for id in 0..<words {
                nextStarts[id + 1] = nextStarts[id] + UInt32(bytes[countsAt + id])
            }
            guard Int(nextStarts[words]) == bigrams else { throw FormatError.invalid("bigram counts do not add up") }
            let nextAt = countsAt + words
            next = [UInt16](repeating: 0, count: bigrams)
            for i in 0..<bigrams {
                next[i] = u16(nextAt + i * 2)
                guard Int(next[i]) < words else { throw FormatError.invalid("bad word id") }
            }
        }

        self.data = data
        self.textAt = textAt
        self.byteStarts = byteStarts
        self.lower = lower
        self.starts = starts
        self.frequencies = frequencies
        self.nextStarts = nextStarts
        self.next = next
        self.totalCount = max(total, 1)
    }

    private static func lowercased(_ scalar: UInt32) -> UInt16 {
        if scalar < 0x80 {
            return UInt16(scalar >= 65 && scalar <= 90 ? scalar + 32 : scalar)
        }
        guard let value = Unicode.Scalar(scalar),
              value.properties.changesWhenLowercased,
              let mapped = value.properties.lowercaseMapping.unicodeScalars.first,
              mapped.value <= 0xFFFF else { return UInt16(scalar) }
        return UInt16(mapped.value)
    }

    /// The word as it is written, capital included.
    func word(_ id: Int) -> String {
        let from = textAt + Int(byteStarts[id])
        let to = textAt + Int(byteStarts[id + 1])
        return String(decoding: data[from..<to], as: UTF8.self)
    }

    /// Larger means more frequent; the scale is logarithmic (`ln(count) × 2048`).
    func frequency(_ id: Int) -> Int { Int(frequencies[id]) }

    /// How often the word was seen in the corpus the list was built from.
    func occurrences(_ id: Int) -> Double { exp(Double(frequencies[id]) / Lexicon.frequencyScale) }

    /// The id of `word` (lower case, tutuq), or nil.
    func find(_ word: String) -> Int? {
        let key = Array(word.utf16)
        let at = lowerBound(key)
        return at < count && length(at) == key.count && starts(at, with: key) ? at : nil
    }

    func contains(_ word: String) -> Bool { find(word) != nil }

    /// English words the old-to-new rule would change (`shop`, `machine`, `don't`): lower case, apostrophes as
    /// `'`. Read with the list from `foreign.txt` (`tools/lexicon/foreign.py`); set once, before the lexicon is
    /// handed out.
    var foreign: Set<String> = []

    /// True when the lexicon knows a word that is, or starts with, `prefix` (lower case, tutuq).
    func knowsStart(_ prefix: String) -> Bool {
        let key = Array(prefix.utf16)
        let at = lowerBound(key)
        return at < count && starts(at, with: key)
    }

    /// The ids of the up to `limit` most frequent words that start with `prefix` (lower case), best first.
    func completions(_ prefix: String, limit: Int) -> [Int] {
        let key = Array(prefix.utf16)
        guard !key.isEmpty, limit > 0 else { return [] }
        var best: [Int] = []
        best.reserveCapacity(limit + 1)
        var id = lowerBound(key)
        while id < count, starts(id, with: key) {
            let weight = frequencies[id]
            if best.count < limit || weight > frequencies[best[best.count - 1]] {
                var at = best.count
                while at > 0, weight > frequencies[best[at - 1]] { at -= 1 }
                best.insert(id, at: at)
                if best.count > limit { best.removeLast() }
            }
            id += 1
        }
        return best
    }

    /// The ids of the words that most often follow word `id`, best first.
    func following(_ id: Int) -> [Int] {
        (Int(nextStarts[id])..<Int(nextStarts[id + 1])).map { Int(next[$0]) }
    }

    /// Lower case as the lexicon keys it.
    static func key(_ word: String) -> String { word.lowercased() }

    private func length(_ id: Int) -> Int { Int(starts[id + 1] - starts[id]) }

    private func starts(_ id: Int, with prefix: [UInt16]) -> Bool {
        guard length(id) >= prefix.count else { return false }
        let from = Int(starts[id])
        for i in 0..<prefix.count where lower[from + i] != prefix[i] { return false }
        return true
    }

    /// The first id whose word is not below `key` in UTF-16 order.
    private func lowerBound(_ key: [UInt16]) -> Int {
        var low = 0
        var high = count
        while low < high {
            let middle = (low + high) / 2
            if isBelow(middle, key) { low = middle + 1 } else { high = middle }
        }
        return low
    }

    private func isBelow(_ id: Int, _ key: [UInt16]) -> Bool {
        let from = Int(starts[id])
        let length = length(id)
        for i in 0..<min(length, key.count) where lower[from + i] != key[i] {
            return lower[from + i] < key[i]
        }
        return length < key.count
    }
}
