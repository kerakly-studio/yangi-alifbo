package uz.yangialifbo.keyboard.model

/**
 * A language's letter rows plus its long-press table — the raw data a keyboard page is
 * built from. Keeping it as plain data means a new language is one catalogue entry.
 *
 * @param rows exactly three rows, top to bottom; the framing shift / backspace keys and
 *   the shared bottom row are added by [LetterLayoutBuilder].
 * @param longPress alternatives per lowercase letter, offered after the digit.
 * @param leadingLongPress alternatives that must come **first**, ahead of the digit.
 *   Used for the mandatory `Ç -> c` / `V -> w` escape hatch: on the `abc_*` variants Ç
 *   sits in the top row, and being able to type `c` at all outranks a digit that the
 *   number row and the `?123` layer already offer.
 * @param phoneToolbarLetters the letters of the phone toolbar; differs from [toolbarLetters]
 *   where the phone offers letters that a tablet's rows do not take.
 * @param toolbarLetters letters that sit in the middle of the toolbar instead of on the
 *   letter rows (see [ToolbarBuilder]); empty leaves the middle free.
 * @param indents per letter row, a blank of this many key widths on each side of the
 *   row; missing entries mean none. Lets a 9-letter row sit centred under a 10-letter one.
 * @param hints per lowercase letter, the corner hint to draw instead of the digit one
 *   (`o` shows `ö`, because its long press leads with it).
 * @param pinnedLongPress per lowercase letter, the complete long-press row, used as is:
 *   no digit is added and no leading entry is reordered.
 * @param pinnedAnchors per lowercase letter, which entry of [pinnedLongPress] sits above
 *   the key (default: the first).
 * @param tabletRow3Letters letters to move to the end of the third row on the MEDIUM
 *   tablet layout (11"), replacing the comma and period keys there. The letters remain in
 *   [rows] for the phone. Comma and period are still reachable via the ?123 page.
 */
data class LanguageLayout(
    val rows: List<List<String>>,
    val longPress: Map<String, List<String>> = emptyMap(),
    val leadingLongPress: Map<String, List<String>> = emptyMap(),
    val toolbarLetters: List<String> = emptyList(),
    val phoneToolbarLetters: List<String> = toolbarLetters,
    val indents: List<Float> = emptyList(),
    val hints: Map<String, String> = emptyMap(),
    val pinnedLongPress: Map<String, List<String>> = emptyMap(),
    val pinnedAnchors: Map<String, Int> = emptyMap(),
    val tabletRow3Letters: List<String> = emptyList(),
) {
    init {
        require(rows.size == ROW_COUNT) { "a language needs exactly $ROW_COUNT letter rows" }
    }

    /** Every letter of the layout, in reading order, toolbar letters last. */
    val letters: List<String> get() = rows.flatten() + toolbarLetters

    companion object {
        const val ROW_COUNT = 3
    }
}
