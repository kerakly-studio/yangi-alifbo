package uz.yangialifbo.keyboard.model

/**
 * Turns a [LanguageLayout] into a mountable [KeyboardLayout]: digit hints on the first
 * ten keys of the top row, the bottom letter row framed by shift and backspace, and the
 * shared bottom row. Identical for every language, so switching language can never
 * change the chrome.
 */
object LetterLayoutBuilder {

    /**
     * @param layout the language's rows and long-press table.
     * @param numberRow prepends the permanent digit row. While it is on, the corner
     *   hints are dropped — the digits are already there, and repeating them is noise —
     *   but the digit stays reachable through a long press.
     * @param spaceLabel short code drawn on the space bar.
     * @param punctuation the bottom row's punctuation key; a comma by default.
     */
    fun build(
        layout: LanguageLayout,
        numberRow: Boolean,
        spaceLabel: String,
        punctuation: PunctuationKey = CommonKeys.punctuationKey(FieldKind.TEXT),
    ): KeyboardLayout {
        val rows = ArrayList<KeyRow>(if (numberRow) 5 else 4)
        if (numberRow) rows += CommonKeys.numberRow()
        rows += KeyRow(
            layout.rows[0].mapIndexed { index, letter ->
                val digit = CommonKeys.DIGIT_HINTS.getOrNull(index)
                letterKey(
                    letter = letter,
                    hint = digit.takeUnless { numberRow },
                    digit = digit,
                    layout = layout,
                )
            },
        )
        rows += indented(layout.rows[1].map { letterKey(it, layout = layout) }, layout.indents.getOrElse(1) { 0f })
        rows += KeyRow(
            buildList {
                add(CommonKeys.shiftKey())
                addAll(layout.rows[2].map { letterKey(it, layout = layout) })
                add(CommonKeys.backspaceKey())
            },
        )
        rows += CommonKeys.bottomRow(CommonKeys.symbolsEntryKey(), spaceLabel, punctuation)
        return KeyboardLayout(LayerState.LETTERS, rows)
    }

    /** [keys] with a blank of [indent] key widths on each side, when there is one. */
    private fun indented(keys: List<Key>, indent: Float): KeyRow =
        if (indent > 0f) {
            KeyRow(listOf(CommonKeys.spacerKey(indent)) + keys + CommonKeys.spacerKey(indent))
        } else {
            KeyRow(keys)
        }

    /**
     * Merges a key's digit with its language-specific alternatives.
     *
     * The digit normally leads. A letter carrying a leading alternative — the mandatory
     * `Ç -> c` / `V -> w` escape hatch — keeps its own family first and pushes the digit
     * to the end, so a straight long press always produces the letter the user needs.
     *
     * [hint] is what gets drawn in the corner; [digit] is what the long press offers,
     * and the two part company while the permanent digit row is on.
     */
    internal fun letterKey(
        letter: String,
        hint: String? = null,
        digit: String? = null,
        layout: LanguageLayout,
    ): Key {
        val leading = layout.leadingLongPress[letter].orEmpty()
        val trailing = layout.longPress[letter].orEmpty()
        val longPress = layout.pinnedLongPress[letter] ?: if (leading.isEmpty()) {
            buildList {
                if (digit != null) add(digit)
                addAll(trailing)
            }
        } else {
            buildList {
                addAll(leading)
                addAll(trailing)
                if (digit != null) add(digit)
            }
        }
        return Key(
            label = letter,
            longPress = longPress,
            hint = layout.hints[letter] ?: hint,
            longPressAnchor = layout.pinnedAnchors[letter] ?: 0,
        )
    }
}
