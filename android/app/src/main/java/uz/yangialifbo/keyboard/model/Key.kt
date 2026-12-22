package uz.yangialifbo.keyboard.model

/**
 * A single immutable key description. Layouts are plain data so they can be
 * compared, unit tested and re-used across orientations without re-allocation.
 *
 * @param label glyph shown on the key in its lowercase/neutral form.
 * @param output text committed to the editor; for [KeyType.SYMBOLS] it carries the
 *   target layer id instead (see [LayerState.fromId]).
 * @param weight horizontal share of the key inside its row (1.0 == one unit).
 * @param type functional category, see [KeyType].
 * @param longPress alternative outputs revealed by a long press, Gboard style.
 * @param hint tiny superscript drawn in the key's top-right corner (number hints).
 * @param iconRes optional vector drawable drawn instead of [label].
 * @param longPressAnchor index in [longPress] of the entry that sits right above the key
 *   when the palette opens (and is selected for a still finger); 0 is the first.
 * @param longPressColumns columns of the long-press palette; 0 (default) lays it out in
 *   one row of at most six, otherwise a bottom-aligned grid of this many columns (every
 *   row full but the top one, which sits right-aligned).
 * @param longPressCellScale width of a palette cell as a share of a one-unit key; 1
 *   (default) means as wide as this key (but not narrower than 0.8 row heights).
 * @param flat true for toolbar icon keys, which are drawn without a key surface.
 * @param top the upper symbol of a two-symbol key of a tablet layout (`!` over `1`): the bottom
 *   symbol is [output], a manual Shift types the top one (see [resolvedOutput]). Never set on a
 *   key whose Shift means a capital letter.
 */
data class Key(
    val label: String,
    val output: String = label,
    val weight: Float = WEIGHT_NORMAL,
    val type: KeyType = KeyType.LETTER,
    val longPress: List<String> = emptyList(),
    val hint: String? = null,
    val iconRes: Int = 0,
    val flat: Boolean = false,
    val longPressAnchor: Int = 0,
    val longPressColumns: Int = 0,
    val longPressCellScale: Float = 1f,
    val top: String? = null,
    val mergeWithBelow: Boolean = false,
    /** A suggestion a separator would put into the text: drawn bold. */
    val emphasis: Boolean = false,
    /** A small icon in the top right corner instead of a text [hint] (the comma's microphone). */
    val hintIconRes: Int = 0,
    /** A long press starts the voice dictation instead of opening a palette. */
    val voiceHold: Boolean = false,
) {
    /** True when the key should be painted with the "special" (darker) surface. */
    val isFunctional: Boolean
        get() = type != KeyType.LETTER && type != KeyType.PUNCTUATION && type != KeyType.COMMA

    /** True when a press should raise the floating preview bubble (letter keys only). */
    val showsPreview: Boolean
        get() = type == KeyType.LETTER

    /** Label respecting the current [ShiftState]; non-letters are never re-cased. */
    fun displayLabel(shift: ShiftState): String =
        if (type == KeyType.LETTER && shift.isUpper) label.uppercase(UZ_LOCALE) else label

    /**
     * Text to commit respecting the current [ShiftState]. A two-symbol key types its [top] symbol
     * while [upperSymbols] holds (Shift pressed by hand, one letter only: the automatic capital at
     * the start of a sentence and Caps Lock do not change a digit into a symbol).
     */
    /**
     * What a flick (a drag straight down) on this key types, or null when the key has none. A two-symbol key
     * flicks its other symbol: the top one, or the bottom one while Shift waits for it ([upperSymbols]). On a
     * tablet a letter key flicks its corner symbol.
     */
    fun flickSymbol(tablet: Boolean, upperSymbols: Boolean): String? = when {
        top != null -> if (upperSymbols) output else top
        tablet && type == KeyType.LETTER -> hint
        else -> null
    }

    fun resolvedOutput(shift: ShiftState, upperSymbols: Boolean = false): String = when {
        top != null && upperSymbols -> top
        type == KeyType.LETTER && shift.isUpper -> output.uppercase(UZ_LOCALE)
        else -> output
    }

    companion object {
        const val WEIGHT_NORMAL = 1.0f
        const val WEIGHT_WIDE = 1.5f

        /** The `?123` / `ABC` key: a little narrower than shift and enter. */
        const val WEIGHT_LAYER = 1.25f

        /** Space bar; with the other bottom keys the row adds up to 10 units. */
        const val WEIGHT_SPACE = 4.0f

        /** The period key, right of the space bar. */
        const val WEIGHT_PERIOD = 1.25f

        /** Uzbek locale drives the casing of `i`, `ʼ` and the new diacritics. */
        val UZ_LOCALE: java.util.Locale = java.util.Locale.forLanguageTag("uz")
    }
}
