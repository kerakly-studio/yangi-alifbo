import Foundation

protocol WordTrackerListener: AnyObject {
    /// A finished word, normalised (lower case, tutuq).
    func onWord(_ word: String)
    /// A word that was reported earlier was taken back (deleted soon after typing).
    func onWordUndone(_ word: String)
    /// The word just reported by `onWord` was typed behind `previous`, with only spaces between.
    func onPair(_ previous: String, _ word: String)
}

extension WordTrackerListener {
    func onPair(_ previous: String, _ word: String) {}
}

/// Follows the word being typed and reports each finished word (mirrors `WordTracker.kt`).
///
/// It only ever sees what the keyboard itself types. Anything else that changes the text (paste, caret
/// jump, another app) must call `invalidate` or `resync`; until a separator is typed the prefix is then
/// unknown and the word is not learned. A word is learned only when it was typed key by key from its first
/// letter to the separator that closed it, so editing an old word never feeds the model.
final class WordTracker {

    /// A word taken back within this long is forgotten again.
    static let undoWindow: TimeInterval = 5
    /// Longer words are not followed (and never learned).
    static let maxTracked = 32
    private static let rateWindow: TimeInterval = 60
    private static let rateLimit = 5
    private static let recentCapacity = 32

    private weak var listener: WordTrackerListener?
    private let clock: () -> TimeInterval

    /// False while the field or language must not be followed; everything is dropped.
    var isEnabled = true {
        didSet { if isEnabled != oldValue { invalidate() } }
    }

    private var buffer: [Unicode.Scalar] = []
    /// The same letters as they stand in the text: with their case and their own apostrophes.
    private var raw: [Unicode.Scalar] = []

    /// The finished word in front of the current one, normalised, while only plain spaces stand between
    /// them; nil otherwise. The next-word suggestions hang on it.
    private(set) var previous: String?
    private var lastPrevious: String?
    private var lastLearned: String?
    private var lastRaw: [Unicode.Scalar] = []
    /// The text in front of the caret is not known (until the next separator).
    private var unknown = true
    /// The word started with something that is not a letter (a digit): never learned, no prefix.
    private var poisoned = false
    /// The whole word was typed by us from a known word start.
    private var learnable = false
    private var reopenedFrom: String?
    private var reopenedAt: TimeInterval = 0
    private var lastWord: String?
    private var lastWordAt: TimeInterval = 0
    private var reopenable = false
    private var recent: [(word: String, at: TimeInterval)] = []

    init(listener: WordTrackerListener? = nil,
         clock: @escaping () -> TimeInterval = { Date().timeIntervalSinceReferenceDate }) {
        self.listener = listener
        self.clock = clock
    }

    /// The letters typed so far in the current word, normalised; `""` at a word start; nil when unknown.
    var prefix: String? {
        !isEnabled || unknown || poisoned ? nil : String(scalars: buffer)
    }

    /// The current word exactly as typed; nil in the same cases as `prefix`.
    var typed: String? {
        prefix == nil ? nil : String(scalars: raw)
    }

    /// The current word was typed here from its first letter, not found in the text.
    var typedFromStart: Bool { prefix != nil && learnable }

    /// Typed text: the characters of a key, a popup entry, an emoji.
    func onText(_ text: String) {
        guard isEnabled else { return }
        text.precomposedStringWithCanonicalMapping.unicodeScalars.forEach(onScalar)
    }

    /// A plain space typed by the space key.
    func onSpace() {
        guard isEnabled else { return }
        separator(plainSpace: true)
    }

    /// Return, or anything else that ends a word.
    func onSeparator() {
        guard isEnabled else { return }
        separator(plainSpace: false)
    }

    /// One backspace press (one user-perceived character).
    func onBackspace() {
        guard isEnabled, !unknown else { return }
        if poisoned {
            invalidate()
        } else if !buffer.isEmpty {
            buffer.removeLast()
            if !raw.isEmpty { raw.removeLast() }
            if buffer.isEmpty {
                if let old = reopenedFrom, reopenedWithinWindow { listener?.onWordUndone(old) }
                reopenedFrom = nil
            }
        } else if reopenable, let word = lastWord, clock() - lastWordAt <= WordTracker.undoWindow {
            buffer = Array(word.unicodeScalars)
            raw = lastRaw
            previous = lastPrevious
            reopenedFrom = word
            reopenedAt = lastWordAt
            learnable = true
            reopenable = false
            lastWord = nil
        } else {
            invalidate()
        }
    }

    /// The whole last word (and the space before the caret) was deleted at once.
    func onDeleteWord() {
        guard isEnabled else { return }
        if reopenable, let word = lastWord, clock() - lastWordAt <= WordTracker.undoWindow {
            listener?.onWordUndone(word)
            startFresh()
        } else if !unknown, !poisoned, !buffer.isEmpty, learnable {
            if let old = reopenedFrom, reopenedWithinWindow { listener?.onWordUndone(old) }
            startFresh()
        } else {
            invalidate()
        }
    }

    /// The current word was replaced in the text by `word` (a correction, or a picked suggestion). From now
    /// on it counts as typed from its start; the separator that follows learns it.
    func replace(_ word: String) {
        guard isEnabled else { return }
        unknown = false
        poisoned = false
        learnable = true
        reopenable = false
        lastWord = nil
        raw = Array(word.unicodeScalars)
        buffer = []
        raw.forEach { appendNormalised($0) }
    }

    /// What the last separator made of a word is taken back: `original` stands in the text in its place,
    /// being typed once more. The caller feeds whatever follows it, as typed.
    func revert(_ original: String) {
        guard isEnabled else { return }
        if let learned = lastLearned { listener?.onWordUndone(learned) }
        lastLearned = nil
        let before = lastPrevious
        replace(original)
        previous = before
    }

    /// The spaces in front of the caret became the end of a sentence: no word leads into the next.
    func endSentence() {
        previous = nil
        reopenable = false
        lastWord = nil
    }

    /// The text changed behind our back: forget everything.
    func invalidate() {
        previous = nil
        lastLearned = nil
        raw = []
        buffer = []
        unknown = true
        poisoned = false
        learnable = false
        reopenedFrom = nil
        reopenable = false
        lastWord = nil
    }

    /// Re-reads the state from the text around the caret. The letters before the caret become the prefix
    /// (never learned); if the caret is inside a word the prefix stays unknown.
    func resync(before beforeText: String, after afterText: String) {
        guard isEnabled else { return }
        invalidate()
        let before = Array(beforeText.precomposedStringWithCanonicalMapping.unicodeScalars)
        let after = Array(afterText.precomposedStringWithCanonicalMapping.unicodeScalars.prefix(2))
        if var next = after.first {
            // An apostrophe behind the caret is inside the word only when a letter follows it.
            if WordRules.isApostrophe(next), after.count > 1 { next = after[1] }
            if WordRules.isLetterOrDigit(next) { return }
        }
        var start = before.count
        while start > 0 {
            let c = before[start - 1]
            if WordRules.isDigit(c) { return }
            if WordRules.isApostrophe(c) {
                // An apostrophe behind a letter belongs to the word (`o'`); in front of one it is a quote.
                if start - 1 > 0, WordRules.isLetter(before[start - 2]) {
                    start -= 1
                    continue
                }
                break
            }
            if !WordRules.isLetter(c) { break }
            start -= 1
            if before.count - start > WordTracker.maxTracked { return }
        }
        let run = Array(before[start...])
        var front = start
        if run.isEmpty {
            while front > 0, WordRules.isApostrophe(before[front - 1]) { front -= 1 }
        }
        previous = wordBeforeSpaces(before, end: front)
        raw = run
        buffer = []
        run.forEach { appendNormalised($0) }
        unknown = false
        learnable = buffer.isEmpty
    }

    // MARK: - Internals

    /// The word that ends where the spaces in front of `end` begin, normalised; nil when there is none.
    private func wordBeforeSpaces(_ text: [Unicode.Scalar], end: Int) -> String? {
        var stop = end
        while stop > 0, text[stop - 1] == " " { stop -= 1 }
        if stop == end { return nil }
        var start = stop
        while start > 0, WordRules.isLetter(text[start - 1]) || WordRules.isApostrophe(text[start - 1]) { start -= 1 }
        // Cut off by the window, or glued to a digit: not a whole word.
        if start == stop || (start == 0 && text.count > WordTracker.maxTracked) { return nil }
        if start > 0, WordRules.isDigit(text[start - 1]) { return nil }
        var word: [Unicode.Scalar] = []
        for c in text[start..<stop] {
            if WordRules.isApostrophe(c) {
                word.append(WordRules.tutuq)
            } else {
                word.append(contentsOf: c.properties.lowercaseMapping.unicodeScalars)
            }
        }
        while word.first == WordRules.tutuq { word.removeFirst() }
        while word.last == WordRules.tutuq { word.removeLast() }
        return word.isEmpty ? nil : String(scalars: word)
    }

    private func onScalar(_ c: Unicode.Scalar) {
        if WordRules.isApostrophe(c) {
            apostrophe(c)
        } else if WordRules.isLetter(c) {
            letter(c)
        } else if WordRules.isDigit(c) {
            noLongerReopenable()
            if !unknown { poisoned = true }
        } else {
            separator(plainSpace: c == " ")
        }
    }

    private func letter(_ c: Unicode.Scalar) {
        noLongerReopenable()
        if unknown || poisoned { return }
        appendNormalised(c)
        raw.append(c)
        if buffer.count > WordTracker.maxTracked { invalidate() }
    }

    private func apostrophe(_ c: Unicode.Scalar) {
        noLongerReopenable()
        if unknown || poisoned { return }
        // An apostrophe is part of a word only after a letter; otherwise it is a quote.
        if buffer.isEmpty || buffer.last == WordRules.tutuq {
            separator(plainSpace: false)
        } else {
            buffer.append(WordRules.tutuq)
            raw.append(c)
        }
    }

    private func appendNormalised(_ c: Unicode.Scalar) {
        if WordRules.isApostrophe(c) {
            buffer.append(WordRules.tutuq)
        } else if c == "\u{130}" {
            // The one letter whose full lower case is two characters; Android maps it to a plain `i`.
            buffer.append("i")
        } else {
            buffer.append(contentsOf: c.properties.lowercaseMapping.unicodeScalars)
        }
    }

    private func separator(plainSpace: Bool) {
        let known = !unknown && !poisoned
        var trimmed = known ? buffer : []
        while trimmed.last == WordRules.tutuq { trimmed.removeLast() }
        let word = String(scalars: trimmed)
        let typedAs = raw
        let before = previous
        lastLearned = nil
        let closed = known ? finishWord() : nil
        startFresh()
        if !plainSpace || !known {
            previous = nil
        } else {
            previous = word.isEmpty ? before : word
        }
        lastPrevious = before
        lastRaw = typedAs
        if let closed, plainSpace {
            lastWord = closed
            lastWordAt = clock()
            reopenable = true
        }
    }

    /// Ends the word in the buffer; returns the word that is now counted, if any.
    private func finishWord() -> String? {
        var scalars = buffer
        while scalars.last == WordRules.tutuq { scalars.removeLast() }
        let word = String(scalars: scalars)
        if let old = reopenedFrom {
            if word == old { return old }
            listener?.onWordUndone(old)
            return learn(word) ? word : nil
        }
        if !learnable || word.isEmpty { return nil }
        return learn(word) ? word : nil
    }

    private func learn(_ word: String) -> Bool {
        guard WordRules.isStorable(word) else { return false }
        let now = clock()
        while let first = recent.first, now - first.at > WordTracker.rateWindow { recent.removeFirst() }
        if recent.filter({ $0.word == word }).count >= WordTracker.rateLimit { return false }
        recent.append((word, now))
        if recent.count > WordTracker.recentCapacity { recent.removeFirst() }
        listener?.onWord(word)
        lastLearned = word
        if let previous { listener?.onPair(previous, word) }
        return true
    }

    private func startFresh() {
        buffer = []
        raw = []
        previous = nil
        unknown = false
        poisoned = false
        learnable = true
        reopenedFrom = nil
        reopenable = false
        lastWord = nil
    }

    private func noLongerReopenable() {
        reopenable = false
        lastWord = nil
    }

    private var reopenedWithinWindow: Bool { clock() - reopenedAt <= WordTracker.undoWindow }
}
