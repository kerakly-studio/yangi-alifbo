import Foundation

/// The arithmetic behind the `=` of a calculation typed into the text: finds the expression in front of the
/// caret and works it out (mirrors `Calculator.kt`). Exact decimals, so `0.1+0.2=` is `0.3`.
///
/// Understood: numbers with a point or a comma, `+ - × ÷ * / %`, brackets and spaces around the signs. A `%`
/// after an operand is a percent: `50%` is 0.5, `a*b%` and `a/b%` use b/100, and `a+b%` / `a-b%` add or take
/// b percent of a (`100+10%` is 110). A `%` between two operands (`10%3`) is no calculation. Anything else, a division by zero or a number of 16 digits or more gives nothing.
enum Calculator {

    /// An expression as written, with its closing `=`, and what it comes to.
    struct Outcome: Equatable {
        let expression: String
        let result: String
    }

    private static let maxLength = 64
    private static let signs: Set<Character> = ["+", "-", "−", "–", "×", "÷", "*", "/", "%"]
    private static let limit = Decimal(sign: .plus, exponent: 15, significand: 1)

    private static func isAllowed(_ c: Character) -> Bool {
        (c.isASCII && c.isNumber) || c == "." || c == "," || c == "(" || c == ")" || c == " " || c == "\u{00A0}"
            || signs.contains(c)
    }

    private static func isSpace(_ c: Character) -> Bool { c == " " || c == "\u{00A0}" }

    /// The calculation that `before` (the text in front of the caret) ends with, or nil.
    static func resolve(_ before: String) -> Outcome? {
        guard before.last == "=" else { return nil }
        let body = Array(before.dropLast())
        var start = body.count
        while start > 0, body.count - start < maxLength, isAllowed(body[start - 1]) { start -= 1 }
        let chunk = Array(body[start...])
        // The longest tail that is a calculation: "Salom. 5+3=" leaves the sentence out.
        for i in chunk.indices {
            if isSpace(chunk[i]) { continue }
            if i > 0, !isSpace(chunk[i - 1]) { continue }
            // A letter right in front makes it part of a name ("x2+3=").
            if i == 0, start > 0, body[start - 1].isLetter { continue }
            let text = String(chunk[i...])
            guard let result = evaluate(text) else { continue }
            return Outcome(expression: text + "=", result: result)
        }
        return nil
    }

    /// `text` worked out and written for the text, or nil when it is no calculation.
    static func evaluate(_ text: String) -> String? {
        guard let tokens = tokens(text) else { return nil }
        let parser = Parser(tokens)
        guard let value = parser.parse(), parser.operations > 0 else { return nil }
        return format(value, comma: text.contains(","))
    }

    /// `value` as a short number: no trailing zeros, ten significant digits of a fraction.
    static func format(_ value: Decimal, comma: Bool) -> String? {
        if abs(value) >= limit { return nil }
        var number = value
        var whole = Decimal()
        NSDecimalRound(&whole, &number, 0, .down)
        if whole != number {
            let magnitude = abs(NSDecimalNumber(decimal: number).doubleValue)
            let exponent = Int(floor(log10(magnitude)))
            var rounded = Decimal()
            NSDecimalRound(&rounded, &number, 9 - exponent, .plain)
            number = rounded
        }
        if number == 0 { number = 0 }
        let text = NSDecimalNumber(decimal: number).description(withLocale: Locale(identifier: "en_US_POSIX"))
        return comma ? text.replacingOccurrences(of: ".", with: ",") : text
    }

    private enum Token: Equatable {
        case num(Decimal)
        case sign(Character)
        case open
        case close
    }

    private static func tokens(_ text: String) -> [Token]? {
        let chars = Array(text)
        var out: [Token] = []
        var i = 0
        func isDigit(_ c: Character) -> Bool { c.isASCII && c.isNumber }
        while i < chars.count {
            let c = chars[i]
            if isSpace(c) {
                i += 1
            } else if isDigit(c) || c == "." || c == "," {
                let begin = i
                while i < chars.count, isDigit(chars[i]) { i += 1 }
                if i < chars.count, chars[i] == "." || chars[i] == "," {
                    i += 1
                    let fraction = i
                    while i < chars.count, isDigit(chars[i]) { i += 1 }
                    if i == fraction { return nil }
                }
                let digits = String(chars[begin..<i]).replacingOccurrences(of: ",", with: ".")
                guard let value = Decimal(string: digits, locale: Locale(identifier: "en_US_POSIX")) else { return nil }
                out.append(.num(value))
            } else if c == "(" {
                out.append(.open); i += 1
            } else if c == ")" {
                out.append(.close); i += 1
            } else if signs.contains(c) {
                switch c {
                case "−", "–": out.append(.sign("-"))
                case "×": out.append(.sign("*"))
                case "÷": out.append(.sign("/"))
                default: out.append(.sign(c))
                }
                i += 1
            } else {
                return nil
            }
        }
        return out
    }

    private final class Parser {
        private let tokens: [Token]
        private var at = 0
        /// The term just parsed is one operand with a percent sign (`10%`), nothing multiplied or divided with it.
        private var barePercent = false
        /// How many operators there were; a signed number alone is no calculation.
        private(set) var operations = 0
        private struct Failure: Error {}

        init(_ tokens: [Token]) { self.tokens = tokens }

        func parse() -> Decimal? {
            do {
                let value = try sum(0)
                return at == tokens.count ? value : nil
            } catch {
                return nil
            }
        }

        private func peek(_ offset: Int = 0) -> Token? { tokens.indices.contains(at + offset) ? tokens[at + offset] : nil }

        private func sign(_ offset: Int = 0) -> Character? {
            if case .sign(let c)? = peek(offset) { return c }
            return nil
        }

        private func startsOperand(_ offset: Int) -> Bool {
            switch peek(offset) {
            case .num?, .open?: return true
            default: return false
            }
        }

        private func checked(_ value: Decimal) throws -> Decimal {
            if abs(value) >= Calculator.limit || value.isNaN { throw Failure() }
            return value
        }

        private func sum(_ depth: Int) throws -> Decimal {
            var value = try product(depth)
            while let op = sign(), op == "+" || op == "-" {
                at += 1
                operations += 1
                var right = try product(depth)
                // "100+10%" is 100 plus ten percent of it.
                if barePercent { right = value * right }
                value = try checked(op == "+" ? value + right : value - right)
            }
            return value
        }

        private func product(_ depth: Int) throws -> Decimal {
            barePercent = false
            var value = try unary(depth)
            while let op = sign() {
                switch op {
                case "*":
                    barePercent = false
                    at += 1
                    operations += 1
                    value = try checked(value * unary(depth))
                case "/":
                    barePercent = false
                    at += 1
                    operations += 1
                    let right = try unary(depth)
                    if right == 0 { throw Failure() }
                    value = try checked(value / right)
                case "%":
                    // Between two operands there is no meaning for it: not a calculation. (A percent was taken by `postfix`.)
                    throw Failure()
                default:
                    return value
                }
            }
            return value
        }

        private func unary(_ depth: Int) throws -> Decimal {
            if let op = sign(), op == "-" || op == "+" {
                at += 1
                let value = try unary(depth)
                return op == "-" ? -value : value
            }
            return try postfix(depth)
        }

        private func postfix(_ depth: Int) throws -> Decimal {
            var value = try primary(depth)
            while sign() == "%", !startsOperand(1) {
                at += 1
                operations += 1
                value = value / 100
                barePercent = true
            }
            return value
        }

        private func primary(_ depth: Int) throws -> Decimal {
            guard depth < 16, let token = peek() else { throw Failure() }
            at += 1
            switch token {
            case .num(let value):
                return try checked(value)
            case .open:
                let value = try sum(depth + 1)
                guard peek() == .close else { throw Failure() }
                at += 1
                return value
            default:
                throw Failure()
            }
        }
    }
}
