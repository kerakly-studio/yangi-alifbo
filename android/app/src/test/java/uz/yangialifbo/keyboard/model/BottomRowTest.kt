package uz.yangialifbo.keyboard.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.ime.PaletteGrid

/** The bottom row, shared by every variant, language and layer. */
class BottomRowTest {

    private fun bottom(
        layer: LayerState = LayerState.LETTERS,
        language: KeyboardLanguage = Languages.UZ_NEW,
        variant: LayoutVariant = LayoutVariant.DEFAULT,
    ): KeyRow = KeyboardLayouts.of(layer, language, variant).rows.last()

    @Test
    fun weightsAreTheProposedOnesAndAddUpToTenUnits() {
        val row = bottom()
        assertEquals(
            listOf(1.25f, 1f, 1f, 4f, 1.25f, 1.5f),
            row.keys.map { it.weight },
        )
        assertEquals(10f, row.totalWeight, 0.0001f)
    }

    @Test
    fun theOrderIsLayerCommaGlobeSpacePeriodEnter() {
        assertEquals(
            listOf(KeyType.SYMBOLS, KeyType.COMMA, KeyType.GLOBE, KeyType.SPACE, KeyType.PUNCTUATION, KeyType.ENTER),
            bottom().keys.map { it.type },
        )
    }

    @Test
    fun theCommaIsLeftOfTheSpaceBarAndThePeriodRightOfIt() {
        for (layer in LayerState.entries) {
            val keys = bottom(layer).keys
            val space = keys.indexOfFirst { it.type == KeyType.SPACE }
            val comma = keys.single { it.type == KeyType.COMMA }
            val period = keys.single { it.type == KeyType.PUNCTUATION }
            assertEquals("$layer comma", ",", comma.output)
            assertEquals("$layer period", ".", period.output)
            assertTrue("$layer comma left", keys.indexOf(comma) < space)
            assertTrue("$layer period right", keys.indexOf(period) > space)
            // A long press on the comma opens the period key's palette.
            assertEquals("$layer comma palette", period.longPress, comma.longPress)
            assertEquals("$layer comma anchor", period.longPressAnchor, comma.longPressAnchor)
            assertEquals("$layer comma columns", period.longPressColumns, comma.longPressColumns)
        }
    }

    @Test
    fun theClipboardKeyIsGoneFromTheBottomRowOnEveryLayer() {
        for (language in Languages.ALL) {
            for (layer in LayerState.entries) {
                assertTrue(
                    "${language.id} $layer",
                    bottom(layer, language).keys.none { it.type == KeyType.CLIPBOARD },
                )
            }
        }
    }

    @Test
    fun theLayerKeyKeepsItsWidthOnEveryLayer() {
        for (layer in LayerState.entries) {
            assertEquals("$layer", 1.25f, bottom(layer).keys.first().weight, 0f)
        }
    }

    @Test
    fun thePeriodKeyTypesAPeriodAndItsPaletteHasThePeriodAboveIt() {
        val comma = bottom().keys.first { it.type == KeyType.PUNCTUATION }
        assertEquals(".", comma.label)
        assertEquals(".", comma.output)
        // Reading order, top row first: ": ; -" over "! ? . ʼ".
        assertEquals(listOf(":", ";", "-", "!", "?", ".", "ʼ"), comma.longPress)
        assertEquals(".", comma.longPress[comma.longPressAnchor])
        assertEquals(4, comma.longPressColumns)
        // Narrower than a normal key (the 0.75 to 0.8 the design asks for).
        assertTrue(comma.longPressCellScale in 0.75f..0.8f)
    }

    @Test
    fun thePaletteIsTwoBottomAlignedRowsWithThePeriodInTheBottomRowAndColumnTwo() {
        val comma = bottom().keys.first { it.type == KeyType.PUNCTUATION }
        val grid = PaletteGrid(comma.longPress.size, comma.longPressColumns, 100, 50, 6, bottomAligned = true)
        assertEquals(2, grid.rows)
        assertEquals(1 to 2, grid.cellOf(comma.longPressAnchor)) // bottom row, third column
        // The top row ": ; -" is right-aligned: it sits above "? . ʼ".
        assertEquals(1 to 1, grid.cellOf(comma.longPress.indexOf("?")))
        assertEquals(0 to 1, grid.cellOf(comma.longPress.indexOf(":")))
        assertEquals(0 to 2, grid.cellOf(comma.longPress.indexOf(";")))
        assertEquals(0 to 3, grid.cellOf(comma.longPress.indexOf("-")))
        assertEquals(1 to 3, grid.cellOf(comma.longPress.indexOf("ʼ")))
        assertEquals(1 to 0, grid.cellOf(comma.longPress.indexOf("!")))
    }

    @Test
    fun theSymbolPagesBottomRowMatchesTheLettersOne() {
        val letters = bottom(LayerState.LETTERS)
        for (layer in listOf(LayerState.SYMBOLS1, LayerState.SYMBOLS2)) {
            val symbols = bottom(layer)
            assertEquals(letters.keys.map { it.type }, symbols.keys.map { it.type })
            assertEquals(letters.keys.map { it.weight }, symbols.keys.map { it.weight })
            assertEquals(
                letters.keys.first { it.type == KeyType.PUNCTUATION }.longPress,
                symbols.keys.first { it.type == KeyType.PUNCTUATION }.longPress,
            )
        }
    }

    @Test
    fun arabicAndPersianPutTheTashkilAboveAndTheMirroredCommaMarksNextToTheAnchor() {
        for (id in listOf("ar", "fa")) {
            val language = Languages.byId(id)
            val key = bottom(language = language).keys.first { it.type == KeyType.PUNCTUATION }
            // 8 tashkil in the two upper rows, then the bottom row: ؟ ؛ ، .
            assertEquals(language.periodLongPress + listOf("؟", "؛", "،", "."), key.longPress)
            assertEquals(4, key.longPressColumns)
            // The period sits above its key, the primary Arabic comma to its left.
            assertEquals(".", key.longPress[key.longPressAnchor])
            assertEquals("،", key.longPress[key.longPressAnchor - 1])
            val grid = PaletteGrid(key.longPress.size, key.longPressColumns, 100, 50, 6, bottomAligned = true)
            assertEquals(3, grid.rows)
            assertEquals(3, grid.columnOf(key.longPressAnchor))
            assertEquals(2, grid.cellOf(key.longPressAnchor).first)
            // The comma key left of the globe types the Arabic comma.
            assertEquals("،", bottom(language = language).keys.single { it.type == KeyType.COMMA }.output)
        }
    }

    // region URL and e-mail fields

    private fun field(kind: FieldKind) =
        KeyboardLayouts.of(LayerState.LETTERS, fieldKind = kind).rows.last().keys.first { it.type == KeyType.PUNCTUATION }

    private fun left(kind: FieldKind) =
        KeyboardLayouts.of(LayerState.LETTERS, fieldKind = kind).rows.last().keys.single { it.type == KeyType.COMMA }

    @Test
    fun aUrlFieldGetsAPeriodKeyWithUrlMarks() {
        val key = field(FieldKind.URL)
        assertEquals(".", key.label)
        assertEquals(".", key.output)
        assertEquals(listOf(",", "/", "-", "_", ":"), key.longPress)
        assertEquals("/", key.longPress[key.longPressAnchor])
        assertEquals("/", left(FieldKind.URL).output)
    }

    @Test
    fun anEmailFieldGetsAPeriodKeyWithEmailMarks() {
        val key = field(FieldKind.EMAIL)
        assertEquals(".", key.label)
        assertEquals(".", key.output)
        assertEquals(listOf(",", "@", "-", "_"), key.longPress)
        assertEquals("@", key.longPress[key.longPressAnchor])
        assertEquals("@", left(FieldKind.EMAIL).output)
    }

    @Test
    fun aPlainTextFieldHasACommaAndAPeriod() {
        assertEquals(",", left(FieldKind.TEXT).output)
        assertEquals(".", field(FieldKind.TEXT).output)
    }

    @Test
    fun theUrlAndEmailKeyIsTheSameOnEveryLayerAndLanguageAndKeepsItsWidth() {
        for (kind in listOf(FieldKind.URL, FieldKind.EMAIL)) {
            for (layer in LayerState.entries) {
                for (language in listOf(Languages.UZ_NEW, Languages.byId("ar"), Languages.byId("ru"))) {
                    val row = KeyboardLayouts.of(layer, language, fieldKind = kind).rows.last()
                    val key = row.keys.first { it.type == KeyType.PUNCTUATION }
                    assertEquals("$kind $layer ${language.id}", ".", key.output)
                    assertEquals(1.25f, key.weight, 0f)
                    assertEquals(10f, row.totalWeight, 0.0001f)
                }
            }
        }
    }

    @Test
    fun theFieldKindFollowsTheInputType() {
        val text = android.text.InputType.TYPE_CLASS_TEXT
        assertEquals(FieldKind.TEXT, FieldKind.of(text))
        assertEquals(FieldKind.TEXT, FieldKind.of(text or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES))
        assertEquals(FieldKind.URL, FieldKind.of(text or android.text.InputType.TYPE_TEXT_VARIATION_URI))
        assertEquals(FieldKind.EMAIL, FieldKind.of(text or android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS))
        assertEquals(FieldKind.EMAIL, FieldKind.of(text or android.text.InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS))
        assertEquals(FieldKind.TEXT, FieldKind.of(text or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD))
        // The same variation bits in another class are not a URL.
        assertEquals(FieldKind.NUMBER, FieldKind.of(android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_TEXT_VARIATION_URI))
        assertEquals(FieldKind.TEXT, FieldKind.of(android.text.InputType.TYPE_NULL))
    }

    // endregion
}
