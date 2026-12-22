package uz.yangialifbo.keyboard.adaptive

/**
 * Follows the word being typed, so the keyboard knows the prefix in front of the caret
 * without asking the editor on every press, and reports each finished word (ADAPTIVE_TOUCH_PLAN.md,
 * section 1). Pure Kotlin, no Android types.
 *
 * It only ever sees what the keyboard itself types. Anything else that changes the text
 * (paste, caret jump, another app) must call [invalidate] or [resync]; until a separator is typed
 * the prefix is then unknown ([prefix] is null) and the word is not learned.
 *
 * A word is learned only when it was typed key by key from its first letter to the separator
 * that closed it, so editing an old word never feeds the model.
 */
class WordTracker(
    private val listener: Listener,
    /** Milliseconds, monotonic enough; replaced in unit tests. */
    private val clock: () -> Long = System::currentTimeMillis,
) {

    interface Listener {
        /** A finished word, normalised (lower case, tutuq). */
        fun onWord(word: String)

        /** A word that was reported earlier was taken back (deleted soon after typing). */
        fun onWordUndone(word: String)

        /** The word just reported by [onWord] was typed behind [previous], with only spaces between. */
        fun onPair(previous: String, word: String) {}
    }

    /** False while the field, language or layer must not be learned from; everything is dropped. */
    var enabled: Boolean = true
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    private val buffer = StringBuilder()

    /** The same letters as they stand in the editor: with their case and their own apostrophes. */
    private val raw = StringBuilder()

    /**
     * The finished word in front of the current one, normalised, while only plain spaces stand
     * between them; null otherwise. The next-word suggestions hang on it.
     */
    var previous: String? = null
        private set

    /** [previous] as it was when [lastWord] was being typed, restored when that word is reopened. */
    private var lastPrevious: String? = null

    /** The word reported by the last separator, whatever separator it was; see [revert]. */
    private var lastLearned: String? = null
    private var lastRaw = ""

    /** The text in front of the caret is not known (until the next separator). */
    private var unknown = true

    /** The word started with something that is not a letter (a digit): never learned, no prefix. */
    private var poisoned = false

    /** The whole word was typed by us from a known word start. */
    private var learnable = false

    /** The word the buffer was reopened from (backspace over the space), reported unless unchanged. */
    private var reopenedFrom: String? = null

    /** The last reported word, kept while exactly one plain space follows it. */
    private var lastWord: String? = null
    private var lastWordAt = 0L
    private var reopenable = false

    private val recent = ArrayDeque<Pair<String, Long>>()

    /**
     * The letters typed so far in the current word, normalised; `""` at a word start; null
     * when unknown (use no language bias then).
     */
    val prefix: String?
        get() = if (!enabled || unknown || poisoned) null else buffer.toString()

    /**
     * The current word exactly as typed; `""` at a word start; null when unknown (same cases as
     * [prefix]).
     */
    val typed: String?
        get() = if (prefix == null) null else raw.toString()

    /** The current word was typed here from its first letter, not found in the editor. */
    val typedFromStart: Boolean
        get() = prefix != null && learnable

    /** Typed text: the characters of a key, a popup entry, an emoji. */
    fun onText(text: CharSequence) {
        if (!enabled) return
        var i = 0
        while (i < text.length) {
            val cp = Character.codePointAt(text, i)
            i += Character.charCount(cp)
            onCodePoint(cp)
        }
    }

    /** A plain space typed by the space key. */
    fun onSpace() {
        if (!enabled) return
        separator(plainSpace = true)
    }

    /** Enter, or anything else that ends a word. */
    fun onSeparator() {
        if (!enabled) return
        separator(plainSpace = false)
    }

    /** One backspace press (one user-perceived character). */
    fun onBackspace() {
        if (!enabled) return
        when {
            unknown -> Unit
            poisoned -> invalidate()
            buffer.isNotEmpty() -> {
                buffer.setLength(buffer.length - 1)
                if (raw.isNotEmpty()) raw.setLength(raw.length - 1)
                if (buffer.isEmpty()) {
                    reopenedFrom?.let { if (reopenedWithinWindow()) listener.onWordUndone(it) }
                    reopenedFrom = null
                }
            }
            reopenable && lastWord != null && clock() - lastWordAt <= UNDO_WINDOW_MS -> {
                buffer.append(lastWord)
                raw.setLength(0)
                raw.append(lastRaw)
                previous = lastPrevious
                reopenedFrom = lastWord
                reopenedAt = lastWordAt
                learnable = true
                reopenable = false
                lastWord = null
            }
            else -> invalidate()
        }
    }

    /** The whole last word (and the space before the caret) was deleted at once. */
    fun onDeleteWord() {
        if (!enabled) return
        val word = lastWord
        if (reopenable && word != null && clock() - lastWordAt <= UNDO_WINDOW_MS) {
            listener.onWordUndone(word)
            startFresh()
        } else if (!unknown && !poisoned && buffer.isNotEmpty() && learnable) {
            reopenedFrom?.let { if (reopenedWithinWindow()) listener.onWordUndone(it) }
            startFresh()
        } else {
            invalidate()
        }
    }

    /**
     * The current word was replaced in the editor by [word] (a correction, or a suggestion picked
     * by the user). From now on it counts as typed from its start; the separator that follows
     * learns it.
     */
    fun replace(word: String) {
        if (!enabled) return
        unknown = false
        poisoned = false
        learnable = true
        reopenable = false
        lastWord = null
        buffer.setLength(0)
        raw.setLength(0)
        var i = 0
        while (i < word.length) {
            val cp = Character.codePointAt(word, i)
            i += Character.charCount(cp)
            if (WordRules.isApostrophe(cp)) buffer.append(WordRules.TUTUQ) else appendNormalised(cp)
        }
        raw.append(word)
    }

    /**
     * What the last separator made of a word is taken back: [original] stands in the editor in
     * its place, being typed once more. The caller feeds whatever follows it, as typed.
     */
    fun revert(original: String) {
        if (!enabled) return
        lastLearned?.let(listener::onWordUndone)
        lastLearned = null
        val before = lastPrevious
        replace(original)
        previous = before
    }

    /** The spaces in front of the caret became the end of a sentence: no word leads into the next. */
    fun endSentence() {
        previous = null
        reopenable = false
        lastWord = null
    }

    /** The text changed behind our back (paste, caret jump, another app): forget everything. */
    fun invalidate() {
        previous = null
        lastLearned = null
        raw.setLength(0)
        buffer.setLength(0)
        unknown = true
        poisoned = false
        learnable = false
        reopenedFrom = null
        reopenable = false
        lastWord = null
    }

    /**
     * Re-reads the state from the editor, at the start of input or after the caret jumped.
     * The letters before the caret become the prefix (used for the bias, never learned);
     * if the caret is inside a word the prefix stays unknown.
     */
    fun resync(before: CharSequence, after: CharSequence) {
        if (!enabled) return
        invalidate()
        if (after.isNotEmpty()) {
            var next = Character.codePointAt(after, 0)
            // An apostrophe behind the caret is inside the word only when a letter follows it.
            if (WordRules.isApostrophe(next) && after.length > 1) next = Character.codePointAt(after, 1)
            if (Character.isLetterOrDigit(next)) return
        }
        var start = before.length
        while (start > 0) {
            val cp = Character.codePointBefore(before, start)
            if (Character.isDigit(cp)) return
            if (WordRules.isApostrophe(cp)) {
                // An apostrophe behind a letter belongs to the word (`o'`); in front of one it is a quote.
                if (start - 1 > 0 && Character.isLetter(Character.codePointBefore(before, start - 1))) {
                    start -= 1
                    continue
                }
                break
            }
            if (!Character.isLetter(cp)) break
            start -= Character.charCount(cp)
            if (before.length - start > MAX_TRACKED) return
        }
        val run = before.subSequence(start, before.length)
        var front = start
        if (run.isEmpty()) while (front > 0 && WordRules.isApostrophe(before[front - 1].code)) front--
        previous = wordBeforeSpaces(before, front)
        raw.append(run)
        buffer.setLength(0)
        var i = 0
        while (i < run.length) {
            val cp = Character.codePointAt(run, i)
            i += Character.charCount(cp)
            if (WordRules.isApostrophe(cp)) buffer.append(WordRules.TUTUQ) else appendNormalised(cp)
        }
        unknown = false
        learnable = buffer.isEmpty()
    }

    // region internals

    /** The word that ends where the spaces in front of [end] begin, normalised; null when there is none. */
    private fun wordBeforeSpaces(text: CharSequence, end: Int): String? {
        var stop = end
        while (stop > 0 && text[stop - 1] == ' ') stop--
        if (stop == end) return null
        var start = stop
        while (start > 0 && (Character.isLetter(text[start - 1]) || WordRules.isApostrophe(text[start - 1].code))) start--
        // Cut off by the window, or glued to a digit: not a whole word.
        if (start == stop || start == 0 && text.length > MAX_TRACKED) return null
        if (start > 0 && Character.isDigit(text[start - 1])) return null
        val word = buildString {
            for (i in start until stop) {
                append(if (WordRules.isApostrophe(text[i].code)) WordRules.TUTUQ else text[i].lowercaseChar())
            }
        }.trim(WordRules.TUTUQ)
        return word.ifEmpty { null }
    }

    private fun onCodePoint(cp: Int) {
        when {
            WordRules.isApostrophe(cp) -> apostrophe(cp)
            Character.isLetter(cp) -> letter(cp)
            Character.isDigit(cp) -> {
                noLongerReopenable()
                if (!unknown) poisoned = true
            }
            else -> separator(plainSpace = cp == ' '.code)
        }
    }

    private fun letter(cp: Int) {
        noLongerReopenable()
        if (unknown || poisoned) return
        appendNormalised(cp)
        raw.appendCodePoint(cp)
        if (buffer.length > MAX_TRACKED) {
            invalidate()
        }
    }

    private fun apostrophe(cp: Int) {
        noLongerReopenable()
        if (unknown || poisoned) return
        // An apostrophe is part of a word only after a letter; otherwise it is a quote.
        if (buffer.isEmpty() || buffer.last() == WordRules.TUTUQ) {
            separator(plainSpace = false)
        } else {
            buffer.append(WordRules.TUTUQ)
            raw.appendCodePoint(cp)
        }
    }

    private fun appendNormalised(cp: Int) {
        buffer.appendCodePoint(Character.toLowerCase(cp))
    }

    private fun separator(plainSpace: Boolean) {
        val known = !unknown && !poisoned
        val word = if (known) buffer.toString().trimEnd(WordRules.TUTUQ) else ""
        val typedAs = raw.toString()
        val before = previous
        lastLearned = null
        val closed = if (known) finishWord() else null
        startFresh()
        previous = when {
            !plainSpace || !known -> null
            word.isEmpty() -> before
            else -> word
        }
        lastPrevious = before
        lastRaw = typedAs
        if (closed != null && plainSpace) {
            lastWord = closed
            lastWordAt = clock()
            reopenable = true
        }
    }

    /** Ends the word in the buffer; returns the word that is now counted, if any. */
    private fun finishWord(): String? {
        var word = buffer.toString()
        while (word.endsWith(WordRules.TUTUQ)) word = word.dropLast(1)
        val old = reopenedFrom
        if (old != null) {
            if (word == old) return old
            listener.onWordUndone(old)
            return if (learn(word)) word else null
        }
        if (!learnable || word.isEmpty()) return null
        return if (learn(word)) word else null
    }

    private fun learn(word: String): Boolean {
        if (!WordRules.isStorable(word)) return false
        val now = clock()
        while (recent.isNotEmpty() && now - recent.first().second > RATE_WINDOW_MS) recent.removeFirst()
        if (recent.count { it.first == word } >= RATE_LIMIT) return false
        recent.addLast(word to now)
        if (recent.size > RECENT_CAPACITY) recent.removeFirst()
        listener.onWord(word)
        lastLearned = word
        previous?.let { listener.onPair(it, word) }
        return true
    }

    private fun startFresh() {
        buffer.setLength(0)
        raw.setLength(0)
        previous = null
        unknown = false
        poisoned = false
        learnable = true
        reopenedFrom = null
        reopenable = false
        lastWord = null
    }

    private fun noLongerReopenable() {
        reopenable = false
        lastWord = null
    }

    private fun reopenedWithinWindow(): Boolean = clock() - reopenedAt <= UNDO_WINDOW_MS

    /** When the reopened word was first typed. */
    private var reopenedAt = 0L

    // endregion

    companion object {
        /** A word taken back within this long is forgotten again. */
        const val UNDO_WINDOW_MS = 5_000L

        /** Longer words are not followed (and never learned). */
        const val MAX_TRACKED = 32

        private const val RATE_WINDOW_MS = 60_000L
        private const val RATE_LIMIT = 5
        private const val RECENT_CAPACITY = 32
    }
}
