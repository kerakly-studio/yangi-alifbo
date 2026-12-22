package uz.yangialifbo.keyboard.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The `?123` layer must be two pages that can always get back to `ABC`. */
class KeyboardLayoutsTest {

    @Test
    fun everyLayerResolvesToItsOwnLayout() {
        for (layer in LayerState.entries) {
            assertEquals(layer, KeyboardLayouts.of(layer).layer)
        }
    }

    @Test
    fun everyLayerIsTheSameHeightSoSwitchingNeverResizesTheKeyboard() {
        for (numberRow in listOf(false, true)) {
            val expected = if (numberRow) 5 else 4
            for (layer in LayerState.entries) {
                assertEquals(
                    "$layer numberRow=$numberRow",
                    expected,
                    KeyboardLayouts.of(layer, numberRowEnabled = numberRow).rowCount,
                )
            }
            // Including every language and every Uzbek-new arrangement.
            for (language in Languages.ALL) {
                assertEquals(
                    "${language.id} letters",
                    expected,
                    KeyboardLayouts.of(LayerState.LETTERS, language, numberRowEnabled = numberRow).rowCount,
                )
            }
            for (variant in LayoutVariant.entries) {
                assertEquals(
                    "${variant.id} letters",
                    expected,
                    KeyboardLayouts.of(
                        LayerState.LETTERS, Languages.UZ_NEW, variant, numberRow,
                    ).rowCount,
                )
            }
        }
    }

    @Test
    fun symbolPagesKeepEveryGlyphWhicheverRowCountTheyUse() {
        for (layer in listOf(LayerState.SYMBOLS1, LayerState.SYMBOLS2)) {
            // The permanent digit row is additive; every symbol itself must survive.
            val off = glyphsOf(KeyboardLayouts.of(layer, numberRowEnabled = false)) - DIGITS
            val on = glyphsOf(KeyboardLayouts.of(layer, numberRowEnabled = true)) - DIGITS
            assertEquals("$layer glyphs", off.toSet(), on.toSet())
            assertEquals("$layer duplicates", off.size, off.distinct().size)
            assertEquals("$layer duplicates on", on.size, on.distinct().size)
        }
    }

    private val DIGITS = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").toSet()

    private fun glyphsOf(layout: KeyboardLayout): List<String> =
        layout.rows.flatMap { it.keys }
            .filter { it.type == KeyType.LETTER }
            .map { it.label }

    @Test
    fun theLetterLayerFollowsTheChosenVariantWhileSymbolsDoNot() {
        for (variant in LayoutVariant.entries) {
            assertEquals(
                UzAlphabet.rowsOf(variant)[0].size,
                KeyboardLayouts.of(LayerState.LETTERS, Languages.UZ_NEW, variant).rows[0].keys.size,
            )
            // The same symbols everywhere; only the bottom row of a layout without a toolbar differs.
            assertEquals(
                SymbolLayers.page1().rows.dropLast(1),
                KeyboardLayouts.of(LayerState.SYMBOLS1, Languages.UZ_NEW, variant).rows.dropLast(1),
            )
        }
    }

    @Test
    fun symbolPagesLinkToEachOtherAndBackToLetters() {
        for (numberRow in listOf(false, true)) {
            val page1 = KeyboardLayouts.of(LayerState.SYMBOLS1, numberRowEnabled = numberRow)
            val page2 = KeyboardLayouts.of(LayerState.SYMBOLS2, numberRowEnabled = numberRow)
            val framing = page1.rowCount - 2
            assertEquals(LayerState.SYMBOLS2.id, page1.rows[framing].keys.first().output)
            assertEquals(LayerState.SYMBOLS1.id, page2.rows[framing].keys.first().output)
            assertEquals(LayerState.LETTERS.id, page1.rows.last().keys.first().output)
            assertEquals(LayerState.LETTERS.id, page2.rows.last().keys.first().output)
        }
    }

    @Test
    fun symbolLayersStartWithDigits() {
        val digits = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
        // Digits lead the page, whether as its own row or as the permanent row above it.
        assertEquals(digits, KeyboardLayouts.of(LayerState.SYMBOLS1).rows[0].keys.map { it.label })
        assertEquals(
            digits,
            KeyboardLayouts.of(LayerState.SYMBOLS1, numberRowEnabled = true).rows[0].keys.map { it.label },
        )
    }

    @Test
    fun symbolLayersContainNoLetters() {
        for (layer in listOf(LayerState.SYMBOLS1, LayerState.SYMBOLS2)) {
            val labels = KeyboardLayouts.of(layer).rows
                .flatMap { it.keys }
                .filter { it.type == KeyType.LETTER }
                .map { it.label }
            assertTrue(labels.none { it in UzAlphabet.LETTERS })
        }
    }

    @Test
    fun shiftStateDrivesCasingOfLettersOnly() {
        val letter = Key(label = "ö")
        assertEquals("ö", letter.displayLabel(ShiftState.OFF))
        assertEquals("Ö", letter.displayLabel(ShiftState.SHIFTED))
        assertEquals("Ö", letter.resolvedOutput(ShiftState.CAPS_LOCKED))
        assertEquals("?123", CommonKeys.symbolsEntryKey().displayLabel(ShiftState.CAPS_LOCKED))
    }

    @Test
    fun theSpaceBarCarriesTheActiveLanguageCode() {
        for (language in Languages.ALL) {
            val space = KeyboardLayouts.of(LayerState.LETTERS, language).rows.last().keys
                .first { it.type == KeyType.SPACE }
            assertEquals(language.spaceLabel, space.label)
            // The symbol pages must carry the same code.
            val symbolSpace = KeyboardLayouts.of(LayerState.SYMBOLS1, language).rows.last().keys
                .first { it.type == KeyType.SPACE }
            assertEquals(language.spaceLabel, symbolSpace.label)
        }
    }
}
