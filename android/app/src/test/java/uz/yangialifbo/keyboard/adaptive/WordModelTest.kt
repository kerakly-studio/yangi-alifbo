package uz.yangialifbo.keyboard.adaptive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class WordModelTest {

    private val out = DoubleArray(2)

    private fun counts(model: WordModel, prefix: String, a: Char, b: Char): Pair<Double, Double>? =
        if (model.childCounts(prefix, a, b, out)) out[0] to out[1] else null

    @Test
    fun countsFollowThePrefix() {
        val model = WordModel()
        repeat(5) { model.add("yaxshi", 0) }
        model.add("yaxta", 0)
        model.add("yozuv", 0)
        assertEquals(6.0 to 0.0, counts(model, "ya", 'x', 'z'))
        assertEquals(5.0 to 1.0, counts(model, "yax", 's', 't'))
        assertEquals(1.0 to 6.0, counts(model, "y", 'o', 'a'))
    }

    @Test
    fun anUnknownPrefixHasNoEvidenceAtAll() {
        val model = WordModel()
        model.add("yaxshi", 0)
        assertEquals(null, counts(model, "qq", 'a', 'b'))
        assertEquals(0.0 to 0.0, counts(model, "ya", 'q', 'w'))
    }

    @Test
    fun undoTakesTheCountBackAndForgetsTheWordAtZero() {
        val model = WordModel()
        model.add("salom", 0)
        model.add("salom", 0)
        model.undo("salom", 0)
        assertEquals(1.0 to 0.0, counts(model, "sa", 'l', 'k'))
        assertEquals(1, model.size)
        model.undo("salom", 0)
        assertEquals(0, model.size)
        assertEquals(0.0 to 0.0, counts(model, "sa", 'l', 'k'))
        model.undo("neverseen", 0)
    }

    @Test
    fun theSeedCountsWithoutBeingUserWords() {
        val model = WordModel()
        model.load(emptyList(), mapOf("yaxshi" to 40.0, "yaxta" to 10.0), 0)
        assertEquals(0, model.size)
        assertEquals(40.0 to 10.0, counts(model, "yax", 's', 't'))
        model.add("yaxta", 0)
        assertEquals(40.0 to 11.0, counts(model, "yax", 's', 't'))
    }

    @Test
    fun clearKeepsTheSeedAndDropsTheUserWords() {
        val model = WordModel()
        model.load(emptyList(), mapOf("yaxshi" to 40.0), 0)
        model.add("yaxta", 0)
        model.clear()
        assertEquals(0, model.size)
        assertEquals(40.0 to 0.0, counts(model, "yax", 's', 't'))
    }

    @Test
    fun countsFadeWithAHalfLifeOf60Days() {
        val model = WordModel()
        model.load(listOf(WordModel.Entry("salom", 8.0, 0)), emptyMap(), 60)
        assertEquals(4.0, model.entries().single().count, 1e-9)
        assertEquals(4.0 to 0.0, counts(model, "sa", 'l', 'k'))
        model.compact(60 * 9)
        assertEquals(0, model.size)
    }

    @Test
    fun usingAWordAgainAgesTheOldCountFirst() {
        val model = WordModel()
        model.load(listOf(WordModel.Entry("salom", 8.0, 0)), emptyMap(), 0)
        model.add("salom", 60)
        assertEquals(5.0, model.entries().single().count, 1e-9)
    }

    @Test
    fun theLeastUsedWordsAreEvictedAboveCapacity() {
        val model = WordModel(capacity = 100)
        repeat(10) { model.add("saqlanadi", 0) }
        for (i in 0 until 130) model.add("so" + ('a' + i / 26) + ('a' + i % 26), 0)
        assertTrue(model.size <= 110)
        assertTrue(model.entries().any { it.word == "saqlanadi" })
    }

    @Test
    fun loadDropsWordsThatBreakTheRules() {
        val model = WordModel()
        model.load(listOf(WordModel.Entry("ab1", 3.0, 0), WordModel.Entry("Salom", 3.0, 0), WordModel.Entry("salom", 3.0, 0)), emptyMap(), 0)
        assertEquals(listOf("salom"), model.entries().map { it.word })
    }

    @Test
    fun theTreeAgreesWithCountingByHand() {
        val rnd = Random(42)
        val letters = "abdefghiklmnoprstuvyzö"
        val model = WordModel()
        val words = HashMap<String, Int>()
        repeat(6000) {
            val len = 2 + rnd.nextInt(8)
            val w = String(CharArray(len) { letters[rnd.nextInt(letters.length)] })
            if (WordRules.isStorable(w)) {
                model.add(w, 0)
                words[w] = (words[w] ?: 0) + 1
            }
        }
        repeat(400) {
            val prefix = String(CharArray(rnd.nextInt(4)) { letters[rnd.nextInt(letters.length)] })
            val a = letters[rnd.nextInt(letters.length)]
            val b = letters[rnd.nextInt(letters.length)]
            val expectA = words.filterKeys { it.startsWith(prefix + a) }.values.sum().toDouble()
            val expectB = words.filterKeys { it.startsWith(prefix + b) }.values.sum().toDouble()
            val anyWithPrefix = words.keys.any { it.startsWith(prefix) }
            val got = counts(model, prefix, a, b)
            if (!anyWithPrefix) {
                assertEquals(null, got)
            } else {
                assertEquals("$prefix $a", expectA, got!!.first, 1e-3)
                assertEquals("$prefix $b", expectB, got.second, 1e-3)
            }
        }
        assertFalse(model.size == 0)
    }

    @Test
    fun aFullSizeModelIsFastAndSmallEnough() {
        val rnd = Random(7)
        val letters = "abdefghiklmnoprstuvyzö"
        val model = WordModel()
        repeat(32000) {
            val len = 3 + rnd.nextInt(8)
            model.add(String(CharArray(len) { letters[rnd.nextInt(letters.length)] }), 0)
        }
        val start = System.nanoTime()
        var hits = 0
        repeat(20000) { if (model.childCounts("sa", 'l', 'k', out)) hits++ }
        val micros = (System.nanoTime() - start) / 20000 / 1000.0
        assertTrue("took $micros us per lookup", micros < 50.0)
        assertTrue(hits > 0)
    }
}
