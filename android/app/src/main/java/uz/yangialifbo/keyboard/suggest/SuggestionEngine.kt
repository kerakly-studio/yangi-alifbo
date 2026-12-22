package uz.yangialifbo.keyboard.suggest

import uz.yangialifbo.keyboard.adaptive.WordRules
import uz.yangialifbo.keyboard.model.Key.Companion.UZ_LOCALE

/** What the user has typed before, as the suggestions need it. Words are lower case, tutuq. */
interface UserWords {
    /** How often [word] was typed, aged; 0 when never. */
    fun count(word: String): Double

    /** The typed words that start with [prefix], most used first, with their counts. */
    fun completions(prefix: String, limit: Int): List<Pair<String, Double>>

    /** The words typed behind [previous], most used first, with their counts. */
    fun following(previous: String): List<Pair<String, Double>>

    /** The user took a correction of this spelling back: it is never replaced again. */
    fun isKept(spelling: String): Boolean

    object None : UserWords {
        override fun count(word: String) = 0.0
        override fun completions(prefix: String, limit: Int) = emptyList<Pair<String, Double>>()
        override fun following(previous: String) = emptyList<Pair<String, Double>>()
        override fun isKept(spelling: String) = false
    }
}

/** One slot of the suggestion bar. */
data class Suggestion(val text: String, val kind: Kind) {
    enum class Kind {
        /** A word that completes or follows what was typed. */
        WORD,

        /** The spelling exactly as typed. */
        TYPED,

        /** The new-alphabet spelling that a separator would put in place of the typed one. */
        CORRECTION,

        /** The original spelling of a word that was just replaced. */
        REVERT,

        /** The text a user's shortcut stands for. */
        ABBREVIATION,

        /** A calculation worked out: the whole line with its result, or the result alone. */
        CALCULATOR,

        /** What stood in the text before it was replaced, as written and without quotes: a calculation's `54-34=`. */
        SOURCE,
    }
}

/** The three slots of the bar, the best one in the middle; [emphasised] draws the middle one bold. */
data class SuggestionBar(
    val left: Suggestion? = null,
    val middle: Suggestion? = null,
    val right: Suggestion? = null,
    val emphasised: Boolean = false,
) {
    val isEmpty: Boolean get() = left == null && middle == null && right == null

    val slots: List<Suggestion?> get() = listOf(left, middle, right)

    companion object {
        const val SLOTS = 3

        val EMPTY = SuggestionBar()

        /** [words] best first: the best goes to the middle, the next to the left. */
        fun ofRanked(words: List<Suggestion>): SuggestionBar =
            SuggestionBar(left = words.getOrNull(1), middle = words.getOrNull(0), right = words.getOrNull(2))
    }
}

/**
 * Completions, next words and the old → new alphabet correction, from the built-in [Lexicon]
 * and the user's own words, which count for more. Pure Kotlin; one thread.
 */
class SuggestionEngine(
    /** Null until the asset is read; there are no suggestions before that. */
    private val lexicon: () -> Lexicon?,
    private val user: UserWords = UserWords.None,
    /** The user's shortcuts; none by default. */
    private val abbreviations: (String) -> Abbreviation? = { null },
) {

    private val resolvers: List<TextResolver> = listOf(
        AbbreviationResolver(abbreviations),
        TransliterationResolver(::correction),
        CalculatorResolver(),
    )

    /**
     * What a separator puts in place of [typed]: the user's shortcut first, so that a shortcut such as
     * `shk` is not turned into new letters first, then the alphabet conversion. [alphabet] false leaves
     * that second resolver out (the automatic replacement is off).
     */
    fun resolve(typed: String, alphabet: Boolean = true): Resolution? {
        val context = TextContext(typed)
        for (resolver in resolvers) {
            if (!resolver.auto) continue
            if (!alphabet && resolver is TransliterationResolver) continue
            resolver.resolve(context)?.let { return it }
        }
        return null
    }

    /** What is on offer in front of the caret and is never put in by itself: a calculation ending in `=`. */
    fun offer(before: String): Resolution? {
        val context = TextContext("", before)
        return resolvers.firstNotNullOfOrNull { if (it.auto) null else it.resolve(context) }
    }

    /** The bar for a shortcut that [typed] is, or null. */
    fun shortcutBar(typed: String): SuggestionBar? {
        val found = AbbreviationResolver(abbreviations).resolve(TextContext(typed)) ?: return null
        return SuggestionBar(
            left = Suggestion(typed, Suggestion.Kind.TYPED),
            middle = Suggestion(found.display, Suggestion.Kind.ABBREVIATION),
            emphasised = true,
        )
    }

    /**
     * The spelling a separator puts in place of [typed], or null when there is nothing to convert.
     *
     * Product rule (2026-12-12): a word with `sh ch o' g'` (or an apostrophe inside it) is
     * always written in the new letters. Neither the lexicon nor an earlier backspace decides it;
     * the lexicon only gives the word its capital (`toshkent` → `Toşkent`). Taking a correction
     * back with backspace right away still works, for that once ([SuggestionController]).
     */
    fun correction(typed: String): String? {
        if (typed.isEmpty() || endsWithQuote(typed)) return null
        val converted = UzTransliterator.convert(typed)
        if (converted == typed) return null
        val words = lexicon() ?: return converted
        val id = words.find(Lexicon.key(converted))
        return if (id >= 0) cased(words.word(id), converted) else converted
    }

    /**
     * What stands in the editor while [raw] is being typed: [correction] applied key by key. A closing
     * quote at the end stays as typed and only the word in front of it is converted.
     */
    fun live(raw: String): String = when {
        raw.isEmpty() -> raw
        endsWithQuote(raw) -> live(raw.dropLast(1)) + raw.last()
        else -> correction(raw) ?: raw
    }

    /**
     * The bar while [typed] is being written.
     *
     * @param autoCorrect a separator would apply the correction: the bar then shows it in bold.
     */
    fun forTyped(typed: String, autoCorrect: Boolean): SuggestionBar {
        if (typed.isEmpty()) return SuggestionBar.EMPTY
        // A shortcut is replaced whatever the other switches say: its text stands in the middle, in bold.
        shortcutBar(typed)?.let { return it }
        val words = lexicon() ?: return SuggestionBar.EMPTY
        if (typed.length > 1 && endsWithQuote(typed) && !leadsOn(words, typed)) return quoted(typed)
        val converted = UzTransliterator.convert(typed)
        val prefix = lookup(converted)
        val id = words.find(prefix)
        val exact = if (id >= 0) cased(words.word(id), converted) else null
        val completions = completions(words, prefix).map { cased(it, converted) }.filter { it != exact }

        if (converted != typed) {
            val correction = correction(typed)
            val best = correction?.let { Suggestion(it, Suggestion.Kind.CORRECTION) }
                ?: Suggestion(exact ?: completions.firstOrNull() ?: converted, Suggestion.Kind.WORD)
            val other = completions.firstOrNull { it != best.text }
            return SuggestionBar(
                left = Suggestion(typed, Suggestion.Kind.TYPED),
                middle = best,
                right = other?.let { Suggestion(it, Suggestion.Kind.WORD) },
                emphasised = autoCorrect && correction != null,
            )
        }
        // A word that is already whole stays in the middle; the completions go around it.
        val known = exact != null || user.count(prefix) >= USER_ONLY_MIN
        val ranked = (if (known) listOf(typed) else emptyList()) + completions.filter { it != typed }
        return SuggestionBar.ofRanked(ranked.take(SLOTS).map { Suggestion(it, Suggestion.Kind.WORD) })
    }

    /** Some word is, or starts with, [typed]: its last apostrophe is on the way into a word (`ma'`). */
    private fun leadsOn(words: Lexicon, typed: String): Boolean {
        val prefix = lookup(UzTransliterator.convert(typed))
        return words.find(prefix) >= 0 || completions(words, prefix).isNotEmpty()
    }

    /** [typed] ends in a closing quote: the bar is the word's in front of it, the quote kept. */
    private fun quoted(typed: String): SuggestionBar {
        val mark = typed.last()
        val bar = forTyped(typed.dropLast(1), autoCorrect = false)
        if (bar.isEmpty) return SuggestionBar(left = Suggestion(typed, Suggestion.Kind.TYPED))
        fun Suggestion.marked() = copy(text = text + mark)
        return bar.copy(left = bar.left?.marked(), middle = bar.middle?.marked(), right = bar.right?.marked())
    }

    /** The words likely to follow [previous], best first, at most three. */
    fun nextWords(previous: String): List<String> {
        val words = lexicon() ?: return emptyList()
        val key = lookup(UzTransliterator.convert(previous))
        val typed = lookup(previous)
        val own = (user.following(typed) + if (key != typed) user.following(key) else emptyList())
            .filter { it.second >= USER_ONLY_MIN }
            .sortedByDescending { it.second }
            .map { modern(words, it.first) }
        val id = words.find(key)
        val builtIn = if (id < 0) emptyList() else words.following(id).map { words.word(it) }
        return (own.map { display(words, it) } + builtIn).distinctBy { Lexicon.key(it) }.take(SLOTS)
    }

    /** Words starting with [prefix], best first, without the prefix itself. */
    private fun completions(words: Lexicon, prefix: String): List<String> {
        if (prefix.isEmpty()) return emptyList()
        val scores = LinkedHashMap<String, Double>()
        for (id in words.completions(prefix, CANDIDATES)) {
            val word = words.word(id)
            scores[Lexicon.key(word)] = perMillion(words, id)
        }
        for ((spelling, count) in user.completions(prefix, CANDIDATES)) {
            val word = modern(words, spelling)
            val id = words.find(word)
            // A word only the user knows must have been typed twice: once may be a typo.
            if (id < 0 && count < USER_ONLY_MIN) continue
            val base = scores[word] ?: if (id >= 0) perMillion(words, id) else 0.0
            scores[word] = base + USER_WEIGHT * count
        }
        scores.remove(prefix)
        return scores.entries.sortedByDescending { it.value }.take(SLOTS).map { display(words, it.key) }
    }

    /** A user word written in the old alphabet is offered in the new one when that is a known word. */
    private fun modern(words: Lexicon, spelling: String): String {
        if (spelling in words || user.isKept(spelling)) return spelling
        val converted = Lexicon.key(UzTransliterator.convert(spelling))
        return if (converted in words) converted else spelling
    }

    private fun display(words: Lexicon, key: String): String {
        val id = words.find(key)
        return if (id >= 0) words.word(id) else key
    }

    private fun perMillion(words: Lexicon, id: Int): Double = words.count(id) * 1_000_000.0 / words.totalCount

    /** The lexicon's spelling of what stands in the editor: lower case, one kind of apostrophe. */
    private fun lookup(text: String): String {
        val key = Lexicon.key(text)
        if (key.none { WordRules.isApostrophe(it.code) }) return key
        return buildString(key.length) { for (c in key) append(if (WordRules.isApostrophe(c.code)) WordRules.TUTUQ else c) }
    }

    companion object {
        private const val SLOTS = SuggestionBar.SLOTS

        /** [typed] as the foreign list writes it: lower case, every apostrophe a plain `'`. */
        fun plain(typed: String): String =
            Lexicon.key(typed).map { if (WordRules.isApostrophe(it.code)) '\'' else it }.joinToString("")


        /** Candidates taken from each source before they are ranked together. */
        private const val CANDIDATES = 8

        /** One use of a word by this user weighs as much as this many occurrences per million. */
        private const val USER_WEIGHT = 150.0

        /** Below this (aged) count, something only the user has written is not offered. */
        const val USER_ONLY_MIN = 1.5

        /** A word that ends in an apostrophe that is not part of `o'` / `g'`: a closing quote. */
        private fun endsWithQuote(word: String): Boolean {
            if (!WordRules.isApostrophe(word.last().code)) return false
            val before = word.getOrNull(word.length - 2)?.lowercaseChar()
            return before != 'o' && before != 'g'
        }

        /**
         * [word] as the lexicon writes it, in the case [like] was typed: all capitals stay all
         * capitals, a leading capital stays, and lower case keeps the lexicon's own capital
         * (`toshkent` → `Toşkent`).
         */
        fun cased(word: String, like: String): String {
            val letters = like.filter { it.isLetter() && it.lowercaseChar() != it.uppercaseChar() }
            return when {
                letters.length >= 2 && letters.all { it.isUpperCase() } -> word.uppercase(UZ_LOCALE)
                like.firstOrNull()?.isUpperCase() == true -> capitalised(word)
                else -> word
            }
        }

        fun capitalised(word: String): String =
            if (word.isEmpty()) word else word.substring(0, 1).uppercase(UZ_LOCALE) + word.substring(1)
    }
}
