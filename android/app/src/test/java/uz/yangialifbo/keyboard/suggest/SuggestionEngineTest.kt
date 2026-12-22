package uz.yangialifbo.keyboard.suggest

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.suggest.Suggestion.Kind

class SuggestionEngineTest {

    private val lexicon = TestLexicon.of(
        words = mapOf(
            "bu" to 9000, "bugun" to 5000, "bugungi" to 3000, "bugunga" to 1000, "yaxşi" to 4000,
            "yaxşilik" to 500, "men" to 8000, "ham" to 7000, "uçun" to 9500, "Toşkent" to 6000, "şahar" to 2000,
        ),
        following = mapOf("men" to listOf("ham", "uçun", "bugun", "bu"), "yaxşi" to listOf("bu")),
    )

    private class User(
        val words: Map<String, Double> = emptyMap(),
        val pairs: Map<String, List<Pair<String, Double>>> = emptyMap(),
    ) : UserWords {
        override fun count(word: String) = words[word] ?: 0.0
        override fun completions(prefix: String, limit: Int) =
            words.entries.filter { it.key.startsWith(prefix) }.sortedByDescending { it.value }.take(limit).map { it.key to it.value }
        override fun following(previous: String) = pairs[previous].orEmpty()
        override fun isKept(spelling: String) = false
    }

    private fun engine(user: UserWords = UserWords.None) = SuggestionEngine({ lexicon }, user)

    private fun texts(bar: SuggestionBar) = bar.slots.map { it?.text }

    @Test
    fun theMostFrequentCompletionSitsInTheMiddle() {
        assertEquals(listOf("bugungi", "bugun", "bugunga"), texts(engine().forTyped("bug", true)))
    }

    @Test
    fun aWholeWordStaysInTheMiddle() {
        assertEquals(listOf("bugun", "bu", "bugungi"), texts(engine().forTyped("bu", true)))
    }

    @Test
    fun nothingKnownMeansNoBar() {
        assertTrue(engine().forTyped("qzx", true).isEmpty)
        assertTrue(engine().forTyped("", true).isEmpty)
    }

    @Test
    /** As typed, the new form (what a separator puts in, bold), the best completion. */
    fun theOldSpellingIsRewrittenInTheMiddleAndCompletedOnTheRight() {
        val bar = engine().forTyped("yaxsh", true)
        assertEquals("yaxsh", bar.left!!.text)
        assertEquals(Kind.TYPED, bar.left!!.kind)
        assertEquals(Suggestion("yaxş", Kind.CORRECTION), bar.middle)
        assertEquals("yaxşi", bar.right!!.text)
        assertTrue(bar.emphasised)
    }

    @Test
    fun aCorrectionIsBoldOnlyWhenASeparatorWouldApplyIt() {
        val on = engine().forTyped("yaxshi", autoCorrect = true)
        assertEquals(Suggestion("yaxşi", Kind.CORRECTION), on.middle)
        assertTrue(on.emphasised)
        val off = engine().forTyped("yaxshi", autoCorrect = false)
        assertEquals("yaxşi", off.middle!!.text)
        assertFalse(off.emphasised)
    }

    @Test
    fun anUnknownNewSpellingIsConvertedToo() {
        val bar = engine().forTyped("shqz", true)
        assertEquals(listOf("shqz", "şqz", null), texts(bar))
        assertEquals(Kind.CORRECTION, bar.middle!!.kind)
        assertTrue(bar.emphasised)
    }

    @Test
    fun theCaseTypedIsKept() {
        assertEquals("Bugun", engine().forTyped("Bug", true).middle!!.text)
        assertEquals("BUGUN", engine().forTyped("BUG", true).middle!!.text)
        assertEquals(listOf("tosh", "toş", "Toşkent"), texts(engine().forTyped("tosh", true)))
    }

    @Test
    fun theUsersOwnWordsComeFirst() {
        val user = User(words = mapOf("bugunga" to 200.0, "bugdoyzor" to 3000.0, "bugxato" to 1.0))
        val bar = engine(user).forTyped("bug", true)
        assertEquals("bugdoyzor", bar.middle!!.text)
        assertFalse("a word typed once is not offered", texts(bar).contains("bugxato"))
    }

    @Test
    fun anOldSpellingTheUserTypedIsOfferedInTheNew() {
        val user = User(words = mapOf("yaxshi" to 50.0))
        assertFalse(texts(engine(user).forTyped("yaxs", true)).contains("yaxshi"))
    }

    @Test
    fun nextWordsComeBestFirst() {
        assertEquals(listOf("ham", "uçun", "bugun"), engine().nextWords("men"))
        assertEquals(emptyList<String>(), engine().nextWords("qzx"))
    }

    @Test
    fun nextWordsAreFoundBehindTheOldSpellingToo() {
        assertEquals(listOf("bu"), engine().nextWords("yaxshi"))
    }

    @Test
    fun theUsersOwnNextWordsComeFirstOnceRepeated() {
        val user = User(pairs = mapOf("men" to listOf("keldim" to 3.0, "ketdim" to 1.0)))
        assertEquals(listOf("keldim", "ham", "uçun"), engine(user).nextWords("men"))
    }

    @Test
    fun theShippedLexiconCompletesAndPredicts() {
        val engine = SuggestionEngine({ TestLexicon.shipped })
        assertEquals("yaxşi", engine.forTyped("yaxsh", true).right!!.text)
        assertEquals("alaykum", engine.nextWords("assalomu").first())
        assertEquals(3, engine.nextWords("men").size)
        assertTrue(engine.forTyped("bug", true).slots.any { it?.text == "bugun" })
    }
}
