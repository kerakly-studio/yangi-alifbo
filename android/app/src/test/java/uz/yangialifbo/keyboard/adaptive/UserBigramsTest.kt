package uz.yangialifbo.keyboard.adaptive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class UserBigramsTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun followersAreMostUsedFirstAndSurviveAFile() {
        val bigrams = UserBigrams()
        bigrams.add("men", "ham", 10)
        bigrams.add("men", "bor", 10)
        bigrams.add("men", "bor", 10)
        // Taken back twice: kept for good.
        bigrams.keep("shahar", remember = true)
        bigrams.keep("shahar", remember = true)
        bigrams.keep("choy", remember = false)
        val copy = UserBigrams().apply { load(bigrams.serialize(), 10) }
        assertEquals(listOf("bor", "ham"), copy.following("men", 10).map { it.first })
        assertTrue(copy.isKept("shahar"))
        assertFalse("kept only for the session", copy.isKept("choy"))
        assertTrue(bigrams.isKept("choy"))
    }

    @Test
    fun theListStaysBounded() {
        val bigrams = UserBigrams(capacity = 10)
        repeat(100) { bigrams.add("men", "so" + ('a' + it % 26) + ('a' + it / 26), 1) }
        assertTrue(bigrams.size <= 11)
    }

    @Test
    fun rubbishInTheFileIsSkipped() {
        val bigrams = UserBigrams()
        bigrams.load("#v1\nb\tmen\t12\t3\t1\nb\tx\ny\nk\ta\tb\nb\tmen\tham\t2.0\t1\n", 1)
        assertEquals(listOf("ham"), bigrams.following("men", 1).map { it.first })
        bigrams.load("#v9\nb\tmen\tham\t2.0\t1\n", 1)
        assertEquals(0, bigrams.size)
    }

    @Test
    fun theStoreWritesAndForgetsThePairs() {
        val words = File(folder.root, "words.tsv")
        val pairs = File(folder.root, "pairs.tsv")
        fun store() = WordStore(words, writer = { f, t -> f.writeText(t) }, today = { 5 }, bigramFile = pairs).apply { load() }
        val first = store()
        first.onWord("ham")
        first.onPair("men", "ham")
        first.onWord("bor")
        first.onPair("men", "bor")
        first.onWordUndone("bor")
        first.keep("shahar", remember = true)
        first.keep("shahar", remember = true)
        first.save()
        val second = store()
        assertEquals(listOf("ham"), second.following("men").map { it.first })
        assertEquals(1.0, second.count("ham"), 0.001)
        assertTrue(second.isKept("shahar"))
        second.clear()
        assertFalse(pairs.exists())
        assertEquals(emptyList<String>(), store().following("men").map { it.first })
    }

    @Test
    fun oneRefusalLastsOnlyUntilTheKeyboardGoesTwoLastForGood() {
        val bigrams = UserBigrams()
        bigrams.keep("yaxshi", remember = true)
        assertTrue(bigrams.isKept("yaxshi"))
        bigrams.endSession()
        assertFalse("once may be a slip", bigrams.isKept("yaxshi"))
        bigrams.keep("yaxshi", remember = true)
        bigrams.endSession()
        assertTrue("twice is meant", bigrams.isKept("yaxshi"))
        assertTrue(bigrams.serialize().contains("k\tyaxshi"))
    }
}
