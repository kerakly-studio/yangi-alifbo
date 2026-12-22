package uz.yangialifbo.keyboard.suggest

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LexiconTest {

    private val words = mapOf("Toşkent" to 50, "tog" to 70, "toğ" to 90, "to" to 10, "maʼno" to 5, "u" to 200)

    @Test
    fun wordsAreFoundByTheirLowerCaseSpelling() {
        val lexicon = TestLexicon.of(words)
        assertEquals("Toşkent", lexicon.word(lexicon.find("toşkent")))
        assertTrue("maʼno" in lexicon)
        assertEquals(-1, lexicon.find("tos"))
    }

    @Test
    fun completionsAreTheMostFrequentFirst() {
        val lexicon = TestLexicon.of(words)
        assertEquals(listOf("toğ", "tog", "Toşkent"), lexicon.completions("to", 3).map(lexicon::word))
        assertEquals(emptyList<Int>(), lexicon.completions("x", 3))
    }

    @Test
    fun aDamagedFileIsRefused() {
        val bytes = TestLexicon.bytes(words)
        assertThrows(IllegalArgumentException::class.java) { Lexicon.parse(bytes.copyOf(bytes.size - 1)) }
        assertThrows(IllegalArgumentException::class.java) { Lexicon.parse(ByteArray(40)) }
    }

    @Test
    fun theShippedAssetIsWholeAndWithinItsBudget() {
        val lexicon = TestLexicon.shipped
        assertTrue(lexicon.size in 50_000..65_535)
        for (word in listOf("va", "yaxşi", "özbek", "ğişt", "çoy", "maʼno", "Özbekiston")) {
            assertTrue(word, Lexicon.key(word) in lexicon)
        }
        assertTrue(java.io.File("src/main/assets/${Lexicon.ASSET}").length() < 6_000_000)
    }
}
