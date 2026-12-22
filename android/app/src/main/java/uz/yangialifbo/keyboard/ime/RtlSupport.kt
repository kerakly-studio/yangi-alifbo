package uz.yangialifbo.keyboard.ime

/**
 * The two things a right-to-left language changes about the keyboard itself.
 *
 * The letter rows are *not* reversed — Arabic, Persian and Hebrew keyboards have their
 * own fixed arrangements, and the editor handles the writing direction. What does flip
 * is paired punctuation, which mirrors visually, and the space-bar caret drag, where
 * swiping left has to move the caret forward in the text.
 */
object RtlSupport {

    private val MIRRORED = mapOf(
        "(" to ")", ")" to "(",
        "[" to "]", "]" to "[",
        "{" to "}", "}" to "{",
        "<" to ">", ">" to "<",
    )

    /** Returns the mirror image of a bracket-like glyph, or the glyph itself. */
    fun mirror(glyph: String): String = MIRRORED[glyph] ?: glyph

    /** Mirrors every glyph of a symbol row when [rtl]; otherwise returns it unchanged. */
    fun mirrorRow(row: List<String>, rtl: Boolean): List<String> =
        if (rtl) row.map(::mirror) else row

    /**
     * Converts a visual caret step into a logical one. Swiping the space bar left in
     * Arabic should move the caret the way the text flows, which is the opposite of
     * what the arrow keys do.
     */
    fun caretDelta(visualDelta: Int, rtl: Boolean): Int = if (rtl) -visualDelta else visualDelta
}
