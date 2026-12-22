package uz.yangialifbo.keyboard.model

import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.ime.TabletSizing

/**
 * The tablet letter pages (IPAD_PLAN.md, sections 4 and 5), built from the same [LanguageLayout] as the
 * phone's, with no toolbar:
 *
 * ```
 * LARGE (13 inch class)                      MEDIUM (11 inch class)
 * ` 1 2 3 4 5 6 7 8 9 0 - =   ⌫              ⇥ Q Ş E R T Y U I O P  ⌫
 * ⇥ Q W E R T Y U I O P Ö Ğ \               ⇪/UZ A S D F G H J K L Ğ Ö ʼ  ⏎
 * ⇪/UZ A S D F G H J K L ; ʼ  ⏎             ⇧ Z X Ç V B N M  ⇧
 * ⇧ Z X Ç V B N M , . /  ⇧                  🌐 ?123 😀 📋 [  space  ] , !  . ?  ⌨↓
 * 🌐 ?123 😀 📋 [   space   ] ?123 ⌨↓
 * ```
 *
 * The MEDIUM drawing is Uzbek (new alphabet); the other languages keep the system keyboard's rows: no
 * Enter after the home row, `, !` `. ?` and Enter on the third row, `?123` on both sides of the space bar.
 *
 * LARGE has a permanent number row of two-symbol keys: a tap types the bottom symbol, a manual Shift (and
 * later a downward flick) the top one. The language's extra letters (`ö ğ ʼ` on the default layout, its
 * [LanguageLayout.toolbarLetters]) take the place of the system keyboard's `[ ] \ ; '` keys; the symbols
 * they push out move to the long-press palette of a neighbouring key. MEDIUM has no number row, and each
 * letter shows its digit or symbol in the corner, like the 11 inch system keyboard.
 */
object LargeLayouts {

    /** Row width in key units: every row is stretched (by its wide keys) to the same total. */
    private const val UNITS_LARGE = 14.6f
    private const val UNITS_MEDIUM = 13.6f

    /** The 11 inch system keyboard's Tab key over its 56pt letter key. */
    private const val MEDIUM_TAB_WEIGHT = 1.295f

    /** The Uzbek MEDIUM home row: a narrow language key, and an Enter at least this wide. */
    private const val MEDIUM_LANGUAGE_WEIGHT = 1.2f
    private const val MEDIUM_ENTER_WEIGHT = 1.7f

    /** Long press on these Latin letters offers the new letter first. */
    private val NEW_FOR_OLD = mapOf("s" to "ş", "c" to "ç")

    /**
     * The 13 inch system keyboard's rows add up to a little different totals (its letter key is 64pt in all of them):
     * the caps row 14.7, the shift row 14.8, the bottom row 15.4 with our extra emoji and clipboard keys.
     */
    private const val UNITS_LARGE_CAPS_ROW = 14.7f
    private const val UNITS_LARGE_SHIFT_ROW = 14.8f
    private const val UNITS_LARGE_BOTTOM = 15.4f

    private val NUMBER_ROW_LABELS = setOf("`", "1", "2", "3", "4", "5", "6", "7", "8", "9", "0", "-", "=")

    /** A key of the number row: the system keyboard draws its two symbols smaller than a letter row's. */
    fun isNumberRowKey(key: Key): Boolean = key.top != null && key.label in NUMBER_ROW_LABELS

    private val NUMBER_PAIRS: List<Pair<String, String>> = listOf(
        "`" to "~", "1" to "!", "2" to "@", "3" to "#", "4" to "$", "5" to "%", "6" to "^",
        "7" to "&", "8" to "*", "9" to "(", "0" to ")", "-" to "_", "=" to "+",
    )

    /** The system keyboard's `[ ] \ ; '` keys, bottom symbol first, in the order they sit on the rows. */
    private val SLOTS: List<Pair<String, String>> = listOf(
        "[" to "{", "]" to "}", "\\" to "|", ";" to ":", "'" to "\"",
    )

    /** The slots the language's extra letters take, in this order: after the first two, the `'` key. */
    private val SLOT_ORDER = listOf(0, 1, 4, 2, 3)

    /** What the 11 inch system keyboard draws in the corner of each letter key, row by row. */
    private val CORNER_SYMBOLS: List<List<String>> = listOf(
        CommonKeys.DIGIT_HINTS,
        listOf("@", "#", "$", "&", "*", "(", ")", "'", "\""),
        listOf("%", "-", "+", "=", "/", ";", ":"),
    )

    /**
     * @param multiLanguage several languages are enabled: the key at the start of the third row is the
     *   language switch; otherwise it is Caps Lock.
     * @param uzbek the Uzbek new alphabet, whose MEDIUM page has rows of its own (see above).
     */
    fun letters(
        layout: LanguageLayout,
        screen: ScreenClass,
        spaceLabel: String,
        punctuation: PunctuationKey,
        multiLanguage: Boolean,
        showGlobe: Boolean = true,
        numberRowEnabled: Boolean = false,
        uzbek: Boolean = false,
    ): KeyboardLayout {
        require(screen != ScreenClass.PHONE) { "the phone has its own builder" }
        // The corner hints of the phone layout (`ö` on `o`) are for a keyboard that has no key for them.
        val clean = layout.copy(hints = emptyMap())
        val rows = if (screen == ScreenClass.LARGE) {
            large(clean, spaceLabel, punctuation, multiLanguage, showGlobe)
        } else {
            medium(clean, spaceLabel, punctuation, multiLanguage, showGlobe, numberRowEnabled, uzbek)
        }
        return KeyboardLayout(LayerState.LETTERS, rows)
    }

    // region LARGE

    private fun large(
        layout: LanguageLayout,
        spaceLabel: String,
        punctuation: PunctuationKey,
        multiLanguage: Boolean,
        showGlobe: Boolean,
    ): List<KeyRow> {
        val letters = layout.rows.map { row -> row.map { LetterLayoutBuilder.letterKey(it, layout = layout) } }
        val slots = slotKeys(layout)

        val numberRow = numberRowKeys()

        val first = fit(listOf(tabKey()) + letters[0] + slots.take(3), UNITS_LARGE) { it.type == KeyType.TAB }
        val second = fit(
            listOf(capsOrLanguageKey(spaceLabel, multiLanguage)) + letters[1] + slots.drop(3) + enterKey(),
            UNITS_LARGE_CAPS_ROW,
        ) { it.type == KeyType.ENTER }
        val third = fit(
            listOf(CommonKeys.shiftKey()) + letters[2] + commaKey(punctuation, "<") + periodKey(punctuation, ">") +
                Key(label = "/", top = "?") + CommonKeys.shiftKey(),
            UNITS_LARGE_SHIFT_ROW,
        ) { it.type == KeyType.SHIFT }
        val bottom = bottomRow(CommonKeys.symbolsEntryKey(), spaceLabel, UNITS_LARGE_BOTTOM, showGlobe)
        return listOf(KeyRow(numberRow, TabletSizing.NUMBER_ROW_FACTOR), KeyRow(first), KeyRow(second), KeyRow(third), bottom)
    }

    /**
     * The five keys at the ends of the first two rows: the system keyboard's `[{ ]} \| ;: '"`, with the
     * language's extra letters taking the first slots of [SLOT_ORDER]. The symbols a letter pushes out go to
     * the long-press palette of the first of the slots `\\|`, `;:`, `'"` that is left (dropped when none is).
     */
    private fun slotKeys(layout: LanguageLayout): List<Key> {
        val extras = layout.toolbarLetters.take(SLOT_ORDER.size)
        val taken = HashMap<Int, String>()
        extras.forEachIndexed { index, letter -> taken[SLOT_ORDER[index]] = letter }
        val pushedOut = ArrayList<String>()
        for (slot in taken.keys.sorted()) {
            val (bottom, top) = SLOTS[slot]
            if (slot == 4 && taken[slot] == UzAlphabet.TUTUQ) continue // the tutuq key keeps the `"` on top
            pushedOut += bottom
            pushedOut += top
        }
        // Bottom symbols first, then the top ones: `[ ] { }`.
        val ordered = pushedOut.filterIndexed { i, _ -> i % 2 == 0 } + pushedOut.filterIndexed { i, _ -> i % 2 == 1 }
        val target = listOf(2, 3, 4).firstOrNull { it !in taken }
        return SLOTS.indices.map { slot ->
            val letter = taken[slot]
            when {
                letter != null -> {
                    val key = LetterLayoutBuilder.letterKey(letter, layout = layout)
                    if (slot == 4 && letter == UzAlphabet.TUTUQ) key.copy(top = "\"") else key
                }
                else -> {
                    val (bottom, top) = SLOTS[slot]
                    val palette = when {
                        slot == 4 -> CommonKeys.STRAIGHT_QUOTE_FAMILY
                        slot == target -> listOf(bottom, top) + ordered
                        else -> emptyList()
                    }
                    Key(label = bottom, top = top, longPress = palette)
                }
            }
        }
    }

    // endregion

    // region MEDIUM

    private fun medium(
        layout: LanguageLayout,
        spaceLabel: String,
        punctuation: PunctuationKey,
        multiLanguage: Boolean,
        showGlobe: Boolean,
        numberRowEnabled: Boolean = false,
        uzbek: Boolean = false,
    ): List<KeyRow> {
        val letters = layout.rows.mapIndexed { r, row ->
            row.mapIndexed { i, letter ->
                val corner = CORNER_SYMBOLS.getOrNull(r)?.getOrNull(i)
                val key = LetterLayoutBuilder.letterKey(letter, hint = corner, digit = corner, layout = layout)
                // A pinned palette is used as is, so the corner symbol is added to it.
                val full = if (corner != null && corner !in key.longPress) key.copy(longPress = key.longPress + corner) else key
                val new = NEW_FOR_OLD[letter]
                if (uzbek && new != null) full.copy(longPress = listOf(new) + (full.longPress - new), longPressAnchor = 0) else full
            }
        }
        // The language's extra letters end the home row, in order: Ö Ğ ʼ (swapped: toolbar[1], toolbar[0], toolbar[2]).
        val toolbar = layout.toolbarLetters
        val extras = (if (toolbar.size >= 2) listOf(toolbar[1], toolbar[0]) + toolbar.drop(2) else toolbar)
            .map { LetterLayoutBuilder.letterKey(it, layout = layout) }

        // Letters in tabletRow3Letters stay in rows[0] for phone but move to row 3 on MEDIUM.
        val row3ExtraSet = layout.tabletRow3Letters.toSet()
        val row3Extras = layout.tabletRow3Letters.map { LetterLayoutBuilder.letterKey(it, layout = layout) }
        val row1Letters = if (row3ExtraSet.isNotEmpty()) letters[0].filter { it.label !in row3ExtraSet } else letters[0]

        val numberRow = if (numberRowEnabled) listOf(KeyRow(numberRowKeys(), TabletSizing.NUMBER_ROW_FACTOR)) else emptyList()
        val first = fit(listOf(tabKey(MEDIUM_TAB_WEIGHT)) + row1Letters + (if (numberRowEnabled) emptyList() else listOf(CommonKeys.backspaceKey())), UNITS_MEDIUM) {
            it.type == KeyType.BACKSPACE
        }
        if (uzbek) {
            val home = letters[1] + extras
            // A home row of twelve letters (`qwerty_uz`) is wider than the page: its keys give a little.
            val homeUnits = maxOf(UNITS_MEDIUM, MEDIUM_LANGUAGE_WEIGHT + home.size + MEDIUM_ENTER_WEIGHT)
            val second = fit(
                listOf(capsOrLanguageKey(spaceLabel, multiLanguage, MEDIUM_LANGUAGE_WEIGHT)) + home + enterKey(),
                homeUnits,
            ) { it.type == KeyType.ENTER }
            val third = fit(listOf(CommonKeys.shiftKey()) + letters[2] + CommonKeys.shiftKey(), UNITS_MEDIUM) {
                it.type == KeyType.SHIFT
            }
            val marks = listOf(
                flickFirst(commaKey(punctuation, "!")),
                flickFirst(periodKey(punctuation, "?")),
            )
            val bottom = bottomRow(CommonKeys.symbolsEntryKey(), spaceLabel, UNITS_MEDIUM, showGlobe, marks)
            return numberRow + listOf(KeyRow(first), KeyRow(second), KeyRow(third), bottom)
        }
        val second = fit(
            listOf(capsOrLanguageKey(spaceLabel, multiLanguage, weight = 1.6f)) + letters[1] + extras,
            UNITS_MEDIUM,
        ) { it.type == KeyType.CAPS_LOCK || it.type == KeyType.LANGUAGE }
        val third = if (row3Extras.isNotEmpty()) {
            fit(
                listOf(CommonKeys.shiftKey()) + letters[2] + row3Extras + enterKey(),
                UNITS_MEDIUM,
            ) { it.type == KeyType.SHIFT || it.type == KeyType.ENTER }
        } else {
            fit(
                listOf(CommonKeys.shiftKey()) + letters[2] + commaKey(punctuation, "!") + periodKey(punctuation, "?") +
                    enterKey(),
                UNITS_MEDIUM,
            ) { it.type == KeyType.SHIFT || it.type == KeyType.ENTER }
        }
        val bottom = bottomRow(CommonKeys.symbolsEntryKey(), spaceLabel, UNITS_MEDIUM, showGlobe)
        return numberRow + listOf(KeyRow(first), KeyRow(second), KeyRow(third), bottom)
    }

    // endregion

    // region CYRILLIC TABLET

    /**
     * Full Cyrillic tablet layout (uz_cyrl), same for LARGE and MEDIUM (QISM 6).
     * Row 0: 13 digit/letter-primary keys (digit/letter on press, symbol via flick/long-press) + ⌫1.5u
     *        Same height as letter rows (no NUMBER_ROW_FACTOR).
     * Row 1: ё й ц у к е н г ш щ з х ъ + Enter(1.5u, L-top, mergeWithBelow)
     * Row 2: ЎЗ(1.5u) + ф ы в а п р о л д ж э + Enter(2.0u, L-bottom)
     * Row 3: Shift(2.0u) + я ч с м и т ь б ю + [?/] + Shift(2.5u)
     * Row 4: ?123(1.5u) emoji(1u) clipboard(1u) space(7.5u) ?123(2u) hide(1.5u)
     */
    fun cyrillicTablet(
        spaceLabel: String,
        punctuation: PunctuationKey,
        multiLanguage: Boolean,
        showGlobe: Boolean,
    ): KeyboardLayout {
        val units = 14.5f

        // Row 0: digits/letters PRIMARY, symbol secondary (hint + longPress)
        // 13 keys × 1u + ⌫ 1.5u = 14.5u. Same row height as letter rows (no NUMBER_ROW_FACTOR).
        data class Row0Key(val primary: String, val secondary: String, val isLetter: Boolean = false)
        val row0Spec = listOf(
            Row0Key("`", "~"),
            Row0Key("1", "!"),
            Row0Key("2", "\""),
            Row0Key("ў", "3", isLetter = true),
            Row0Key("қ", "4", isLetter = true),
            Row0Key("5", "%"),
            Row0Key("6", ":"),
            Row0Key("ғ", "7", isLetter = true),
            Row0Key("8", "*"),
            Row0Key("9", "("),
            Row0Key("0", ")"),
            Row0Key("ҳ", "-", isLetter = true),
            Row0Key("=", "+"),
        )
        val row0 = row0Spec.map { (primary, secondary, isLetter) ->
            Key(label = primary, output = primary, type = KeyType.LETTER,
                hint = secondary, longPress = listOf(secondary))
        } + listOf(CommonKeys.backspaceKey().copy(weight = 1.5f))

        // Row 1: ё + 12 letters (no hints) + Enter 1.5u (L-top, mergeWithBelow)
        val row1Letters = listOf("ё","й","ц","у","к","е","н","г","ш","щ","з","х","ъ")
            .map { Key(label = it, output = it, type = KeyType.LETTER) }
        val enterMerge = Key(label = "", output = "", weight = 1.5f, type = KeyType.ENTER,
            iconRes = R.drawable.ic_key_enter, mergeWithBelow = true)
        val row1 = row1Letters + listOf(enterMerge)  // 13 × 1u + 1.5u = 14.5u, no fit needed

        // Row 2: ЎЗ(1.5u) + 11 letters (hints) + Enter(2.0u, L-bottom)
        val row2Letters = listOf("ф","ы","в","а","п","р","о","л","д","ж","э")
            .map { Key(label = it, output = it, type = KeyType.LETTER) }
        val row2Hints = listOf("@", "#", "$", "&", "*", "(", ")", "'", "\"", null, null)
        val row2LetterKeys = row2Letters.mapIndexed { i, key ->
            val hint = row2Hints.getOrNull(i)
            if (hint != null) key.copy(hint = hint, longPress = listOf(hint)) else key
        }
        val capsKey = if (multiLanguage) {
            Key(label = spaceLabel, output = "", weight = 1.5f, type = KeyType.LANGUAGE)
        } else {
            Key(label = "", output = "", weight = 1.5f, type = KeyType.CAPS_LOCK,
                iconRes = R.drawable.ic_key_caps_lock)
        }
        val enterNormal = Key(label = "", output = "", weight = 2.0f, type = KeyType.ENTER,
            iconRes = R.drawable.ic_key_enter)
        val row2 = listOf(capsKey) + row2LetterKeys + listOf(enterNormal)  // 1.5+11+2.0=14.5u

        // Row 3: Shift(2.0u) + 9 letters (hints) + [?/](1u) + Shift(2.5u) = 14.5u
        val row3Letters = listOf("я","ч","с","м","и","т","ь","б","ю")
        val row3Hints = listOf("%", "-", "+", "=", "/", ";", ":")
        val row3LetterKeys = row3Letters.mapIndexed { i, letter ->
            val hint = row3Hints.getOrNull(i)
            val key = Key(label = letter, output = letter, type = KeyType.LETTER)
            if (hint != null) key.copy(hint = hint, longPress = listOf(hint)) else key
        }
        val slashQ = Key(label = "?", output = "?", type = KeyType.PUNCTUATION,
            hint = "/", longPress = listOf("?", "/", "\\", "|"))
        val row3 = listOf(CommonKeys.shiftKey().copy(weight = 2.0f)) +
            row3LetterKeys +
            listOf(slashQ, CommonKeys.shiftKey().copy(weight = 2.5f))

        // Row 4: ?123(1.5) emoji(1) clipboard(1) space(7.5) ?123(2) hide(1.5) = 14.5u
        val layerKey = CommonKeys.symbolsEntryKey()
        val bottomKeys = listOfNotNull(
            Key(label = "", output = "", weight = 1f, type = KeyType.GLOBE,
                iconRes = R.drawable.ic_key_globe).takeIf { showGlobe },
            layerKey.copy(weight = 1.5f),
            ToolbarBuilder.emojiKey().copy(weight = 1f, flat = false),
            ToolbarBuilder.clipboardKey().copy(weight = 1f, flat = false,
                iconRes = R.drawable.ic_key_clipboard_history),
            Key(label = "", output = " ", weight = 5f, type = KeyType.SPACE,
                hint = spaceLabel.ifEmpty { null }),
            layerKey.copy(weight = 2.0f),
            Key(label = "", output = "", weight = 1.5f, type = KeyType.HIDE_KEYBOARD,
                iconRes = R.drawable.ic_key_hide_keyboard),
        )
        val bottom = KeyRow(
            fit(bottomKeys, units) { it.type == KeyType.SPACE },
        )

        return KeyboardLayout(
            LayerState.LETTERS,
            listOf(
                KeyRow(row0),   // same height as letter rows (no NUMBER_ROW_FACTOR)
                KeyRow(row1),
                KeyRow(row2),
                KeyRow(row3),
                bottom,
            ),
        )
    }

    // endregion

    /**
     * The bottom row of every tablet page: `🌐 ?123 😀 📋 [space] ?123 ⌨↓`. The two layer keys are the same
     * key (`?123` on the letters, `ABC` on the symbol pages); the language's comma and period are on the
     * third letter row instead. With [marks] (the Uzbek MEDIUM letters) those keys stand right of the
     * space bar, in the place of the second layer key.
     */
    fun bottomRow(
        layerKey: Key,
        spaceLabel: String,
        units: Float,
        showGlobe: Boolean = true,
        marks: List<Key> = emptyList(),
    ): KeyRow {
        // The weights are the system keyboard's widths over its 64pt (13 inch) or 56pt (11 inch) letter key.
        val large = units >= UNITS_LARGE_BOTTOM
        val side = if (large) 1.45f else 1.06f
        val wide = if (large) 2.25f else 1.59f
        return KeyRow(
            fit(
                listOfNotNull(
                    // Without a keyboard to switch to the globe is left out; the space key takes over its width.
                    Key(label = "", output = "", weight = side, type = KeyType.GLOBE, iconRes = R.drawable.ic_key_globe)
                        .takeIf { showGlobe },
                    layerKey.copy(weight = side),
                    ToolbarBuilder.emojiKey().copy(weight = 1f, flat = false),
                    // Not the phone toolbar's clipboard: it would read as the paste button of the system's shortcut bar.
                    ToolbarBuilder.clipboardKey().copy(weight = 1f, flat = false, iconRes = R.drawable.ic_key_clipboard_history),
                    Key(label = "", output = " ", weight = 5f, type = KeyType.SPACE, hint = spaceLabel.ifEmpty { null }),
                ) + marks.ifEmpty { listOf(layerKey.copy(weight = wide)) } + listOf(
                    Key(label = "", output = "", weight = wide, type = KeyType.HIDE_KEYBOARD, iconRes = R.drawable.ic_key_hide_keyboard),
                ),
                units,
            ) { it.type == KeyType.SPACE },
        )
    }

    /** The number row of the large layout: 13 two-symbol keys and backspace. Also on the symbol pages. */
    fun numberRowKeys(): List<Key> = fit(
        NUMBER_PAIRS.map { (bottom, top) ->
            Key(label = bottom, top = top, longPress = SymbolLayers.LONG_PRESS[bottom].orEmpty())
        } + CommonKeys.backspaceKey(),
        UNITS_LARGE,
    ) { it.type == KeyType.BACKSPACE }

    internal fun tab() = tabKey()
    internal fun enter() = enterKey()

    /** The row's total in key units for [screen], so other pages of the same screen line up. */
    fun unitsOf(screen: ScreenClass): Float = if (screen == ScreenClass.LARGE) UNITS_LARGE else UNITS_MEDIUM
    fun capsUnitsOf(screen: ScreenClass): Float = if (screen == ScreenClass.LARGE) UNITS_LARGE_CAPS_ROW else UNITS_MEDIUM
    fun bottomUnitsOf(screen: ScreenClass): Float = if (screen == ScreenClass.LARGE) UNITS_LARGE_BOTTOM else UNITS_MEDIUM

    private fun tabKey(weight: Float = 1.6f) = Key(label = "", output = "\t", weight = weight, type = KeyType.TAB, iconRes = R.drawable.ic_key_tab)

    private fun enterKey() =
        Key(label = "", output = "", weight = 1.7f, type = KeyType.ENTER, iconRes = R.drawable.ic_key_enter)

    private fun capsOrLanguageKey(spaceLabel: String, multiLanguage: Boolean, weight: Float = 1.85f): Key =
        if (multiLanguage) {
            Key(label = spaceLabel, output = "", weight = weight, type = KeyType.LANGUAGE)
        } else {
            Key(label = "", output = "", weight = weight, type = KeyType.CAPS_LOCK, iconRes = R.drawable.ic_key_caps_lock)
        }

    private fun commaKey(punctuation: PunctuationKey, top: String) = Key(
        label = punctuation.comma,
        output = punctuation.comma,
        type = KeyType.COMMA,
        longPress = punctuation.variants,
        longPressAnchor = punctuation.anchor,
        longPressColumns = punctuation.columns,
        longPressCellScale = punctuation.cellScale,
        top = top,
    )

    /** Long press, lifted without sliding, types the symbol a flick types; a field palette without it stays. */
    private fun flickFirst(key: Key): Key {
        val at = key.longPress.indexOf(key.top)
        return if (at < 0) key else key.copy(longPressAnchor = at)
    }

    private fun periodKey(punctuation: PunctuationKey, top: String) = Key(
        label = punctuation.label,
        output = punctuation.output,
        type = KeyType.PUNCTUATION,
        longPress = punctuation.variants,
        longPressAnchor = punctuation.anchor,
        longPressColumns = punctuation.columns,
        longPressCellScale = punctuation.cellScale,
        top = top,
    )

    /**
     * Gives the keys [flex] picks the width that makes the row [units] wide (never below one unit each),
     * so rows of different content still end at the same edge and the keys of different rows have the
     * same width.
     */
    internal fun fit(keys: List<Key>, units: Float, flex: (Key) -> Boolean): List<Key> {
        val flexCount = keys.count(flex)
        if (flexCount == 0) return keys
        val fixed = keys.filterNot(flex).sumOf { it.weight.toDouble() }.toFloat()
        val each = ((units - fixed) / flexCount).coerceAtLeast(1f)
        return keys.map { if (flex(it)) it.copy(weight = each) else it }
    }
}
