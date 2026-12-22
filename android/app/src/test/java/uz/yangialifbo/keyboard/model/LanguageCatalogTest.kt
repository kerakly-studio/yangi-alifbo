package uz.yangialifbo.keyboard.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Integrity of the whole language catalogue (android/LANGUAGES.md). */
class LanguageCatalogTest {

    private fun rows(language: KeyboardLanguage) = LanguageCatalog.layoutOf(language).rows

    private fun keyCounts(language: KeyboardLanguage): List<Int> =
        KeyboardLayouts.of(LayerState.LETTERS, language, numberRowEnabled = false).rows.map { it.keys.size }

    @Test
    fun everyIdIsUniqueAndResolvable() {
        val ids = Languages.ALL.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        for (language in Languages.ALL) assertEquals(language, Languages.byId(language.id))
        assertEquals(Languages.DEFAULT, Languages.byId(null))
        assertEquals(Languages.DEFAULT, Languages.byId("klingon"))
    }

    @Test
    fun theCatalogueCoversTheScriptsWePromised() {
        val ids = Languages.ALL.map { it.id }.toSet()
        val expected = setOf(
            "uz_new", "uz_cyrl", "ru", "en", "kaa",
            "tr", "de", "fr", "es", "it", "pt", "pl", "ro", "az", "tk", "id", "sv", "vi",
            "uk", "be", "bg", "sr", "kk", "ky", "tg", "mn",
            "ar", "fa", "he", "el", "ka", "hy", "ko",
        )
        assertTrue(ids.containsAll(expected))
    }

    @Test
    fun onlyUzNewHasLayoutVariantsAndItAloneHasNoOwnRows() {
        assertTrue(Languages.UZ_NEW.hasVariants)
        assertEquals(listOf(Languages.UZ_NEW), Languages.ALL.filter { it.hasVariants })
        assertEquals(listOf(Languages.UZ_NEW), Languages.ALL.filter { it.layout == null })
    }

    @Test
    fun everyLanguageHasThreeRowsAndNoDuplicateKeys() {
        for (language in Languages.ALL) {
            val letters = rows(language).flatten()
            assertEquals("${language.id} rows", LanguageLayout.ROW_COUNT, rows(language).size)
            assertEquals("${language.id} duplicates", letters.size, letters.distinct().size)
            assertTrue("${language.id} empty", letters.isNotEmpty())
        }
    }

    @Test
    fun noRowIsWiderThanTheKeyboardCanDraw() {
        for (language in Languages.ALL) {
            for (row in rows(language)) {
                assertTrue("${language.id} row of ${row.size}", row.size in 1..MAX_KEYS_PER_ROW)
            }
        }
    }

    @Test
    fun exactlyThreeLanguagesAreRightToLeft() {
        val rtl = Languages.ALL.filter { it.isRtl }.map { it.id }.toSet()
        assertEquals(setOf("ar", "fa", "he"), rtl)
        for (language in Languages.ALL.filter { it.isRtl }) {
            assertTrue("${language.id} script", language.script in setOf(Script.ARABIC, Script.HEBREW))
        }
        assertFalse(Languages.byId("tr").isRtl)
    }

    @Test
    fun koreanIsTheOnlyComposedLanguageAndCarriesOnlyJamo() {
        val composed = Languages.ALL.filter { it.usesHangul }
        assertEquals(listOf("ko"), composed.map { it.id })
        val jamo = rows(composed.first()).flatten()
        // Every key is a single Hangul compatibility jamo (U+3131..U+3163).
        for (key in jamo) {
            assertEquals("key $key", 1, key.length)
            assertTrue("key $key", key[0].code in 0x3131..0x3163)
        }
    }

    @Test
    fun turkishHasBothDottedAndDotlessI() {
        val letters = rows(Languages.byId("tr")).flatten()
        assertTrue(letters.containsAll(listOf("ı", "i", "ğ", "ü", "ş", "ö", "ç")))
        assertEquals(listOf(12, 11, 11, 6), keyCounts(Languages.byId("tr")))
    }

    @Test
    fun arabicUsesTheStandardArrangement() {
        val arabic = Languages.byId("ar")
        assertEquals(
            listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج", "د"),
            rows(arabic)[0],
        )
        assertTrue(arabic.isRtl)
    }

    @Test
    fun everyLanguageKeepsTheSameChromeAndHeight() {
        for (language in Languages.ALL) {
            for (numberRow in listOf(false, true)) {
                val expected = if (numberRow) 5 else 4
                for (layer in LayerState.entries) {
                    assertEquals(
                        "${language.id} $layer",
                        expected,
                        KeyboardLayouts.of(layer, language, numberRowEnabled = numberRow).rowCount,
                    )
                }
            }
            val bottom = KeyboardLayouts.of(LayerState.LETTERS, language).rows.last()
            assertEquals(
                "${language.id} bottom",
                listOf(
                    KeyType.SYMBOLS, KeyType.COMMA, KeyType.GLOBE, KeyType.SPACE,
                    KeyType.PUNCTUATION, KeyType.ENTER,
                ),
                bottom.keys.map { it.type },
            )
            assertEquals("${language.id} space", language.spaceLabel, bottom.keys[3].label)
        }
    }

    @Test
    fun rightToLeftLanguagesMirrorTheirBrackets() {
        val ltr = KeyboardLayouts.of(LayerState.SYMBOLS1, Languages.byId("en"))
        val rtl = KeyboardLayouts.of(LayerState.SYMBOLS1, Languages.byId("ar"))
        fun order(layout: KeyboardLayout) = layout.rows.flatMap { it.keys }
            .map { it.label }.filter { it == "(" || it == ")" }
        assertEquals(listOf("(", ")"), order(ltr))
        assertEquals(listOf(")", "("), order(rtl))
    }

    @Test
    fun enabledLanguageListsRoundTripAndNeverGoEmpty() {
        // A fresh install enables both Uzbek scripts, not just the new alphabet alone.
        assertEquals(listOf(Languages.UZ_NEW, Languages.byId("uz_cyrl")), Languages.parseList(null))
        assertEquals(listOf(Languages.UZ_NEW, Languages.byId("uz_cyrl")), Languages.parseList("nope,bogus"))
        val ordered = listOf(Languages.byId("ru"), Languages.UZ_NEW, Languages.byId("ko"))
        assertEquals(ordered, Languages.parseList(Languages.joinList(ordered)))
        assertEquals(ordered, Languages.parseList("ru,uz_new,ko,ru"))
        assertEquals(Languages.DEFAULT_ENABLED, Languages.parseList(Languages.joinList(emptyList())))
    }

    @Test
    fun defaultEnabledLanguagesAreBothUzbekScripts() {
        assertEquals(listOf("uz_new", "uz_cyrl"), Languages.DEFAULT_ENABLED.map { it.id })
    }

    @Test
    fun arabicAndPersianKeepBothTheirCommaAndTheirPeriodMarksOnTheCommaKey() {
        for (id in listOf("ar", "fa")) {
            val language = Languages.byId(id)
            assertEquals(
                "$id period",
                listOf("َ", "ُ", "ِ", "ْ", "ّ", "ً", "ٌ", "ٍ"),
                language.periodLongPress,
            )
            assertEquals("$id comma", listOf("،", "؛", "؟"), language.commaLongPress)

            val bottom = KeyboardLayouts.of(LayerState.LETTERS, language).rows.last().keys
            // Nothing was lost with the period key: every mark of both lists is on the key.
            val marks = bottom.first { it.type == KeyType.PUNCTUATION }.longPress
            assertTrue("$id comma marks", marks.containsAll(language.commaLongPress))
            assertTrue("$id tashkil", marks.containsAll(language.periodLongPress))
        }
    }

    @Test
    fun theOverrideAppliesOnEveryLayerSoTheBottomRowNeverChangesMidSwitch() {
        val arabic = Languages.byId("ar")
        for (layer in LayerState.entries) {
            val bottom = KeyboardLayouts.of(layer, arabic).rows.last().keys
            val marks = bottom.first { it.type == KeyType.PUNCTUATION }.longPress
            assertTrue("$layer comma marks", marks.containsAll(arabic.commaLongPress))
            assertTrue("$layer tashkil", marks.containsAll(arabic.periodLongPress))
        }
    }

    @Test
    fun otherLanguagesStillUseTheCommonCommaList() {
        for (id in listOf("en", "ru", "tr", "uz_new")) {
            val language = Languages.byId(id)
            assertTrue("$id period override", language.periodLongPress.isEmpty())
            assertTrue("$id comma override", language.commaLongPress.isEmpty())
            val bottom = KeyboardLayouts.of(LayerState.LETTERS, language).rows.last().keys
            assertEquals(CommonKeys.COMMA_VARIANTS, bottom.first { it.type == KeyType.PUNCTUATION }.longPress)
        }
    }

    private companion object {
        /** Beyond this a key would be narrower than a fingertip. */
        const val MAX_KEYS_PER_ROW = 12
    }
}
