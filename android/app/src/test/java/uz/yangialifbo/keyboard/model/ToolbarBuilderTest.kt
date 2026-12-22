package uz.yangialifbo.keyboard.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.suggest.Suggestion
import uz.yangialifbo.keyboard.suggest.SuggestionBar

/** The toolbar: same strip on every layer and language, letters only where asked. */
class ToolbarBuilderTest {

    private fun toolbar(
        layer: LayerState = LayerState.LETTERS,
        language: KeyboardLanguage = Languages.UZ_NEW,
        variant: LayoutVariant = LayoutVariant.QWERTY_UZ,
        numberRow: Boolean = false,
    ): KeyRow = requireNotNull(KeyboardLayouts.of(layer, language, variant, numberRow).toolbar)

    private fun KeyRow.realKeys(): List<Key> = keys.filter { it.type != KeyType.SPACER }

    @Test
    fun everyLayerAndLanguageCarriesAToolbarThatIsLowerThanAKeyRow() {
        for (language in Languages.ALL) {
            for (layer in LayerState.entries) {
                val row = toolbar(layer, language)
                assertEquals(ToolbarBuilder.HEIGHT_FACTOR, row.heightFactor, 0f)
                assertTrue(row.heightFactor < 1f)
            }
        }
    }

    @Test
    fun theToolbarStartsWithEmojiAndEndsWithClipboard() {
        val keys = toolbar().realKeys()
        assertEquals(KeyType.EMOJI_PICKER, keys.first().type)
        assertEquals(KeyType.CLIPBOARD, keys.last().type)
        assertTrue(keys.first().flat && keys.last().flat)
        assertTrue(keys.first().longPress.isEmpty())
    }

    @Test
    fun onlyQwertyUzPutsOAndGInTheMiddle() {
        for (variant in listOf(LayoutVariant.QWERTY_UZ, LayoutVariant.QWERTY_EN)) {
            val letters = toolbar(variant = variant).realKeys().filter { it.type == KeyType.LETTER }
            if (variant == LayoutVariant.QWERTY_UZ) {
                assertEquals(listOf("ö", "ğ", UzAlphabet.TUTUQ), letters.map { it.label })
                assertEquals(listOf("o", "ō", "ô"), letters[0].longPress)
                assertEquals(listOf("g", "ģ"), letters[1].longPress)
                assertEquals(CommonKeys.TUTUQ_QUOTE_FAMILY, letters[2].longPress)
            } else {
                assertTrue("$variant", letters.isEmpty())
            }
        }
        for (language in Languages.ALL.filter { it != Languages.UZ_NEW && it.id != "uz_cyrl" }) {
            val letters = toolbar(language = language).realKeys().filter { it.type == KeyType.LETTER }
            assertTrue(language.id, letters.isEmpty())
        }
    }

    @Test
    fun theToolbarIsTheSameOnLettersAndSymbols() {
        val letters = toolbar(LayerState.LETTERS)
        assertEquals(letters, toolbar(LayerState.SYMBOLS1))
        assertEquals(letters, toolbar(LayerState.SYMBOLS2))
        assertEquals(letters, toolbar(numberRow = true))
    }

    @Test
    fun theMiddleGroupSitsOnTheCenterOfTheRow() {
        val row = toolbar()
        var left = 0f
        var middleStart = -1f
        var middleEnd = -1f
        for (key in row.keys) {
            if (key.type == KeyType.LETTER) {
                if (middleStart < 0f) middleStart = left
                middleEnd = left + key.weight
            }
            left += key.weight
        }
        assertEquals(row.totalWeight / 2f, (middleStart + middleEnd) / 2f, 0.001f)
        assertEquals(10f, row.totalWeight, 0.001f)
    }

    @Test
    fun anEmptyMiddleIsOneSpacerSoTheEdgeKeysStayAtTheEdges() {
        val row = toolbar(language = Languages.ALL.first { it.id == "ru" })
        assertEquals(
            listOf(KeyType.EMOJI_PICKER, KeyType.SPACER, KeyType.CLIPBOARD),
            row.keys.map { it.type },
        )
        assertEquals(10f, row.totalWeight, 0.001f)
    }

    @Test
    fun theSuggestionStripIsThreeSlotsAcrossTheWholeWidth() {
        val bar = SuggestionBar(
            left = Suggestion("yaxshi", Suggestion.Kind.TYPED),
            middle = Suggestion("yaxşi", Suggestion.Kind.CORRECTION),
            emphasised = true,
        )
        val row = ToolbarBuilder.suggestionStrip(bar)
        assertEquals(10f, row.totalWeight, 0.001f)
        assertEquals(SuggestionBar.SLOTS, row.keys.size)
        assertTrue(row.keys.all { it.weight == row.keys.first().weight })
        val slots = row.realKeys()
        // The typed spelling is quoted; the empty third slot is blank, not a key.
        assertEquals(listOf("«yaxshi»", "yaxşi"), slots.map { it.label })
        assertEquals(listOf("0", "1"), slots.map { it.output })
        assertEquals(listOf(false, true), slots.map { it.emphasis })
    }

    @Test
    fun withSuggestionsOnTheStripSitsAboveTheUnchangedToolbar() {
        val bar = SuggestionBar(middle = Suggestion("yaxşi", Suggestion.Kind.CORRECTION))
        // `qwerty_en` puts them into its toolbar instead (QwertyEnLayoutTest).
        for (variant in listOf(LayoutVariant.QWERTY_UZ)) {
            fun layout(suggestions: SuggestionBar) = KeyboardLayouts.of(
                LayerState.LETTERS, variant = variant, suggestions = suggestions, suggestionsEnabled = true,
            )
            val idle = layout(SuggestionBar.EMPTY)
            val typing = layout(bar)
            assertEquals(toolbar(variant = variant), idle.toolbar)
            assertEquals(toolbar(variant = variant), typing.toolbar)
            assertTrue(requireNotNull(idle.upperToolbar).realKeys().isEmpty())
            assertEquals(listOf(KeyType.SUGGESTION), requireNotNull(typing.upperToolbar).realKeys().map { it.type })
            assertEquals(idle.heightUnits, typing.heightUnits, 0f)
            // A number pad is exactly as tall as the letters it replaces.
            val pad = KeyboardLayouts.of(
                LayerState.LETTERS, variant = variant, fieldKind = FieldKind.NUMBER, suggestionsEnabled = true,
            )
            assertEquals(idle.heightUnits, pad.heightUnits, 0.001f)
        }
    }

    @Test
    fun withSuggestionsOffThereIsNoStrip() {
        assertNull(KeyboardLayouts.of(LayerState.LETTERS).upperToolbar)
    }

    @Test
    fun theToolbarDoesNotCountAsAKeyRow() {
        val layout = KeyboardLayouts.of(LayerState.LETTERS, numberRowEnabled = false)
        assertNotNull(layout.toolbar)
        assertEquals(4, layout.rowCount)
        assertEquals(4f + ToolbarBuilder.HEIGHT_FACTOR, layout.heightUnits, 0.001f)
        assertEquals(5, layout.visualRows.size)
        assertNull(layout.copy(toolbar = null).toolbar)
        assertEquals(4f, layout.copy(toolbar = null).heightUnits, 0.001f)
    }

    private val plain = LayoutVariant.entries - setOf(LayoutVariant.QWERTY_UZ, LayoutVariant.QWERTY_EN)

    @Test
    fun threeRowLayoutsHaveNoToolbarAndNoClipboardAndEmojiLeftOfTheSpaceBar() {
        for (variant in plain) {
            for (layer in LayerState.entries) {
                for (numberRow in listOf(false, true)) {
                    val layout = KeyboardLayouts.of(layer, variant = variant, numberRowEnabled = numberRow)
                    assertNull(layout.toolbar)
                    assertTrue(layout.rows.flatMap { it.keys }.none { it.type == KeyType.CLIPBOARD })
                    val bottom = layout.rows.last()
                    assertEquals(
                        listOf(
                            KeyType.SYMBOLS, KeyType.COMMA, KeyType.GLOBE, KeyType.EMOJI_PICKER,
                            KeyType.SPACE, KeyType.PUNCTUATION, KeyType.ENTER,
                        ),
                        bottom.keys.map { it.type },
                    )
                    assertEquals(listOf(1.25f, 1f, 1f, 1f, 3.5f, 1f, 1.25f), bottom.keys.map { it.weight })
                }
            }
        }
    }

    @Test
    fun withoutAToolbarTheStripStaysAndTheNumberPadIsAsTallAsTheLetters() {
        for (variant in plain) {
            for (suggestionsOn in listOf(false, true)) {
                val letters = KeyboardLayouts.of(LayerState.LETTERS, variant = variant, suggestionsEnabled = suggestionsOn)
                assertEquals(suggestionsOn, letters.upperToolbar != null)
                val pad = KeyboardLayouts.of(
                    LayerState.LETTERS, variant = variant, fieldKind = FieldKind.NUMBER, suggestionsEnabled = suggestionsOn,
                )
                assertNull(pad.toolbar)
                assertEquals(letters.heightUnits, pad.heightUnits, 0.001f)
            }
        }
    }

    @Test
    fun cyrillicKeepsItsToolbarWhateverTheVariant() {
        val cyrillic = Languages.ALL.first { it.id == "uz_cyrl" }
        assertNotNull(KeyboardLayouts.of(LayerState.LETTERS, cyrillic, LayoutVariant.CLASSIC_UZ).toolbar)
    }

    private val shortcut = SuggestionBar(
        left = Suggestion("salam", Suggestion.Kind.TYPED),
        middle = Suggestion("Assalomu alaykum", Suggestion.Kind.ABBREVIATION),
        emphasised = true,
    )

    private fun toolbarWith(bar: SuggestionBar, language: KeyboardLanguage, enabled: Boolean, variant: LayoutVariant = LayoutVariant.QWERTY_UZ) =
        requireNotNull(KeyboardLayouts.of(LayerState.LETTERS, language, variant, suggestions = bar, suggestionsEnabled = enabled).toolbar)

    @Test
    fun aResultTakesTheLettersPlaceWhenThereIsNoBar() {
        for (language in listOf(Languages.UZ_NEW, Languages.byId("uz_cyrl"))) {
            val row = toolbarWith(shortcut, language, enabled = false)
            val keys = row.realKeys()
            assertEquals(KeyType.EMOJI_PICKER, keys.first().type)
            assertEquals(KeyType.CLIPBOARD, keys.last().type)
            assertEquals(listOf("«salam»", "Assalomu alaykum"), keys.filter { it.type == KeyType.SUGGESTION }.map { it.label })
            assertEquals(ToolbarBuilder.HEIGHT_FACTOR, row.heightFactor, 0f)
            assertEquals(toolbar(language = language).keys.sumOf { it.weight.toDouble() }, row.keys.sumOf { it.weight.toDouble() }, 1e-3)
        }
    }

    @Test
    fun theLettersStayWhileTheBarIsOn() {
        val row = toolbarWith(shortcut, Languages.UZ_NEW, enabled = true)
        assertTrue(row.keys.none { it.type == KeyType.SUGGESTION })
        assertEquals(toolbar().realKeys().map { it.label }, row.realKeys().map { it.label })
    }

    @Test
    fun aWordSuggestionNeverReplacesTheLetters() {
        val words = SuggestionBar(middle = Suggestion("salom", Suggestion.Kind.WORD))
        val row = toolbarWith(words, Languages.byId("uz_cyrl"), enabled = false)
        assertEquals(toolbar(language = Languages.byId("uz_cyrl")).realKeys().map { it.label }, row.realKeys().map { it.label })
        assertNull(ToolbarBuilder.results(words))
    }

    @Test
    fun withNoToolbarThereIsNoPlaceForAResult() {
        val plain = KeyboardLayouts.of(LayerState.LETTERS, Languages.UZ_NEW, LayoutVariant.ABC_UZ, suggestions = shortcut)
        assertNull(plain.toolbar)
    }

    // ---- the microphone key (voice typing on) ----

    private fun micToolbar(language: KeyboardLanguage = Languages.UZ_NEW, variant: LayoutVariant = LayoutVariant.QWERTY_UZ) =
        requireNotNull(KeyboardLayouts.of(LayerState.LETTERS, language, variant, micKey = true).toolbar)

    @Test
    fun withTheMicrophoneIdleKeepsEmojiAndClipboardOnTheLeftAndTheMicrophoneOnTheRight() {
        val row = micToolbar()
        val keys = row.realKeys()
        assertEquals(KeyType.EMOJI_PICKER, keys.first().type)
        assertEquals(KeyType.CLIPBOARD, keys[1].type)
        assertEquals(KeyType.VARIANT, keys.last().type)
        assertEquals(1, keys.count { it.type == KeyType.VARIANT })
        assertEquals(10f, row.totalWeight, 0.001f)
    }

    @Test
    fun theLettersInTheMiddleStayWhereTheyWereWithTheMicrophone() {
        for (language in Languages.ALL) {
            val without = toolbar(language = language)
            val with = micToolbar(language)
            fun List<Key>.centers(): List<Pair<String, Float>> {
                var x = 0f
                return mapNotNull { key -> (x + key.weight / 2f).also { x += key.weight }.takeIf { key.type == KeyType.LETTER }?.let { key.label to it } }
            }
            // Emoji + clipboard take 3 units on the left, so a middle group wider than 4 units (Cyrillic's five
            // letters) moves half a unit to the right; every other language keeps its letters exactly.
            val wide = without.keys.filter { it.type == KeyType.LETTER }.sumOf { it.weight.toDouble() } > 4.0
            val before = without.keys.centers()
            val after = with.keys.centers()
            assertEquals(language.id, before.map { it.first }, after.map { it.first })
            for ((b, a) in before.zip(after)) assertEquals(language.id, b.second + if (wide) 0.5f else 0f, a.second, 0.001f)
        }
    }

    @Test
    fun withTheMicrophoneAResultKeepsItsSlotsWhereTheyWereAndTheMicrophoneTakesTheClipboardsPlace() {
        val bar = SuggestionBar(middle = Suggestion("20", Suggestion.Kind.CALCULATOR))
        val plain = ToolbarBuilder.resultRow(bar)
        val withMic = ToolbarBuilder.resultRow(bar, mic = true)
        assertEquals(plain.keys.dropLast(1), withMic.keys.dropLast(1))
        assertEquals(KeyType.CLIPBOARD, plain.keys.last().type)
        assertEquals(KeyType.VARIANT, withMic.keys.last().type)
        assertTrue(withMic.keys.none { it.type == KeyType.CLIPBOARD })
    }

    @Test
    fun theEnglishLayoutShowsEmojiSuggestionsMicrophoneWhileTheyAreThereAndTheClipboardOtherwise() {
        val bar = SuggestionBar(middle = Suggestion("yaxshi", Suggestion.Kind.CORRECTION))
        fun row(suggestions: SuggestionBar, mic: Boolean) = requireNotNull(
            KeyboardLayouts.of(
                LayerState.LETTERS, variant = LayoutVariant.QWERTY_EN, suggestions = suggestions,
                suggestionsEnabled = true, micKey = mic,
            ).toolbar,
        )
        val typing = row(bar, true)
        assertEquals(KeyType.EMOJI_PICKER, typing.keys.first().type)
        assertEquals(KeyType.VARIANT, typing.keys.last().type)
        assertTrue(typing.keys.none { it.type == KeyType.CLIPBOARD })
        // The slots are as wide as they are without the microphone.
        assertEquals(row(bar, false).keys.map { it.weight }, typing.keys.map { it.weight })
        val idle = row(SuggestionBar.EMPTY, true)
        assertEquals(listOf(KeyType.EMOJI_PICKER, KeyType.CLIPBOARD), idle.realKeys().take(2).map { it.type })
        assertEquals(KeyType.VARIANT, idle.keys.last().type)
    }

    @Test
    fun withoutTheMicrophoneNothingChanges() {
        val off = KeyboardLayouts.of(LayerState.LETTERS, Languages.UZ_NEW, LayoutVariant.QWERTY_UZ, micKey = false)
        assertEquals(toolbar(), off.toolbar)
        assertTrue(off.toolbar!!.keys.none { it.type == KeyType.VARIANT })
    }

    @Test
    fun aLayoutWithoutAToolbarDictatesOnAHoldOfTheComma() {
        val layout = KeyboardLayouts.of(LayerState.LETTERS, Languages.UZ_NEW, LayoutVariant.CLASSIC_UZ, micKey = true)
        assertNull(layout.toolbar)
        val comma = layout.rows.last().keys.single { it.type == KeyType.COMMA }
        assertTrue(comma.voiceHold)
        assertTrue(comma.longPress.isEmpty())
        assertTrue(comma.hintIconRes != 0)
        // The period key keeps the marks' palette, and the globe is untouched.
        assertTrue(layout.rows.last().keys.single { it.type == KeyType.PUNCTUATION }.longPress.isNotEmpty())
        val off = KeyboardLayouts.of(LayerState.LETTERS, Languages.UZ_NEW, LayoutVariant.CLASSIC_UZ)
        assertTrue(off.rows.last().keys.single { it.type == KeyType.COMMA }.longPress.isNotEmpty())
    }

    @Test
    fun aTabletDictatesOnAHoldOfTheCommaToo() {
        for (screen in listOf(ScreenClass.MEDIUM, ScreenClass.LARGE)) {
            // The symbol pages of a tablet have no comma key of their own, only the letters page does.
            for (layer in listOf(LayerState.LETTERS)) {
                val on = KeyboardLayouts.of(layer, Languages.UZ_NEW, LayoutVariant.QWERTY_UZ, screen = screen, micKey = true)
                val commas = on.rows.flatMap { it.keys }.filter { it.type == KeyType.COMMA }
                assertTrue("$screen $layer", commas.isNotEmpty() && commas.all { it.voiceHold && it.longPress.isEmpty() })
                val off = KeyboardLayouts.of(layer, Languages.UZ_NEW, LayoutVariant.QWERTY_UZ, screen = screen)
                assertTrue(off.rows.flatMap { it.keys }.filter { it.type == KeyType.COMMA }.none { it.voiceHold })
            }
        }
    }
}
