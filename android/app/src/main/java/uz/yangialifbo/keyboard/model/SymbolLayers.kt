package uz.yangialifbo.keyboard.model

import uz.yangialifbo.keyboard.ime.TabletSizing
import uz.yangialifbo.keyboard.ime.RtlSupport
import uz.yangialifbo.keyboard.model.Key.Companion.WEIGHT_WIDE

/**
 * The two symbol pages reached through `?123`, laid out like the iPhone's:
 *
 * ```
 * page 1 (?123)          page 2 (#+=)
 * 1 2 3 4 5 6 7 8 9 0    [ ] { } # % ^ * + =
 * - / : ; ( ) $ & @ "    _ \ | ~ < > € £ ¥ •
 * #+=  . , ? ! ʼ  ⌫      123  . , ? ! ʼ  ⌫
 * ```
 *
 * The five punctuation keys of the third row are wider than a letter key. Letters never
 * appear here — they live only in [UzAlphabet]. Both pages have the **same row count as
 * the letter layer**, so switching between `ABC` and `?123` never resizes the keyboard.
 */
object SymbolLayers {

    private val DIGITS = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")

    private val PAGE_1_ROW = listOf("-", "/", ":", ";", "(", ")", "$", "&", "@", "\"")
    private val PAGE_2_ROWS = listOf(
        listOf("[", "]", "{", "}", "#", "%", "^", "*", "+", "="),
        listOf("_", "\\", "|", "~", "<", ">", "€", "£", "¥", "•"),
    )

    /** The third row's five marks, the same on both pages. */
    private val MARKS = listOf(".", ",", "?", "!", UzAlphabet.TUTUQ)

    /** Width of each of the five marks: with two 1.5 framing keys the row adds up to 10. */
    private const val MARK_WEIGHT = 1.4f

    /** Long press on a symbol: its own glyph first (it sits right above the key), then the extras. */
    val LONG_PRESS: Map<String, List<String>> = mapOf(
        "." to listOf(".", "…"),
        "?" to listOf("?", "¿"),
        "!" to listOf("!", "¡"),
        UzAlphabet.TUTUQ to listOf(UzAlphabet.TUTUQ, "'", "‘", "’", "‚"),
        "\"" to listOf("\"", "“", "”", "„", "«", "»"),
        "-" to listOf("-", "–", "—", "•"),
        "$" to listOf("$", "€", "£", "¥", "₽", "₸", "₹", "¢"),
        "0" to listOf("0", "°"),
    )

    /** The apostrophe and its variants: typing one on a symbol page goes back to the letters. */
    private val APOSTROPHES = setOf(UzAlphabet.TUTUQ, "'", "‘", "’", "‚")

    fun returnsToLetters(text: String): Boolean = text in APOSTROPHES

    /** `#+=` — switches from page one to page two. */
    private fun pageTwoKey(): Key = Key(
        label = "#+=",
        output = LayerState.SYMBOLS2.id,
        weight = WEIGHT_WIDE,
        type = KeyType.SYMBOLS,
    )

    /** `123` — switches from page two back to page one. */
    private fun pageOneKey(): Key = Key(
        label = "123",
        output = LayerState.SYMBOLS1.id,
        weight = WEIGHT_WIDE,
        type = KeyType.SYMBOLS,
    )

    /**
     * Digits, the everyday punctuation and the five marks.
     *
     * @param numberRow when the permanent digit row is on, the page drops its own digit
     *   row and splits its punctuation over two rows of five, keeping the total height
     *   identical to the letter layer.
     */
    fun page1(
        spaceLabel: String = Languages.DEFAULT.spaceLabel,
        numberRow: Boolean = false,
        rtl: Boolean = false,
        punctuation: PunctuationKey = CommonKeys.punctuationKey(FieldKind.TEXT),
        screen: ScreenClass = ScreenClass.PHONE,
        showGlobe: Boolean = true,
    ): KeyboardLayout = build(
        layer = LayerState.SYMBOLS1,
        rows = if (numberRow) PAGE_1_ROW.chunked(5) else listOf(DIGITS, PAGE_1_ROW),
        framingKey = pageTwoKey(),
        spaceLabel = spaceLabel,
        numberRow = numberRow,
        rtl = rtl,
        punctuation = punctuation,
        screen = screen,
        showGlobe = showGlobe,
    )

    /** Brackets, maths operators and currencies. */
    fun page2(
        spaceLabel: String = Languages.DEFAULT.spaceLabel,
        numberRow: Boolean = false,
        rtl: Boolean = false,
        punctuation: PunctuationKey = CommonKeys.punctuationKey(FieldKind.TEXT),
        screen: ScreenClass = ScreenClass.PHONE,
        showGlobe: Boolean = true,
    ): KeyboardLayout = build(
        layer = LayerState.SYMBOLS2,
        rows = PAGE_2_ROWS,
        framingKey = pageOneKey(),
        spaceLabel = spaceLabel,
        numberRow = numberRow,
        rtl = rtl,
        punctuation = punctuation,
        screen = screen,
        showGlobe = showGlobe,
    )

    /**
     * Assembles a page: the optional permanent digit row, the symbol rows, the third row
     * (page switch, the five marks, backspace) and the shared bottom row.
     */
    private fun build(
        layer: LayerState,
        rows: List<List<String>>,
        framingKey: Key,
        spaceLabel: String,
        numberRow: Boolean,
        rtl: Boolean,
        punctuation: PunctuationKey,
        screen: ScreenClass,
        showGlobe: Boolean,
    ): KeyboardLayout {
        if (screen != ScreenClass.PHONE) return tabletPage(layer, framingKey, spaceLabel, screen, showGlobe)
        val keyRows = ArrayList<KeyRow>(rows.size + 3)
        if (numberRow) keyRows += CommonKeys.numberRow()
        rows.forEach { row ->
            keyRows += KeyRow(RtlSupport.mirrorRow(row, rtl).map(::symbolKey))
        }
        keyRows += KeyRow(
            buildList {
                add(framingKey)
                addAll(RtlSupport.mirrorRow(MARKS, rtl).map { symbolKey(it).copy(weight = MARK_WEIGHT) })
                add(CommonKeys.backspaceKey())
            },
        )
        keyRows += CommonKeys.bottomRow(CommonKeys.lettersEntryKey(), spaceLabel, punctuation)
        return KeyboardLayout(layer, keyRows)
    }

    /**
     * A symbol page on a tablet has the structure of the letter page, so switching never resizes it and the keys are
     * as wide as the letters: the two-symbol number row (large only), then rows of 13 and 11 (large) or 12 and 10
     * (medium) symbols, then the marks in the middle of the third row. Page one is the everyday punctuation, page
     * two the brackets, maths and currencies.
     */
    private fun tabletPage(layer: LayerState, framingKey: Key, spaceLabel: String, screen: ScreenClass, showGlobe: Boolean): KeyboardLayout {
        val large = screen == ScreenClass.LARGE
        val units = LargeLayouts.unitsOf(screen)
        val bottomUnits = LargeLayouts.bottomUnitsOf(screen)
        val capsUnits = LargeLayouts.capsUnitsOf(screen)
        val one = layer == LayerState.SYMBOLS1
        val (a, b) = when {
            large && one -> TABLET_1_LARGE
            large -> TABLET_2_LARGE
            one -> TABLET_1_MEDIUM
            else -> TABLET_2_MEDIUM
        }
        val rows = ArrayList<KeyRow>(5)
        if (large) {
            rows += KeyRow(LargeLayouts.numberRowKeys(), TabletSizing.NUMBER_ROW_FACTOR)
            rows += KeyRow(LargeLayouts.fit(listOf(LargeLayouts.tab()) + a.map(::symbolKey), units) { it.type == KeyType.TAB })
        } else {
            rows += KeyRow(LargeLayouts.fit(a.map(::symbolKey) + CommonKeys.backspaceKey(), units) { it.type == KeyType.BACKSPACE })
        }
        val lead = framingKey.copy(weight = if (large) 1.9f else 1.6f)
        rows += KeyRow(LargeLayouts.fit(listOf(lead) + b.map(::symbolKey) + LargeLayouts.enter(), capsUnits) { it.type == KeyType.ENTER })
        val marks = (if (large) TABLET_MARKS_LARGE else TABLET_MARKS_MEDIUM).map(::symbolKey)
        val side = (units - marks.size) / 2f
        rows += KeyRow(listOf(CommonKeys.spacerKey(side)) + marks + CommonKeys.spacerKey(side))
        rows += LargeLayouts.bottomRow(CommonKeys.lettersEntryKey(), spaceLabel, bottomUnits, showGlobe)
        return KeyboardLayout(layer, rows)
    }

    private val TABLET_1_LARGE = Pair(
        listOf("-", "/", ":", ";", "(", ")", "$", "&", "@", "\"", "#", "%", "*"),
        listOf("[", "]", "{", "}", "<", ">", "^", "+", "=", "_", "–"),
    )
    private val TABLET_2_LARGE = Pair(
        listOf("€", "£", "¥", "₽", "₸", "¢", "°", "‰", "©", "®", "™", "§", "¶"),
        listOf("\\", "|", "«", "»", "“", "”", "‚", "„", "‘", "’", "±"),
    )
    private val TABLET_1_MEDIUM = Pair(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0", "-", "/"),
        listOf(":", ";", "(", ")", "$", "&", "@", "\"", "#", "%"),
    )
    private val TABLET_2_MEDIUM = Pair(
        listOf("[", "]", "{", "}", "#", "%", "^", "*", "+", "=", "_", "\\"),
        listOf("|", "~", "<", ">", "€", "£", "¥", "•", "°", "©"),
    )
    private val TABLET_MARKS_LARGE = listOf(".", ",", "?", "!", UzAlphabet.TUTUQ, "'", "•", "…", "¿", "¡")
    private val TABLET_MARKS_MEDIUM = listOf(".", ",", "?", "!", UzAlphabet.TUTUQ, "'", "…", "¿", "¡")

    private fun symbolKey(glyph: String): Key = Key(label = glyph, longPress = LONG_PRESS[glyph].orEmpty())
}
