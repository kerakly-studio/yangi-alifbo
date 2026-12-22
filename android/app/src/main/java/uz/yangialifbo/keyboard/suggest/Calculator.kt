package uz.yangialifbo.keyboard.suggest

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * The arithmetic behind the `=` of a calculation typed into the text: finds the expression in front of the
 * caret and works it out. Pure Kotlin, exact decimals (so `0.1+0.2=` is `0.3`, not a float's guess).
 *
 * Understood: numbers with a point or a comma, `+ - × ÷ * / %`, brackets and spaces around the signs. A
 * `%` after an operand is a percent: `50%` is 0.5, `a*b%` and `a/b%` use b/100, and `a+b%` / `a-b%` add or
 * take b percent of a (`100+10%` is 110). A `%` between two operands (`10%3`) is no calculation. Anything else, a division by zero or a number of 16 digits or more gives nothing.
 */
object Calculator {

    /** An expression as written, with its closing `=`, and what it comes to. */
    data class Outcome(val expression: String, val result: String)

    private const val MAX_LENGTH = 64
    private const val SIGNS = "+-−–×÷*/%"
    private const val ALLOWED = "0123456789.,()  $SIGNS"
    private val LIMIT = BigDecimal("1E15")
    private val SIGNIFICANT = MathContext(10, RoundingMode.HALF_UP)
    private val DIVISION = MathContext(30, RoundingMode.HALF_UP)

    /** The calculation that [before] (the text in front of the caret) ends with, or null. */
    fun resolve(before: CharSequence): Outcome? {
        if (before.isEmpty() || before.last() != '=') return null
        val body = before.subSequence(0, before.length - 1)
        var start = body.length
        while (start > 0 && body.length - start < MAX_LENGTH && body[start - 1] in ALLOWED) start--
        val chunk = body.substring(start)
        // The longest tail that is a calculation: "Salom. 5+3=" leaves the sentence out.
        for (i in chunk.indices) {
            if (chunk[i] == ' ' || chunk[i] == ' ') continue
            if (i > 0 && chunk[i - 1] != ' ' && chunk[i - 1] != ' ') continue
            // A letter right in front makes it part of a name ("x2+3=").
            if (i == 0 && start > 0 && body[start - 1].isLetter()) continue
            val text = chunk.substring(i)
            val result = evaluate(text) ?: continue
            return Outcome(text + "=", result)
        }
        return null
    }

    /** [text] worked out and written for the text, or null when it is no calculation. */
    fun evaluate(text: String): String? {
        val parser = Parser(tokens(text) ?: return null)
        val value = try {
            parser.parse()
        } catch (_: ArithmeticException) {
            return null
        } catch (_: IllegalArgumentException) {
            return null
        }
        if (parser.operations == 0) return null
        return format(value, comma = ',' in text)
    }

    /** [value] as a short number: no trailing zeros, ten significant digits of a fraction. */
    fun format(value: BigDecimal, comma: Boolean): String? {
        if (value.abs() >= LIMIT) return null
        var number = value.stripTrailingZeros()
        if (number.scale() > 0) number = number.round(SIGNIFICANT).stripTrailingZeros()
        if (number.signum() == 0) number = BigDecimal.ZERO
        val text = number.toPlainString()
        return if (comma) text.replace('.', ',') else text
    }

    private sealed interface Token {
        data class Num(val value: BigDecimal) : Token
        data class Sign(val char: Char) : Token
        data object Open : Token
        data object Close : Token
    }

    private fun tokens(text: String): List<Token>? {
        val out = ArrayList<Token>()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                c == ' ' || c == ' ' -> i++
                c in '0'..'9' || c == '.' || c == ',' -> {
                    val begin = i
                    while (i < text.length && text[i] in '0'..'9') i++
                    if (i < text.length && (text[i] == '.' || text[i] == ',')) {
                        i++
                        val fraction = i
                        while (i < text.length && text[i] in '0'..'9') i++
                        if (i == fraction) return null
                    }
                    val digits = text.substring(begin, i).replace(',', '.')
                    out += Token.Num(digits.toBigDecimalOrNull() ?: return null)
                }
                c == '(' -> { out += Token.Open; i++ }
                c == ')' -> { out += Token.Close; i++ }
                c in SIGNS -> {
                    out += Token.Sign(
                        when (c) {
                            '−', '–' -> '-'
                            '×' -> '*'
                            '÷' -> '/'
                            else -> c
                        },
                    )
                    i++
                }
                else -> return null
            }
        }
        return out
    }

    private class Parser(private val tokens: List<Token>) {
        private var at = 0

        /** The term just parsed is one operand with a percent sign (`10%`), nothing multiplied or divided with it. */
        private var barePercent = false

        /** How many operators there were; a signed number alone is no calculation. */
        var operations = 0
            private set

        fun parse(): BigDecimal {
            val value = sum(0)
            require(at == tokens.size)
            return value
        }

        private fun peek(offset: Int = 0): Token? = tokens.getOrNull(at + offset)

        private fun sign(offset: Int = 0): Char? = (peek(offset) as? Token.Sign)?.char

        private fun checked(value: BigDecimal): BigDecimal {
            if (value.abs() >= LIMIT) throw ArithmeticException("too large")
            return value
        }

        private fun sum(depth: Int): BigDecimal {
            var value = product(depth)
            while (true) {
                val op = sign()?.takeIf { it == '+' || it == '-' } ?: return value
                at++
                operations++
                var right = product(depth)
                // "100+10%" is 100 plus ten percent of it.
                if (barePercent) right = value * right
                value = checked(if (op == '+') value + right else value - right)
            }
        }

        private fun product(depth: Int): BigDecimal {
            barePercent = false
            var value = unary(depth)
            while (true) {
                when (sign()) {
                    '*' -> {
                        barePercent = false
                        at++
                        operations++
                        value = checked(value * unary(depth))
                    }
                    '/' -> {
                        barePercent = false
                        at++
                        operations++
                        val right = unary(depth)
                        value = checked(value.divide(right, DIVISION))
                    }
                    // Between two operands there is no meaning for it: not a calculation. (A percent was taken by [postfix].)
                    '%' -> throw IllegalArgumentException("percent between operands")
                    else -> return value
                }
            }
        }

        private fun startsOperand(offset: Int): Boolean = when (peek(offset)) {
            is Token.Num, Token.Open -> true
            else -> false
        }

        private fun unary(depth: Int): BigDecimal {
            val op = sign()
            if (op == '-' || op == '+') {
                at++
                val value = unary(depth)
                return if (op == '-') value.negate() else value
            }
            return postfix(depth)
        }

        private fun postfix(depth: Int): BigDecimal {
            var value = primary(depth)
            while (sign() == '%' && !startsOperand(1)) {
                at++
                operations++
                value = value.divide(BigDecimal(100), DIVISION)
                barePercent = true
            }
            return value
        }

        private fun primary(depth: Int): BigDecimal {
            require(depth < 16)
            val token = peek() ?: throw IllegalArgumentException("end")
            at++
            return when (token) {
                is Token.Num -> checked(token.value)
                Token.Open -> {
                    val value = sum(depth + 1)
                    require(peek() == Token.Close)
                    at++
                    value
                }
                else -> throw IllegalArgumentException("unexpected")
            }
        }
    }
}
