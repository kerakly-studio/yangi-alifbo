package uz.yangialifbo.keyboard.model

import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.model.Key.Companion.WEIGHT_NORMAL
import uz.yangialifbo.keyboard.model.Key.Companion.WEIGHT_PERIOD
import uz.yangialifbo.keyboard.model.Key.Companion.WEIGHT_LAYER
import uz.yangialifbo.keyboard.model.Key.Companion.WEIGHT_SPACE
import uz.yangialifbo.keyboard.model.Key.Companion.WEIGHT_WIDE

/**
 * The keys every language and every layer share: the framing shift / backspace, the
 * layer switches and the bottom row. Defined once so no language can drift.
 */
object CommonKeys {

    /** Digit hints drawn on the first ten keys of the top row, and their long presses. */
    val DIGIT_HINTS: List<String> = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")

    /** The period key's palette: the top row, three marks, right-aligned... */
    private val TOP_MARKS: List<String> = listOf(":", ";", "-")

    /** ...above the bottom row, the one nearest the key, with the period right above it. */
    private val BOTTOM_MARKS: List<String> = listOf("!", "?", ".", UzAlphabet.TUTUQ)

    /** Four columns, the period (column 2 of the bottom row) above the key. */
    private const val PALETTE_COLUMNS = 4
    private const val PALETTE_CELL_SCALE = 0.78f

    /**
     * Long-press entries of the period key in the default case, top row first. (The
     * name dates from when this key typed a comma; the palette did not change.)
     */
    val COMMA_VARIANTS: List<String> = TOP_MARKS + BOTTOM_MARKS

    /** Index of the period in [COMMA_VARIANTS]: the entry that sits above the key. */
    val COMMA_ANCHOR: Int = TOP_MARKS.size + BOTTOM_MARKS.indexOf(".")

    private val URL_VARIANTS: List<String> = listOf(",", "/", "-", "_", ":")
    private val EMAIL_VARIANTS: List<String> = listOf(",", "@", "-", "_")

    /**
     * The bottom row's two punctuation keys for [field] and a language: the period key
     * right of the space bar and the comma key left of the globe (Gboard layout).
     *
     * - Text: `,` on the left, `.` on the right. Both keys offer the same palette on a
     *   long press: two rows of narrow cells, `: ; -` over `! ? . ʼ`, with the period
     *   right above the key.
     * - URL and e-mail fields: `/` or `@` on the left; the period key offers the marks
     *   those fields need, and the one that sits above it (typed by a still finger) is
     *   `/` in a URL and `@` in an e-mail address.
     * - A language with its own marks (Arabic and Persian: [commaOverride] the comma
     *   marks, [periodOverride] the tashkil): the left key types the primary comma
     *   (`،`); on the period key the tashkil fill the rows above, and the bottom row is
     *   the comma marks mirrored, followed by the period, which sits above the key.
     */
    fun punctuationKey(
        field: FieldKind,
        commaOverride: List<String> = emptyList(),
        periodOverride: List<String> = emptyList(),
    ): PunctuationKey {
        when (field) {
            FieldKind.URL -> return PunctuationKey(
                ".", ".", URL_VARIANTS, URL_VARIANTS.indexOf("/"), URL_VARIANTS.size, PALETTE_CELL_SCALE, comma = "/",
            )
            FieldKind.EMAIL -> return PunctuationKey(
                ".", ".", EMAIL_VARIANTS, EMAIL_VARIANTS.indexOf("@"), EMAIL_VARIANTS.size, PALETTE_CELL_SCALE, comma = "@",
            )
            else -> Unit
        }
        if (commaOverride.isEmpty() && periodOverride.isEmpty()) {
            return PunctuationKey(".", ".", COMMA_VARIANTS, COMMA_ANCHOR, PALETTE_COLUMNS, PALETTE_CELL_SCALE)
        }
        val top = periodOverride.ifEmpty { TOP_MARKS }
        val bottom = if (commaOverride.isEmpty()) BOTTOM_MARKS else commaOverride.reversed() + "."
        return PunctuationKey(
            label = ".",
            output = ".",
            variants = top + bottom,
            anchor = top.size + bottom.indexOf("."),
            columns = bottom.size,
            cellScale = PALETTE_CELL_SCALE,
            comma = commaOverride.firstOrNull() ?: ",",
        )
    }

    /**
     * The Gboard-style quote family, as two blocks: the apostrophe-shaped glyphs and
     * the double-quote-shaped glyphs. A quote-like key offers both blocks on long
     * press, slide-to-select, with its own block leading — see [TUTUQ_QUOTE_FAMILY]
     * and [STRAIGHT_QUOTE_FAMILY].
     *
     * The apostrophe block itself reorders depending on whether tutuq is the anchor:
     * leading, tutuq comes first (it repeats the default tap); trailing, tutuq moves
     * to the very end instead of staying at the front of someone else's family. The
     * double-quote block needs no such split — `"` already leads its own declaration.
     */
    private val APOSTROPHE_BLOCK_LEADING: List<String> = listOf(UzAlphabet.TUTUQ, "'", "‘", "’")
    private val APOSTROPHE_BLOCK_TRAILING: List<String> = listOf("'", "‘", "’", UzAlphabet.TUTUQ)
    private val DOUBLE_QUOTE_BLOCK: List<String> = listOf("\"", "“", "”", "„")

    /** Long-press order for the tutuq belgisi key: `ʼ ' ‘ ’ " “ ” „`. */
    val TUTUQ_QUOTE_FAMILY: List<String> = APOSTROPHE_BLOCK_LEADING + DOUBLE_QUOTE_BLOCK

    /** Long-press order for the apostrophe key of `qwerty_en`: `' ʼ ‘ ’ " “ ” „`. */
    val APOSTROPHE_QUOTE_FAMILY: List<String> = listOf("'", UzAlphabet.TUTUQ, "‘", "’") + DOUBLE_QUOTE_BLOCK

    /** Long-press order for the symbol layer's `"` key: `" “ ” „ ' ‘ ’ ʼ`. */
    val STRAIGHT_QUOTE_FAMILY: List<String> = DOUBLE_QUOTE_BLOCK + APOSTROPHE_BLOCK_TRAILING

    /** The optional always-on digit row, enabled by `number_row_enabled`. */
    fun numberRow(): KeyRow = KeyRow(DIGIT_HINTS.map { Key(label = it) })

    /**
     * The shared bottom row, as on Gboard: `?123 | , | 🌐 | space | . | ⏎`, weights
     * 1.25, 1, 1, 4, 1.25, 1.5, which add up to the same 10 units as a 10-letter row.
     * The clipboard and emoji buttons live in the toolbar, not here, except on the layouts
     * without one (see [withEmojiKey]).
     *
     * @param layerKey leftmost key — `?123` on the letter layer, `ABC` on the symbol layers.
     * @param spaceLabel short code of the active language, drawn on the space bar.
     * @param punctuation the comma and period keys, see [punctuationKey].
     */
    fun bottomRow(
        layerKey: Key,
        spaceLabel: String,
        punctuation: PunctuationKey = punctuationKey(FieldKind.TEXT),
    ): KeyRow = KeyRow(
        layerKey,
        // The comma offers the very palette of the period key.
        Key(
            label = punctuation.comma,
            output = punctuation.comma,
            type = KeyType.COMMA,
            longPress = punctuation.variants,
            longPressAnchor = punctuation.anchor,
            longPressColumns = punctuation.columns,
            longPressCellScale = punctuation.cellScale,
        ),
        Key(label = "", output = "", type = KeyType.GLOBE, iconRes = R.drawable.ic_key_globe),
        Key(label = spaceLabel, output = " ", weight = WEIGHT_SPACE, type = KeyType.SPACE),
        Key(
            label = punctuation.label,
            output = punctuation.output,
            weight = WEIGHT_PERIOD,
            type = KeyType.PUNCTUATION,
            longPress = punctuation.variants,
            longPressAnchor = punctuation.anchor,
            longPressColumns = punctuation.columns,
            longPressCellScale = punctuation.cellScale,
        ),
        Key(label = "", output = "", weight = WEIGHT_WIDE, type = KeyType.ENTER, iconRes = R.drawable.ic_key_enter),
    )

    /**
     * [bottomRow] for a phone layout without a toolbar: `?123 | , | 🌐 | 😊 | space | . | ⏎`. The emoji
     * key stands left of the space bar, the period shrinks to 1 unit, enter to 1.25 and the space bar
     * takes the rest of the ten.
     */
    fun withEmojiKey(row: KeyRow): KeyRow {
        val keys = row.keys.toMutableList()
        val space = keys.indexOfFirst { it.type == KeyType.SPACE }
        keys.add(space, ToolbarBuilder.emojiKey().copy(weight = WEIGHT_NORMAL, flat = false))
        val enter = keys.indexOfFirst { it.type == KeyType.ENTER }
        keys[enter] = keys[enter].copy(weight = WEIGHT_PERIOD)
        val period = keys.indexOfFirst { it.type == KeyType.PUNCTUATION }
        keys[period] = keys[period].copy(weight = WEIGHT_NORMAL)
        val others = keys.filter { it.type != KeyType.SPACE }.fold(0f) { sum, key -> sum + key.weight }
        keys[space + 1] = keys[space + 1].copy(weight = row.totalWeight - others)
        return row.copy(keys = keys)
    }

    /**
     * [row] with its comma key (the one left of the globe) made the voice key: a long press starts the dictation
     * instead of opening the marks' palette, and a small microphone sits in its corner. The period key has the
     * same palette, so no mark is lost.
     */
    fun withVoiceComma(row: KeyRow): KeyRow = row.copy(
        keys = row.keys.map { key ->
            if (key.type == KeyType.COMMA) {
                key.copy(longPress = emptyList(), voiceHold = true, hintIconRes = if (key.top == null) R.drawable.ic_key_mic else 0)
            } else key
        },
    )

    /** Blank space inside a row: takes [weight] of the width, is never drawn or hit. */
    fun spacerKey(weight: Float): Key =
        Key(label = "", output = "", weight = weight, type = KeyType.SPACER)

    /** `?123` — jumps from the letter layer to the first symbol page. */
    fun symbolsEntryKey(): Key = Key(
        label = "?123",
        output = LayerState.SYMBOLS1.id,
        weight = WEIGHT_LAYER,
        type = KeyType.SYMBOLS,
    )

    /** `ABC` — returns from any symbol page to the letter layer. */
    fun lettersEntryKey(): Key = Key(
        label = "ABC",
        output = LayerState.LETTERS.id,
        weight = WEIGHT_LAYER,
        type = KeyType.SYMBOLS,
    )

    fun shiftKey(): Key = Key(
        label = "",
        output = "",
        weight = WEIGHT_WIDE,
        type = KeyType.SHIFT,
        iconRes = R.drawable.ic_key_shift,
    )

    fun backspaceKey(): Key = Key(
        label = "",
        output = "",
        weight = WEIGHT_WIDE,
        type = KeyType.BACKSPACE,
        iconRes = R.drawable.ic_key_backspace,
    )
}
