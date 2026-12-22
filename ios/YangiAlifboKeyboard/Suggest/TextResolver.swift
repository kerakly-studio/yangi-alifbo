import Foundation

/// What a resolver is asked about: the word in front of the caret, as typed, and `before`, the text in front of
/// the caret (a calculator reads its expression from it).
struct TextContext {
    var word: String
    var before = ""
}

/// The text a separator puts in place of what was typed. `display` is what the bar shows, `insert` what
/// goes into the text, `replaces` how many characters in front of the caret it takes away (the typed word
/// today; a whole expression for a calculator later).
struct Resolution: Equatable {
    var display: String
    var insert: String
    var replaces: Int
    var kind: Suggestion.Kind
    /// A shorter text that may stand in the same place instead of `insert` (a calculator's bare result).
    var alternative: String?
    /// What was in the text, as written, when that is more than the word.
    var source: String?
}

/// Turns the text in front of the caret into a `Resolution`, or nil when it has nothing to offer.
protocol TextResolver {
    /// True when a separator may put the result in place by itself; false when it is only offered.
    var auto: Bool { get }
    func resolve(_ context: TextContext) -> Resolution?
}

extension TextResolver {
    var auto: Bool { true }
}

/// The user's shortcuts. They are asked first, so a shortcut like "shk" works before any alphabet conversion.
struct AbbreviationResolver: TextResolver {
    let find: (String) -> Abbreviation?

    func resolve(_ context: TextContext) -> Resolution? {
        guard let entry = find(context.word) else { return nil }
        let text = AbbreviationStore.cased(entry.phrase, typed: context.word)
        return Resolution(display: text, insert: text, replaces: context.word.count, kind: .abbreviation)
    }
}

/// The old → new alphabet conversion of `UzTransliterator`, through the engine's rules.
struct TransliterationResolver: TextResolver {
    let correction: (String) -> String?

    func resolve(_ context: TextContext) -> Resolution? {
        guard let other = correction(context.word) else { return nil }
        return Resolution(display: other, insert: other, replaces: context.word.count, kind: .correction)
    }
}

/// A calculation closed by `=`: `54-34=` offers `54-34=20` and `20`. Never put in by itself (`auto` is false):
/// the user taps what they want, or goes on typing.
struct CalculatorResolver: TextResolver {
    var auto: Bool { false }

    func resolve(_ context: TextContext) -> Resolution? {
        guard let outcome = Calculator.resolve(context.before) else { return nil }
        // "54 - 34 =" is answered "54 - 34 = 20"; "54-34=" is answered "54-34=20".
        let gap = outcome.expression.contains(where: { $0 == " " || $0 == "\u{00A0}" }) ? " " : ""
        let text = outcome.expression + gap + outcome.result
        return Resolution(display: text, insert: text, replaces: outcome.expression.count, kind: .calculator,
                          alternative: outcome.result, source: outcome.expression)
    }
}

/// What may stand in the toolbar's middle in place of the letters while the strip is not on screen: only a
/// result of a resolver (a shortcut's text, a calculation), never a word suggestion.
enum ToolbarResults {
    static func only(_ bar: SuggestionBar) -> SuggestionBar {
        guard let kind = bar.middle?.kind, kind == .abbreviation || kind == .calculator else { return .empty }
        return bar
    }
}
