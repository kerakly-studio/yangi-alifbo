package uz.yangialifbo.keyboard.suggest

/**
 * What a resolver is asked about: the word in front of the caret, as typed, and [before], the text in front
 * of the caret (a calculator reads its expression from it).
 */
data class TextContext(val word: String, val before: String = "")

/**
 * The text a separator puts in place of what was typed. [display] is what the bar shows, [insert]
 * what goes into the text, [replaces] how many characters in front of the caret it takes away
 * (the typed word today; a whole expression for a calculator later).
 */
data class Resolution(
    val display: String,
    val insert: String,
    val replaces: Int,
    val kind: Suggestion.Kind,
    /** A shorter text that may stand in the same place instead of [insert] (a calculator's bare result). */
    val alternative: String? = null,
    /** What was in the text, as written, when that is more than the word. */
    val source: String? = null,
)

/** Turns the text in front of the caret into a [Resolution], or says null when it has nothing to offer. */
interface TextResolver {
    /** True when a separator may put the result in place by itself; false when it is only offered. */
    val auto: Boolean get() = true

    fun resolve(context: TextContext): Resolution?
}

/** The user's shortcuts. They are asked first, so a shortcut like "shk" works before any alphabet conversion. */
class AbbreviationResolver(private val find: (String) -> Abbreviation?) : TextResolver {
    override fun resolve(context: TextContext): Resolution? {
        val entry = find(context.word) ?: return null
        val text = AbbreviationStore.cased(entry.phrase, context.word)
        return Resolution(text, text, context.word.length, Suggestion.Kind.ABBREVIATION)
    }
}

/** The old → new alphabet conversion of [UzTransliterator], through the engine's rules. */
class TransliterationResolver(private val correction: (String) -> String?) : TextResolver {
    override fun resolve(context: TextContext): Resolution? {
        val other = correction(context.word) ?: return null
        return Resolution(other, other, context.word.length, Suggestion.Kind.CORRECTION)
    }
}

/**
 * A calculation closed by `=`: `54-34=` offers `54-34=20` and `20`. Never put in by itself ([auto] is false):
 * the user taps what they want, or goes on typing.
 */
class CalculatorResolver : TextResolver {
    override val auto = false

    override fun resolve(context: TextContext): Resolution? {
        val outcome = Calculator.resolve(context.before) ?: return null
        // "54 - 34 =" is answered "54 - 34 = 20"; "54-34=" is answered "54-34=20".
        val gap = if (outcome.expression.any { it == ' ' || it == '\u00A0' }) " " else ""
        val text = outcome.expression + gap + outcome.result
        return Resolution(
            display = text,
            insert = text,
            replaces = outcome.expression.length,
            kind = Suggestion.Kind.CALCULATOR,
            alternative = outcome.result,
            source = outcome.expression,
        )
    }
}
