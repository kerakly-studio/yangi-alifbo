package uz.yangialifbo.keyboard.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.suggest.Suggestion
import uz.yangialifbo.keyboard.suggest.SuggestionBar

/** The tablet letter pages (IPAD_PLAN.md, sections 4 and 5), with the default Uzbek layout unless stated. */
class LargeLayoutsTest {

    private fun large(layer: LayerState = LayerState.LETTERS, multi: Boolean = true, language: KeyboardLanguage = Languages.DEFAULT) =
        KeyboardLayouts.of(layer, language, screen = ScreenClass.LARGE, multiLanguage = multi)

    private fun medium(layer: LayerState = LayerState.LETTERS, multi: Boolean = true, language: KeyboardLanguage = Languages.DEFAULT) =
        KeyboardLayouts.of(layer, language, screen = ScreenClass.MEDIUM, multiLanguage = multi)

    private fun KeyRow.labels() = keys.map { it.label }
    private fun KeyRow.tops() = keys.map { it.top }

    // region LARGE

    @Test
    fun largeHasFiveRowsAndNoToolbar() {
        val layout = large()
        assertEquals(5, layout.rowCount)
        assertNull(layout.toolbar)
    }

    @Test
    fun largeNumberRowHasTwoSymbolKeysAndABackspace() {
        val row = large().rows[0]
        assertEquals(listOf("`", "1", "2", "3", "4", "5", "6", "7", "8", "9", "0", "-", "=", ""), row.labels())
        assertEquals(listOf("~", "!", "@", "#", "$", "%", "^", "&", "*", "(", ")", "_", "+", null), row.tops())
        assertEquals(KeyType.BACKSPACE, row.keys.last().type)
    }

    @Test
    fun largeFirstRowHasTabTheLettersAndTheExtraLettersWhereTheBracketsAre() {
        val row = large().rows[1]
        assertEquals(KeyType.TAB, row.keys.first().type)
        assertEquals(listOf("q", "ş", "e", "r", "t", "y", "u", "i", "o", "p", "ö", "ğ", "\\"), row.labels().drop(1))
        assertEquals("|", row.keys.last().top)
    }

    @Test
    fun largeSecondRowHasTheLanguageKeyThenLettersThenSemicolonTutuqAndEnter() {
        val row = large().rows[2]
        assertEquals(KeyType.LANGUAGE, row.keys.first().type)
        assertEquals("UZ", row.keys.first().label)
        assertEquals(listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", ";", UzAlphabet.TUTUQ), row.labels().drop(1).dropLast(1))
        val semicolon = row.keys[10]
        assertEquals(":", semicolon.top)
        val tutuq = row.keys[11]
        assertEquals("\"", tutuq.top) // the tutuq key keeps the double quote on top
        assertEquals(CommonKeys.TUTUQ_QUOTE_FAMILY, tutuq.longPress)
        assertEquals(KeyType.ENTER, row.keys.last().type)
    }

    @Test
    fun aSingleLanguageGetsCapsLockInPlaceOfTheLanguageKey() {
        assertEquals(KeyType.CAPS_LOCK, large(multi = false).rows[2].keys.first().type)
        assertEquals(KeyType.CAPS_LOCK, medium(multi = false).rows[1].keys.first().type)
        assertEquals(KeyType.LANGUAGE, medium(multi = true).rows[1].keys.first().type)
    }

    @Test
    fun theSymbolsTheExtraLettersPushOutGoToThePalettOfTheBackslashKey() {
        val backslash = large().rows[1].keys.last()
        assertEquals(listOf("\\", "|", "[", "]", "{", "}"), backslash.longPress)
    }

    @Test
    fun theSpaceKeyCarriesTheLanguageCodeAsACornerHintOnEveryTabletPage() {
        for (multi in listOf(true, false)) {
            for (layer in LayerState.values()) {
                for (layout in listOf(large(layer, multi), medium(layer, multi))) {
                    val space = layout.rows.last().keys.single { it.type == KeyType.SPACE }
                    assertEquals("", space.label)
                    assertEquals(Languages.DEFAULT.spaceLabel, space.hint)
                }
            }
        }
    }

    @Test
    fun largeThirdRowHasTheCommaPeriodAndSlashOnTwoSymbolKeys() {
        val row = large().rows[3]
        assertEquals(KeyType.SHIFT, row.keys.first().type)
        assertEquals(KeyType.SHIFT, row.keys.last().type)
        val punctuation = row.keys.takeLast(4).dropLast(1)
        assertEquals(listOf(KeyType.COMMA, KeyType.PUNCTUATION, KeyType.LETTER), punctuation.map { it.type })
        assertEquals(listOf(",", ".", "/"), punctuation.map { it.label })
        assertEquals(listOf("<", ">", "?"), punctuation.map { it.top })
    }

    @Test
    fun theBottomRowHasTheGlobeEmojiClipboardAndHideKeyAndNoEnter() {
        val start = listOf(KeyType.GLOBE, KeyType.SYMBOLS, KeyType.EMOJI_PICKER, KeyType.CLIPBOARD, KeyType.SPACE)
        assertEquals(start + listOf(KeyType.SYMBOLS, KeyType.HIDE_KEYBOARD), large().rows.last().keys.map { it.type })
        assertEquals(
            start + listOf(KeyType.COMMA, KeyType.PUNCTUATION, KeyType.HIDE_KEYBOARD),
            medium().rows.last().keys.map { it.type },
        )
    }

    @Test
    fun everyRowOfAPageEndsAtTheSameEdge() {
        for (layer in LayerState.entries) {
            val large = large(layer).rows.map { it.totalWeight }
            val medium = medium(layer).rows.map { it.totalWeight }
            // The letters line up exactly; the symbol pages keep their own ten-unit rows except the bottom one.
            if (layer == LayerState.LETTERS) {
                // Every row is stretched to the full width; the totals differ a little because the system keyboard's
                // wide keys do (caps row 14.7, shift row 14.8, bottom row 15.4).
                assertEquals("large $large", listOf(14.6f, 14.6f, 14.7f, 14.8f, 15.4f), large.map { Math.round(it * 100f) / 100f })
                // The default layout's home row holds twelve letters, so it is the one wider row.
                assertEquals("medium $medium", listOf(13.6f, 14.9f, 13.6f, 13.6f), medium.map { Math.round(it * 100f) / 100f })
            }
            assertEquals(15.4f, large.last(), 0.01f)
            assertEquals(13.6f, medium.last(), 0.01f)
        }
    }

    @Test
    fun aLanguageWithoutExtraLettersKeepsTheSystemKeyboardsBracketKeys() {
        val russian = large(language = Languages.byId("ru"))
        val first = russian.rows[1]
        assertEquals(listOf("[", "]", "\\"), first.labels().takeLast(3))
        assertEquals(listOf("{", "}", "|"), first.tops().takeLast(3))
        val second = russian.rows[2]
        assertEquals(listOf(";", "'"), second.labels().takeLast(3).dropLast(1))
    }

    // endregion

    // region MEDIUM

    @Test
    fun mediumHasFourRowsAndNoToolbarAndNoNumberRow() {
        val layout = medium()
        assertEquals(4, layout.rowCount)
        assertNull(layout.toolbar)
        assertEquals("q", layout.rows[0].keys[1].label) // after Tab
    }

    @Test
    fun mediumFollowsTheElevenInchSystemRows() {
        val layout = medium()
        val first = layout.rows[0]
        assertEquals(KeyType.TAB, first.keys.first().type)
        assertEquals(1.295f, first.keys.first().weight, 0.001f)
        assertEquals(listOf("q", "ş", "e", "r", "t", "y", "u", "i", "o", "p"), first.labels().drop(1).dropLast(1))
        assertEquals(KeyType.BACKSPACE, first.keys.last().type)

        // A narrow language key, the home letters with Ğ Ö ʼ, then Enter.
        val second = layout.rows[1]
        assertEquals(KeyType.LANGUAGE, second.keys.first().type)
        assertEquals(1.2f, second.keys.first().weight, 0.001f)
        assertEquals(
            listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ğ", "ö", UzAlphabet.TUTUQ),
            second.labels().drop(1).dropLast(1),
        )
        assertEquals(KeyType.ENTER, second.keys.last().type)
        assertEquals(1.7f, second.keys.last().weight, 0.001f)

        // Two equal Shifts around the letters, nothing else.
        val third = layout.rows[2]
        assertEquals(listOf("z", "x", "ç", "v", "b", "n", "m"), third.labels().drop(1).dropLast(1))
        assertEquals(KeyType.SHIFT, third.keys.first().type)
        assertEquals(third.keys.first(), third.keys.last())
    }

    @Test
    fun mediumUzbekLayoutsShareTheRowsAroundTheirOwnLetters() {
        for (variant in listOf(LayoutVariant.QWERTY_WC, LayoutVariant.QWERTY_EN)) {
            val rows = KeyboardLayouts.of(
                LayerState.LETTERS, variant = variant, screen = ScreenClass.MEDIUM, multiLanguage = true,
            ).rows
            val home = UzAlphabet.rowsOf(variant)[1]
            assertEquals(home, rows[1].labels().drop(1).dropLast(1))
            assertEquals(KeyType.ENTER, rows[1].keys.last().type)
            assertTrue("$variant", rows[1].keys.last().weight >= 1.7f - 0.001f)
            assertEquals(UzAlphabet.rowsOf(variant)[2], rows[2].labels().drop(1).dropLast(1))
            assertEquals(2, rows[2].keys.count { it.type == KeyType.SHIFT })
            assertEquals(13.6f, rows[2].totalWeight, 0.01f)
            for ((old, new) in listOf("s" to "ş", "c" to "ç")) {
                val key = rows.flatMap { it.keys }.first { it.label == old }
                assertEquals("$variant $old", new, key.longPress[key.longPressAnchor])
            }
        }
    }

    @Test
    fun mediumCommaAndPeriodTypeTheirTopSymbolOnFlickAndLongPress() {
        val keys = medium().rows.last().keys
        for ((label, top) in listOf("," to "!", "." to "?")) {
            val key = keys.first { it.label == label }
            assertEquals(top, key.flickSymbol(tablet = true, upperSymbols = false))
            assertEquals(top, key.longPress[key.longPressAnchor])
        }
    }

    @Test
    fun mediumOtherLanguagesKeepTheSystemKeyboardsRows() {
        val rows = medium(language = Languages.byId("ru")).rows
        assertTrue(rows[1].keys.none { it.type == KeyType.ENTER })
        assertEquals(KeyType.ENTER, rows[2].keys.last().type)
        assertEquals(2, rows.last().keys.count { it.type == KeyType.SYMBOLS })
    }

    @Test
    fun cyrillicTabletHasFiveRowsOnBothScreenClasses() {
        assertEquals(5, medium(language = Languages.byId("uz_cyrl")).rowCount)
        assertEquals(5, large(language = Languages.byId("uz_cyrl")).rowCount)
    }

    @Test
    fun cyrillicTabletNumberRowHasDigitsPrimaryAndSymbolsAsHints() {
        for (screen in listOf(ScreenClass.MEDIUM, ScreenClass.LARGE)) {
            val row0 = KeyboardLayouts.of(LayerState.LETTERS, Languages.byId("uz_cyrl"), screen = screen).rows[0]
            assertEquals(14, row0.keys.size)  // 13 digit/letter keys + backspace
            assertEquals(KeyType.BACKSPACE, row0.keys.last().type)
            assertEquals(1.5f, row0.keys.last().weight, 0.001f)
            // Digits are primary labels; symbols are hints and longPress
            val one = row0.keys.first { it.label == "1" }
            assertEquals("!", one.hint)
            assertTrue("! in longPress of 1", "!" in one.longPress)
            assertNull("no top on digit key", one.top)
            val two = row0.keys.first { it.label == "2" }
            assertEquals("\"", two.hint)
            // Uzbek letters are plain letter keys with digit/symbol hints
            val uwKey = row0.keys.first { it.label == "ў" }
            assertEquals(KeyType.LETTER, uwKey.type)
            assertEquals("3", uwKey.hint)
            // All 13 non-backspace keys total 13u
            val letterSum = row0.keys.dropLast(1).sumOf { it.weight.toDouble() }
            assertEquals(13.0, letterSum, 0.01)
            // Row 0 uses no NUMBER_ROW_FACTOR: heightFactor == 1.0
            val layout = KeyboardLayouts.of(LayerState.LETTERS, Languages.byId("uz_cyrl"), screen = screen)
            assertEquals(1.0f, layout.rows[0].heightFactor, 0.001f)
        }
    }

    @Test
    fun cyrillicTabletRow1HasThirteenLettersNoTabAndMergeWithBelowEnter() {
        val layout = medium(language = Languages.byId("uz_cyrl"))
        val row1 = layout.rows[1]
        // No Tab key in row 1
        assertTrue("no Tab in row 1", row1.keys.none { it.type == KeyType.TAB })
        val letters = row1.keys.filter { it.type == KeyType.LETTER }
        assertEquals(13, letters.size)
        assertEquals(listOf("ё","й","ц","у","к","е","н","г","ш","щ","з","х","ъ"), letters.map { it.label })
        // No corner hints on row 1 letters
        assertTrue("no hints on row 1 letters", letters.all { it.hint == null })
        val enter = row1.keys.last()
        assertEquals(KeyType.ENTER, enter.type)
        assertTrue("mergeWithBelow on row 1 Enter", enter.mergeWithBelow)
        assertEquals(1.5f, enter.weight, 0.001f)
    }

    @Test
    fun cyrillicTabletRow2HasElevenLettersNoYoAndWiderEnter() {
        val layout = medium(language = Languages.byId("uz_cyrl"))
        val row2 = layout.rows[2]
        val firstType = row2.keys.first().type
        assertTrue("row 2 starts with language or caps", firstType == KeyType.LANGUAGE || firstType == KeyType.CAPS_LOCK)
        assertEquals(1.5f, row2.keys.first().weight, 0.001f)
        val letters = row2.keys.filter { it.type == KeyType.LETTER }
        assertEquals(11, letters.size)
        assertEquals(listOf("ф","ы","в","а","п","р","о","л","д","ж","э"), letters.map { it.label })
        assertTrue("ё not in row 2", letters.none { it.label == "ё" })
        val enter = row2.keys.last()
        assertEquals(KeyType.ENTER, enter.type)
        assertTrue("row 2 Enter is NOT mergeWithBelow", !enter.mergeWithBelow)
        assertEquals(2.0f, enter.weight, 0.001f)
    }

    @Test
    fun cyrillicTabletRow3HasNoBracketsNineLettersAndSlashQ() {
        val layout = medium(language = Languages.byId("uz_cyrl"))
        val row3 = layout.rows[3]
        assertEquals(KeyType.SHIFT, row3.keys.first().type)
        assertEquals(2.0f, row3.keys.first().weight, 0.001f)
        assertEquals(KeyType.SHIFT, row3.keys.last().type)
        assertEquals(2.5f, row3.keys.last().weight, 0.001f)
        val labels = row3.keys.map { it.label }
        assertTrue("[ not in row 3", "[" !in labels)
        assertTrue("] not in row 3", "]" !in labels)
        assertTrue("no comma on Cyrillic row 3", row3.keys.none { it.type == KeyType.COMMA })
        assertTrue("я in row 3", "я" in labels)
        assertTrue("ю in row 3", "ю" in labels)
        // [?/] key: primary ?, secondary /
        val questionKey = row3.keys.first { it.label == "?" }
        assertEquals("?", questionKey.output)
        assertEquals("/", questionKey.hint)
    }

    @Test
    fun mediumSymbolPagesAreUnchanged() {
        for (layer in listOf(LayerState.SYMBOLS1, LayerState.SYMBOLS2)) {
            val rows = medium(layer).rows
            assertEquals(KeyType.BACKSPACE, rows[0].keys.last().type)
            assertEquals(KeyType.ENTER, rows[1].keys.last().type)
        }
    }

    @Test
    fun mediumLettersShowTheCornerSymbolsOfTheElevenInchSystemKeyboard() {
        val rows = medium().rows
        assertEquals(listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"), rows[0].keys.drop(1).take(10).map { it.hint })
        val second = rows[1].keys.drop(1).take(9)
        assertEquals(listOf("@", "#", "$", "&", "*", "(", ")", "'", "\""), second.map { it.hint })
        val third = rows[2].keys.drop(1).take(7)
        assertEquals(listOf("%", "-", "+", "=", "/", ";", ":"), third.map { it.hint })
    }

    @Test
    fun theCornerSymbolIsReachableByLongPressUntilFlickExists() {
        val rows = medium().rows
        val g = rows[1].keys.first { it.label == "g" }
        assertEquals("*", g.hint)
        assertTrue("*" in g.longPress)
        assertTrue("ğ" in g.longPress) // the pinned palette keeps what it had
        val o = rows[0].keys.first { it.label == "o" }
        assertEquals("9", o.hint)
        assertTrue("ö" in o.longPress)
        val a = rows[1].keys.first { it.label == "a" }
        assertEquals("@", a.longPress.first())
    }

    @Test
    fun onlyTheCommaAndPeriodAreTwoSymbolKeysInMedium() {
        val withTop = medium().rows.flatMap { it.keys }.filter { it.top != null }
        assertEquals(listOf(",", "."), withTop.map { it.label })
        assertEquals(listOf("!", "?"), withTop.map { it.top })
    }

    // endregion

    @Test
    fun withSuggestionsOnEveryTabletPageHasTheStripAndNoToolbar() {
        val bar = SuggestionBar(middle = Suggestion("yaxşi", Suggestion.Kind.WORD))
        for (screen in listOf(ScreenClass.MEDIUM, ScreenClass.LARGE)) {
            for (language in listOf(Languages.DEFAULT, Languages.byId("uz_cyrl"))) {
                for (layer in LayerState.entries) {
                    fun page(suggestions: SuggestionBar, enabled: Boolean) = KeyboardLayouts.of(
                        layer, language, screen = screen, suggestions = suggestions, suggestionsEnabled = enabled,
                    )
                    val idle = page(SuggestionBar.EMPTY, true)
                    val typing = page(bar, true)
                    val off = page(bar, false)
                    assertNull(typing.toolbar)
                    assertNull(off.upperToolbar)
                    assertEquals(idle.rows, typing.rows)
                    assertEquals(off.rows, typing.rows)
                    assertEquals(idle.heightUnits, typing.heightUnits, 0f)
                    // The strip holds the suggestions alone, in three equal slots.
                    val strip = requireNotNull(typing.upperToolbar)
                    assertEquals(listOf("yaxşi"), strip.keys.filter { it.type != KeyType.SPACER }.map { it.label })
                    assertEquals(3, strip.keys.size)
                }
            }
        }
    }

    // region the symbol pages and the fallbacks

    @Test
    fun theSymbolPagesKeepTheLetterPagesHeight() {
        for (layer in listOf(LayerState.SYMBOLS1, LayerState.SYMBOLS2)) {
            assertEquals(5, large(layer).rowCount)
            assertEquals(4, medium(layer).rowCount)
            assertNull(large(layer).toolbar)
            assertEquals("ABC", large(layer).rows.last().keys[1].label)
        }
    }

    @Test
    fun aRightToLeftLanguageKeepsThePhoneLayoutForNow() {
        val arabic = Languages.ALL.first { it.isRtl }
        assertNotNull(KeyboardLayouts.of(LayerState.LETTERS, arabic, screen = ScreenClass.LARGE).toolbar)
    }

    @Test
    fun aNumberFieldKeepsItsPadOnATablet() {
        assertEquals(
            KeyboardLayouts.of(LayerState.LETTERS, fieldKind = FieldKind.NUMBER).rows,
            KeyboardLayouts.of(LayerState.LETTERS, fieldKind = FieldKind.NUMBER, screen = ScreenClass.LARGE).rows,
        )
    }

    @Test
    fun thePhoneLayoutIsExactlyWhatItWasWithTheNewParametersLeftOut() {
        for (language in Languages.ALL) for (layer in LayerState.entries) {
            assertEquals(
                "${language.id} $layer",
                KeyboardLayouts.of(layer, language),
                KeyboardLayouts.of(layer, language, screen = ScreenClass.PHONE, multiLanguage = true),
            )
        }
    }

    @Test
    fun everyLanguageBuildsOnBothTabletClassesWithTheSameRowCount() {
        for (language in Languages.ALL) {
            if (language.isRtl) continue
            for (layer in LayerState.entries) {
                assertEquals("${language.id} $layer large", 5, large(layer, language = language).rowCount)
                // uz_cyrl uses cyrillicTablet() which has a number row, so 5 rows on medium too
                val expectedMedium = if (language.id == "uz_cyrl" && layer == LayerState.LETTERS) 5 else 4
                assertEquals("${language.id} $layer medium", expectedMedium, medium(layer, language = language).rowCount)
            }
        }
    }

    // endregion

    // region keys

    @Test
    fun aTwoSymbolKeyTypesItsUpperSymbolOnlyForAManualShift() {
        val one = Key(label = "1", top = "!")
        assertEquals("1", one.resolvedOutput(ShiftState.OFF))
        assertEquals("1", one.resolvedOutput(ShiftState.SHIFTED, upperSymbols = false)) // the automatic capital
        assertEquals("1", one.resolvedOutput(ShiftState.CAPS_LOCKED, upperSymbols = false))
        assertEquals("!", one.resolvedOutput(ShiftState.SHIFTED, upperSymbols = true))
    }

    @Test
    fun aLetterKeyStillGoesUpperCaseWithShift() {
        val letter = Key(label = "q")
        assertEquals("Q", letter.resolvedOutput(ShiftState.SHIFTED))
        assertEquals("Q", letter.resolvedOutput(ShiftState.CAPS_LOCKED))
        assertEquals("q", letter.resolvedOutput(ShiftState.OFF))
    }

    // endregion

    private fun units(row: KeyRow) = row.keys.sumOf { it.weight.toDouble() }.toFloat()

    @Test
    fun symbolPagesOnATabletHaveTheLetterPagesStructure() {
        for (screen in listOf(ScreenClass.MEDIUM, ScreenClass.LARGE)) {
            val letters = KeyboardLayouts.of(LayerState.LETTERS, Languages.DEFAULT, screen = screen)
            for (layer in listOf(LayerState.SYMBOLS1, LayerState.SYMBOLS2)) {
                val page = KeyboardLayouts.of(layer, Languages.DEFAULT, screen = screen)
                assertEquals("$screen $layer rows", letters.rows.size, page.rows.size)
                val allowed = listOf(LargeLayouts.unitsOf(screen), LargeLayouts.capsUnitsOf(screen), LargeLayouts.bottomUnitsOf(screen))
                for (row in page.rows) assertTrue("$screen $layer ${units(row)}", allowed.any { kotlin.math.abs(units(row) - it) < 0.05f })
                // One backspace on the page, never one in the bottom row as well.
                assertEquals(1, page.rows.sumOf { r -> r.keys.count { it.type == KeyType.BACKSPACE } })
                assertTrue(page.rows.last().keys.none { it.type == KeyType.BACKSPACE })
            }
        }
    }

    @Test
    fun symbolKeysAreAsWideAsLetterKeys() {
        for (screen in listOf(ScreenClass.MEDIUM, ScreenClass.LARGE)) {
            val page = KeyboardLayouts.of(LayerState.SYMBOLS1, Languages.DEFAULT, screen = screen)
            val symbols = page.rows.flatMap { it.keys }.filter { it.type == KeyType.LETTER && it.top == null }
            assertTrue(symbols.isNotEmpty())
            for (key in symbols) assertEquals(1f, key.weight, 0.001f)
        }
    }

    @Test
    fun theLargeSymbolPagesHoldThirteenAndElevenSymbols() {
        for (layer in listOf(LayerState.SYMBOLS1, LayerState.SYMBOLS2)) {
            val page = KeyboardLayouts.of(layer, Languages.DEFAULT, screen = ScreenClass.LARGE)
            assertEquals(13, page.rows[1].keys.count { it.type == KeyType.LETTER })
            assertEquals(11, page.rows[2].keys.count { it.type == KeyType.LETTER })
        }
    }

    @Test
    fun thePhoneTenSymbolRowIsOnPageOneOfTheLargeLayout() {
        val page = KeyboardLayouts.of(LayerState.SYMBOLS1, Languages.DEFAULT, screen = ScreenClass.LARGE)
        val labels = page.rows[1].keys.map { it.label }
        assertTrue(labels.containsAll(listOf("-", "/", ":", ";", "(", ")", "$", "&", "@", "\"")))
    }

    @Test
    fun theBacktickIsNotDrawnAsAMark() {
        assertTrue(uz.yangialifbo.keyboard.ime.GlyphKinds.MARKS.contains("\u02BC"))
        assertTrue(!uz.yangialifbo.keyboard.ime.GlyphKinds.MARKS.contains("`"))
        assertTrue(!uz.yangialifbo.keyboard.ime.GlyphKinds.MARKS.contains("~"))
    }

    @Test
    fun theLargeSymbolPageKeepsTheTwoSymbolNumberRow() {
        val page = KeyboardLayouts.of(LayerState.SYMBOLS1, Languages.DEFAULT, screen = ScreenClass.LARGE)
        assertEquals(5, page.rows.size)
        assertTrue(page.rows[0].keys.count { it.top != null } >= 12)
    }

    @Test
    fun aLargeSymbolPageRepeatsNoSymbolOfItsOwnRows() {
        for (layer in listOf(LayerState.SYMBOLS1, LayerState.SYMBOLS2)) {
            val page = KeyboardLayouts.of(layer, Languages.DEFAULT, screen = ScreenClass.LARGE)
            val own = page.rows.drop(1).dropLast(1).flatMap { r -> r.keys.filter { it.type == KeyType.LETTER } }.map { it.label }
            val repeated = own.groupingBy { it }.eachCount().filter { it.value > 1 }.keys
            assertTrue("repeated on $layer: $repeated", repeated.isEmpty())
            // The number row types `~` and `/`... (its own symbols stay there): the page must not offer them again.
            for (glyph in listOf("~", "/")) {
                val all = page.rows.dropLast(1).flatMap { r -> r.keys.flatMap { listOfNotNull(it.label, it.top) } }
                assertTrue("$glyph twice on $layer", all.count { it == glyph } <= 1)
            }
        }
    }

    @Test
    fun withoutAnotherKeyboardTheGlobeIsLeftOutAndTheSpaceKeyTakesItsWidth() {
        for (screen in listOf(ScreenClass.MEDIUM, ScreenClass.LARGE)) {
            for (layer in LayerState.values()) {
                val with = KeyboardLayouts.of(layer, Languages.DEFAULT, screen = screen, showGlobe = true).rows.last()
                val without = KeyboardLayouts.of(layer, Languages.DEFAULT, screen = screen, showGlobe = false).rows.last()
                assertEquals(1, with.keys.count { it.type == KeyType.GLOBE })
                assertEquals(0, without.keys.count { it.type == KeyType.GLOBE })
                assertEquals(0, without.keys.count { it.type == KeyType.SPACER })
                assertEquals(with.keys.size - 1, without.keys.size)
                assertEquals(with.keys.sumOf { it.weight.toDouble() }, without.keys.sumOf { it.weight.toDouble() }, 0.001)
                val globe = with.keys.first { it.type == KeyType.GLOBE }
                val spaceWith = with.keys.first { it.type == KeyType.SPACE }
                val spaceWithout = without.keys.first { it.type == KeyType.SPACE }
                assertEquals(spaceWith.weight + globe.weight, spaceWithout.weight, 0.001f)
            }
        }
    }

    @Test
    fun thePhoneKeepsItsGlobeWhateverTheFlagSays() {
        val phone = KeyboardLayouts.of(LayerState.LETTERS, Languages.DEFAULT, screen = ScreenClass.PHONE, showGlobe = false)
        assertTrue(phone.rows.last().keys.any { it.type == KeyType.GLOBE })
    }
}
