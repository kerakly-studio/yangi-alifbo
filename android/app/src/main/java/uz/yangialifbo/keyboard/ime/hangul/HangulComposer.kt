package uz.yangialifbo.keyboard.ime.hangul

/**
 * The Dubeolsik (2-set) syllable automaton.
 *
 * Korean is typed one jamo at a time but written as syllable blocks: ㄱ + ㅏ shows 가,
 * and a following ㄴ turns it into 간. The composer keeps at most one unfinished block
 * and reports what to commit and what is still being composed, so the service can mirror
 * it with `commitText` / `setComposingText`.
 *
 * Pure logic — no Android types — so every transition is unit tested.
 */
class HangulComposer {

    /** What the editor should do after one keystroke. */
    data class Result(
        /** Text to append permanently before the composing region. */
        val committed: String,
        /** The block still under composition; empty means nothing is pending. */
        val composing: String,
    )

    private var initial: String? = null
    private var medial: String? = null
    private var final: String? = null

    /** The block currently under composition, as the user sees it. */
    val composing: String
        get() = buildComposing()

    /** True while a block is unfinished, so backspace should decompose instead of delete. */
    val isComposing: Boolean
        get() = initial != null || medial != null

    /** Feeds one jamo and returns what to commit and what stays in composition. */
    fun input(jamo: String): Result =
        if (HangulTables.isVowel(jamo)) inputVowel(jamo) else inputConsonant(jamo)

    private fun inputConsonant(jamo: String): Result {
        // Nothing yet, or only a lone consonant: start (or restart) the block.
        if (initial == null && medial == null) {
            if (!HangulTables.isInitial(jamo)) return Result(jamo, "")
            initial = jamo
            return Result("", composing)
        }
        if (medial == null) {
            // Two consonants in a row are two separate letters.
            val done = buildComposing()
            reset()
            if (!HangulTables.isInitial(jamo)) return Result(done + jamo, "")
            initial = jamo
            return Result(done, composing)
        }
        val current = final
        if (current == null) {
            if (HangulTables.isFinal(jamo)) {
                final = jamo
                return Result("", composing)
            }
        } else {
            HangulTables.FINAL_PAIRS[current to jamo]?.let { merged ->
                final = merged
                return Result("", composing)
            }
        }
        // The consonant cannot close this block, so it opens the next one.
        val done = buildComposing()
        reset()
        if (!HangulTables.isInitial(jamo)) return Result(done + jamo, "")
        initial = jamo
        return Result(done, composing)
    }

    private fun inputVowel(jamo: String): Result {
        if (initial == null) {
            // A vowel with no lead consonant stands on its own.
            val done = buildComposing()
            reset()
            return Result(done + jamo, "")
        }
        if (medial == null) {
            medial = jamo
            return Result("", composing)
        }
        val currentFinal = final
        if (currentFinal == null) {
            HangulTables.MEDIAL_PAIRS[medial to jamo]?.let { merged ->
                medial = merged
                return Result("", composing)
            }
            val done = buildComposing()
            reset()
            return Result(done + jamo, "")
        }
        // The final belongs to the new syllable: 간 + ㅏ becomes 가 + 나.
        val split = HangulTables.SPLIT[currentFinal]
        val movedInitial = split?.second ?: currentFinal
        final = split?.first
        val done = buildComposing()
        reset()
        initial = movedInitial
        medial = jamo
        return Result(done, composing)
    }

    /**
     * Undoes one keystroke of the current block.
     *
     * @return the new composing text, or `null` when nothing was pending and the caller
     *   should delete a character from the editor instead.
     */
    fun backspace(): String? {
        if (!isComposing) return null
        val currentFinal = final
        if (currentFinal != null) {
            final = HangulTables.SPLIT[currentFinal]?.first
            return composing
        }
        val currentMedial = medial
        if (currentMedial != null) {
            medial = HangulTables.SPLIT[currentMedial]?.first
            return composing
        }
        initial = null
        return composing
    }

    /** Ends composition and returns the finished block. */
    fun finish(): String {
        val done = buildComposing()
        reset()
        return done
    }

    fun reset() {
        initial = null
        medial = null
        final = null
    }

    /** Renders the current state: a full syllable when it can be, loose jamo otherwise. */
    private fun buildComposing(): String {
        val lead = initial
        val vowel = medial
        if (lead != null && vowel != null) {
            val leadIndex = HangulTables.INITIALS.indexOf(lead)
            val vowelIndex = HangulTables.MEDIALS.indexOf(vowel)
            val tailIndex = HangulTables.FINALS.indexOf(final ?: "")
            if (leadIndex >= 0 && vowelIndex >= 0 && tailIndex >= 0) {
                val code = HangulTables.SYLLABLE_BASE +
                    (leadIndex * HangulTables.MEDIAL_COUNT + vowelIndex) * HangulTables.FINAL_COUNT +
                    tailIndex
                return code.toChar().toString()
            }
        }
        return (lead ?: "") + (vowel ?: "") + (final ?: "")
    }
}
