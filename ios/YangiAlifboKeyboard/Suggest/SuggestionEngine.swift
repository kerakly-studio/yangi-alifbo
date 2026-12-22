import Foundation

/// What the user has typed before, as the suggestions need it. Words are lower case, tutuq.
protocol UserWords: AnyObject {
    /// How often `word` was typed, aged; 0 when never.
    func count(_ word: String) -> Double
    /// The typed words that start with `prefix`, most used first, with their counts.
    func completions(_ prefix: String, limit: Int) -> [(String, Double)]
    /// The words typed behind `previous`, most used first, with their counts.
    func following(_ previous: String) -> [(String, Double)]
    /// The user took a correction of this spelling back: it is never replaced again.
    func isKept(_ spelling: String) -> Bool
}

/// One slot of the suggestion bar.
struct Suggestion: Equatable {
    enum Kind: Equatable {
        /// A word that completes or follows what was typed.
        case word
        /// The spelling exactly as typed.
        case typed
        /// The new-alphabet spelling that a separator would put in place of the typed one.
        case correction
        /// The original spelling of a word that was just replaced.
        case revert
        /// The text a user's shortcut stands for.
        case abbreviation
        /// A calculation worked out: the whole line with its result, or the result alone.
        case calculator
        /// What stood in the text before it was replaced, as written and without quotes: a calculation's `54-34=`.
        case source
    }

    var text: String
    var kind: Kind

    init(_ text: String, _ kind: Kind = .word) {
        self.text = text
        self.kind = kind
    }
}

/// The three slots of the bar, the best one in the middle; `emphasised` draws the middle one bold.
struct SuggestionBar: Equatable {
    static let slotCount = 3
    static let empty = SuggestionBar()

    var left: Suggestion?
    var middle: Suggestion?
    var right: Suggestion?
    var emphasised = false

    var isEmpty: Bool { left == nil && middle == nil && right == nil }
    var slots: [Suggestion?] { [left, middle, right] }

    /// `words` best first: the best goes to the middle, the next to the left.
    static func ofRanked(_ words: [Suggestion]) -> SuggestionBar {
        SuggestionBar(left: words.count > 1 ? words[1] : nil,
                      middle: words.first,
                      right: words.count > 2 ? words[2] : nil)
    }
}

/// Completions, next words and the old → new alphabet correction, from the built-in `Lexicon` and the
/// user's own words, which count for more (mirrors `SuggestionEngine.kt`). One thread.
final class SuggestionEngine {

    /// Candidates taken from each source before they are ranked together.
    private static let candidates = 8
    /// One use of a word by this user weighs as much as this many occurrences per million.
    private static let userWeight = 150.0
    /// Below this (aged) count, something only the user has written is not offered.
    static let userOnlyMin = 1.5

    private let lexicon: () -> Lexicon?
    private weak var user: UserWords?
    private let abbreviations: (String) -> Abbreviation?

    /// - Parameter lexicon: nil until the file is read; there are no suggestions before that.
    /// - Parameter abbreviations: the user's shortcuts; none by default.
    init(lexicon: @escaping () -> Lexicon?, user: UserWords? = nil,
         abbreviations: @escaping (String) -> Abbreviation? = { _ in nil }) {
        self.lexicon = lexicon
        self.user = user
        self.abbreviations = abbreviations
    }

    /// What a separator puts in place of `typed`: the user's shortcut first, so that a shortcut such as `shk`
    /// is not turned into new letters first, then the alphabet conversion. `alphabet: false` leaves that
    /// second resolver out.
    func resolve(_ typed: String, alphabet: Bool = true) -> Resolution? {
        let context = TextContext(word: typed)
        if let found = AbbreviationResolver(find: abbreviations).resolve(context) { return found }
        guard alphabet else { return nil }
        return TransliterationResolver(correction: correction).resolve(context)
    }

    /// What is on offer in front of the caret and is never put in by itself: a calculation ending in `=`.
    func offer(_ before: String) -> Resolution? {
        CalculatorResolver().resolve(TextContext(word: "", before: before))
    }

    private func isKept(_ spelling: String) -> Bool { user?.isKept(spelling) ?? false }

    /// The spelling a separator puts in place of `typed`, or nil when there is nothing to convert.
    ///
    /// The owner's rule (2026-12-12): a word with `sh ch o' g'` (or an apostrophe inside it) is always written
    /// in the new letters. Neither the lexicon nor an earlier backspace decides it; the lexicon only gives the
    /// word its capital (`toshkent` → `Toşkent`). Taking a correction back with backspace right away still
    /// works, for that once (`SuggestionController`).
    func correction(_ typed: String) -> String? {
        guard !typed.isEmpty, !SuggestionEngine.endsWithQuote(typed) else { return nil }
        let converted = UzTransliterator.convert(typed)
        if converted.unicodeScalars.elementsEqual(typed.unicodeScalars) { return nil }
        if let words = lexicon(), let id = words.find(Lexicon.key(converted)) {
            return SuggestionEngine.cased(words.word(id), like: converted)
        }
        return converted
    }

    /// What stands in the text while `raw` is being typed: `correction` applied key by key. A closing quote
    /// at the end stays as typed and only the word in front of it is converted.
    func live(_ raw: String) -> String {
        if raw.isEmpty { return raw }
        if SuggestionEngine.endsWithQuote(raw) {
            var scalars = Array(raw.unicodeScalars)
            let mark = String(scalars: [scalars.removeLast()])
            return live(String(scalars: scalars)) + mark
        }
        return correction(raw) ?? raw
    }

    /// For `TypingLog`: why `correction` gave what it gave for `typed`.
    func reason(_ typed: String) -> String {
        if typed.isEmpty { return "empty" }
        if SuggestionEngine.endsWithQuote(typed) { return "closing-quote" }
        let converted = UzTransliterator.convert(typed)
        if converted.unicodeScalars.elementsEqual(typed.unicodeScalars) { return "nothing-to-convert" }
        if let words = lexicon(), words.find(Lexicon.key(converted)) != nil { return "converted-known-word" }
        return "converted"
    }

    /// `typed` as the foreign list writes it: lower case, every apostrophe a plain `'`.
    static func plain(_ typed: String) -> String {
        String(scalars: Lexicon.key(typed).unicodeScalars.map { WordRules.isApostrophe($0) ? "'" : $0 })
    }

    /// The bar for a shortcut that `typed` is, or nil.
    func shortcutBar(_ typed: String) -> SuggestionBar? {
        guard let found = AbbreviationResolver(find: abbreviations).resolve(TextContext(word: typed)) else { return nil }
        return SuggestionBar(left: Suggestion(typed, .typed), middle: Suggestion(found.display, .abbreviation),
                             right: nil, emphasised: true)
    }

    /// The bar while `typed` is being written.
    /// - Parameter autoCorrect: a separator would apply the correction: the bar then shows it in bold.
    func forTyped(_ typed: String, autoCorrect: Bool) -> SuggestionBar {
        guard !typed.isEmpty else { return .empty }
        // A shortcut is replaced whatever the other switches say: its text stands in the middle, in bold.
        if let bar = shortcutBar(typed) { return bar }
        guard let words = lexicon() else { return .empty }
        if typed.unicodeScalars.count > 1, SuggestionEngine.endsWithQuote(typed), !leadsOn(words, typed) {
            return quoted(typed)
        }
        let converted = UzTransliterator.convert(typed)
        let prefix = lookup(converted)
        let exact = words.find(prefix).map { SuggestionEngine.cased(words.word($0), like: converted) }
        let completions = completions(words, prefix: prefix)
            .map { SuggestionEngine.cased($0, like: converted) }
            .filter { $0 != exact }

        if !converted.unicodeScalars.elementsEqual(typed.unicodeScalars) {
            let correction = correction(typed)
            let best = correction.map { Suggestion($0, .correction) }
                ?? Suggestion(exact ?? completions.first ?? converted)
            let other = completions.first { $0 != best.text }
            return SuggestionBar(left: Suggestion(typed, .typed),
                                 middle: best,
                                 right: other.map { Suggestion($0) },
                                 emphasised: autoCorrect && correction != nil)
        }
        // A word that is already whole stays in the middle; the completions go around it.
        let known = exact != nil || (user?.count(prefix) ?? 0) >= SuggestionEngine.userOnlyMin
        let ranked = (known ? [typed] : []) + completions.filter { $0 != typed }
        return SuggestionBar.ofRanked(ranked.prefix(SuggestionBar.slotCount).map { Suggestion($0) })
    }

    /// Some word is, or starts with, `typed`: its last apostrophe is on the way into a word (`ma'`).
    private func leadsOn(_ words: Lexicon, _ typed: String) -> Bool {
        let prefix = lookup(UzTransliterator.convert(typed))
        return words.find(prefix) != nil || !completions(words, prefix: prefix).isEmpty
    }

    /// `typed` ends in a closing quote: the bar is the word's in front of it, the quote kept.
    private func quoted(_ typed: String) -> SuggestionBar {
        var scalars = Array(typed.unicodeScalars)
        let mark = String(scalars: [scalars.removeLast()])
        var bar = forTyped(String(scalars: scalars), autoCorrect: false)
        if bar.isEmpty { return SuggestionBar(left: Suggestion(typed, .typed)) }
        func marked(_ s: Suggestion?) -> Suggestion? { s.map { Suggestion($0.text + mark, $0.kind) } }
        bar.left = marked(bar.left)
        bar.middle = marked(bar.middle)
        bar.right = marked(bar.right)
        return bar
    }

    /// The words likely to follow `previous`, best first, at most three.
    func nextWords(_ previous: String) -> [String] {
        guard let words = lexicon() else { return [] }
        let key = lookup(UzTransliterator.convert(previous))
        let typed = lookup(previous)
        var own = user?.following(typed) ?? []
        if key != typed { own += user?.following(key) ?? [] }
        let mine = own.filter { $0.1 >= SuggestionEngine.userOnlyMin }
            .sorted { $0.1 > $1.1 }
            .map { display(words, modern(words, $0.0)) }
        let builtIn = words.find(key).map { words.following($0).map { words.word($0) } } ?? []
        var seen: Set<String> = []
        let unique = (mine + builtIn).filter { seen.insert(Lexicon.key($0)).inserted }
        return Array(unique.prefix(SuggestionBar.slotCount))
    }

    /// Words starting with `prefix`, best first, without the prefix itself.
    private func completions(_ words: Lexicon, prefix: String) -> [String] {
        guard !prefix.isEmpty else { return [] }
        var order: [String] = []
        var scores: [String: Double] = [:]
        func put(_ word: String, _ score: Double) {
            if scores[word] == nil { order.append(word) }
            scores[word] = score
        }
        for id in words.completions(prefix, limit: SuggestionEngine.candidates) {
            put(Lexicon.key(words.word(id)), perMillion(words, id))
        }
        for (spelling, count) in user?.completions(prefix, limit: SuggestionEngine.candidates) ?? [] {
            let word = modern(words, spelling)
            let id = words.find(word)
            // A word only the user knows must have been typed twice: once may be a typo.
            if id == nil, count < SuggestionEngine.userOnlyMin { continue }
            let base = scores[word] ?? id.map { perMillion(words, $0) } ?? 0
            put(word, base + SuggestionEngine.userWeight * count)
        }
        order.removeAll { $0 == prefix }
        // Stable: equal scores keep the order in which they came.
        return order.enumerated()
            .sorted { scores[$0.element]! != scores[$1.element]! ? scores[$0.element]! > scores[$1.element]! : $0.offset < $1.offset }
            .prefix(SuggestionBar.slotCount)
            .map { display(words, $0.element) }
    }

    /// A user word written in the old alphabet is offered in the new one when that is a known word.
    private func modern(_ words: Lexicon, _ spelling: String) -> String {
        if words.contains(spelling) || isKept(spelling) { return spelling }
        let converted = Lexicon.key(UzTransliterator.convert(spelling))
        return words.contains(converted) ? converted : spelling
    }

    private func display(_ words: Lexicon, _ key: String) -> String {
        words.find(key).map { words.word($0) } ?? key
    }

    private func perMillion(_ words: Lexicon, _ id: Int) -> Double {
        words.occurrences(id) * 1_000_000 / words.totalCount
    }

    /// The lexicon's spelling of what stands in the text: lower case, one kind of apostrophe.
    private func lookup(_ text: String) -> String {
        let key = Lexicon.key(text)
        guard key.unicodeScalars.contains(where: WordRules.isApostrophe) else { return key }
        return String(scalars: key.unicodeScalars.map { WordRules.isApostrophe($0) ? WordRules.tutuq : $0 })
    }

    /// A word that ends in an apostrophe that is not part of `o'` / `g'`: a closing quote.
    private static func endsWithQuote(_ word: String) -> Bool {
        let scalars = Array(word.unicodeScalars)
        guard let last = scalars.last, WordRules.isApostrophe(last) else { return false }
        guard scalars.count > 1 else { return true }
        return !["o", "O", "g", "G"].contains(scalars[scalars.count - 2])
    }

    /// `word` as the lexicon writes it, in the case `like` was typed: all capitals stay all capitals, a
    /// leading capital stays, and lower case keeps the lexicon's own capital (`toshkent` → `Toşkent`).
    static func cased(_ word: String, like: String) -> String {
        let letters = like.unicodeScalars.filter {
            WordRules.isLetter($0) && ($0.properties.isUppercase || $0.properties.isLowercase)
                && $0.properties.generalCategory != .modifierLetter
        }
        if letters.count >= 2, letters.allSatisfy({ $0.properties.isUppercase }) { return word.uppercased() }
        if like.unicodeScalars.first?.properties.isUppercase == true { return capitalised(word) }
        return word
    }

    static func capitalised(_ word: String) -> String {
        guard let first = word.first else { return word }
        return String(first).uppercased() + word.dropFirst()
    }
}
