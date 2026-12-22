package uz.yangialifbo.keyboard.suggest

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** When a spelling may be replaced without asking: against the lexicon the app ships. */
class CorrectionRuleTest {

    private val engine = SuggestionEngine({ TestLexicon.shipped })

    private fun check(typed: String, expected: String?) = assertEquals(typed, expected, engine.correction(typed))

    @Test
    fun aKnownWordInTheOldSpellingIsReplaced() {
        check("yaxshimisiz", "yaxşimisiz")
        check("yaxshi", "yaxşi")
        check("choy", "çoy")
        check("o'zbek", "özbek")
        check("O'zbekiston", "Özbekiston")
        check("g'isht", "ğişt")
        check("ma'no", "maʼno")
        check("Shahar", "Şahar")
        check("SHAHAR", "ŞAHAR")
    }

    @Test
    fun aProperNounTypedSmallGetsTheLexiconsCapital() {
        check("o'zbekiston", "Özbekiston")
    }

    /** The rule of 2026-12-12: every old spelling is converted, known word or not, English or not. */
    @Test
    fun everyOldSpellingIsConvertedWhateverTheLexiconSays() {
        check("shqzxv", "şqzxv")
        check("o'qqzzv", "öqqzzv")
        check("shop", "şop")
        check("testlashni", "testlaşni")
        check("cash", "caş")
        check("ishlayapmanmi", "işlayapmanmi")
        check("o'qiyotganlarning", "öqiyotganlarning")
    }

    @Test
    fun aWordWithNothingToConvertIsLeftAlone() {
        for (word in listOf("WhatsApp", "the", "salom", "kerak")) assertNull(word, engine.correction(word))
    }

    @Test
    fun aClosingQuoteIsNotPartOfTheWord() {
        check("shahar'", null)
    }

    @Test
    fun aSpellingTakenBackBeforeIsConvertedAllTheSame() {
        val kept = object : UserWords by UserWords.None {
            override fun isKept(spelling: String) = spelling == "shahar"
        }
        val engine = SuggestionEngine({ TestLexicon.shipped }, kept)
        assertEquals("şahar", engine.correction("shahar"))
        assertEquals("Şahar", engine.correction("Shahar"))
    }

    @Test
    fun beforeTheLexiconIsReadTheWordIsStillConvertedButThereIsNoBar() {
        val engine = SuggestionEngine({ null })
        assertEquals("çoy", engine.correction("choy"))
        assertEquals(SuggestionBar.EMPTY, engine.forTyped("choy", autoCorrect = true))
        assertEquals(emptyList<String>(), engine.nextWords("men"))
    }
}
