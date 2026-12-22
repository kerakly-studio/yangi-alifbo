package uz.yangialifbo.keyboard.adaptive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WordStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val out = DoubleArray(2)
    private var day = 20_000

    private fun store(
        file: File = File(folder.root, "typing_words.tsv"),
        seed: Map<String, Double> = emptyMap(),
        saveEvery: Int = 50,
        writer: (File, String) -> Unit = { f, t -> f.writeText(t) },
    ) = WordStore(file, { seed }, writer, { day }, saveEvery)

    @Test
    fun wordsSurviveASaveAndLoad() {
        val first = store()
        first.load()
        first.onWord("yaxshi")
        first.onWord("yaxshi")
        first.onWord("yaxta")
        first.save()

        val second = store()
        second.load()
        assertEquals(2, second.wordCount)
        assertTrue(second.childCounts("yax", 's', 't', out))
        assertEquals(2.0, out[0], 1e-6)
        assertEquals(1.0, out[1], 1e-6)
    }

    @Test
    fun wordsBeforeTheLoadFinishesAreIgnored() {
        val s = store()
        assertFalse(s.ready)
        s.onWord("salom")
        assertFalse(s.childCounts("sa", 'l', 'k', out))
        s.load()
        assertTrue(s.ready)
        assertEquals(0, s.wordCount)
    }

    @Test
    fun savesAfterEveryNChangesAndOnSave() {
        val writes = ArrayList<String>()
        val s = store(saveEvery = 3) { _, text -> writes += text }
        s.load()
        s.onWord("salom")
        s.onWord("dunyo")
        assertEquals(0, writes.size)
        s.onWord("kitob")
        assertEquals(1, writes.size)
        s.save()
        assertEquals(1, writes.size)
        s.onWordUndone("kitob")
        s.save()
        assertEquals(2, writes.size)
        assertTrue(writes.last().startsWith("#v1\n"))
        assertFalse(writes.last().contains("kitob"))
    }

    @Test
    fun theTimeASaveTakesIsMeasured() {
        val s = store { _, _ -> Thread.sleep(5) }
        s.load()
        assertEquals(0, s.lastSaveMicros)
        s.onWord("salom")
        s.save()
        assertTrue(s.lastSaveMicros >= 4_000)
        val first = s.lastSaveMicros
        s.onWord("dunyo")
        s.save()
        assertTrue(s.maxSaveMicros >= first)
        assertTrue(s.maxSaveMicros >= s.lastSaveMicros)
    }

    @Test
    fun saveTimesCanBeReset() {
        val s = store { _, _ -> Thread.sleep(2) }
        s.load()
        s.onWord("salom")
        s.save()
        assertTrue(s.maxSaveMicros > 0)
        s.resetSaveTimes()
        assertEquals(0, s.lastSaveMicros)
        assertEquals(0, s.maxSaveMicros)
    }

    @Test
    fun badFilesAreIgnored() {
        assertEquals(emptyList<WordModel.Entry>(), WordStore.parse(""))
        assertEquals(emptyList<WordModel.Entry>(), WordStore.parse("#v2\nsalom\t3.0\t100\n"))
        assertEquals(emptyList<WordModel.Entry>(), WordStore.parse("salom\t3.0\t100\n"))
        val parsed = WordStore.parse(
            "#v1\nsalom\t3.0\t100\nbroken\nab1\t2.0\t100\nx\tNaN\t100\ndunyo\tabc\t1\nkitob\t2.5\tx\nok\t1\t5\nSalom\t1\t5\n\n",
        )
        assertEquals(listOf("salom", "ok"), parsed.map { it.word })
    }

    @Test
    fun anUnreadableFileGivesAnEmptyButWorkingStore() {
        val dir = File(folder.root, "typing_words.tsv").apply { mkdirs() }
        assertTrue(dir.isDirectory)
        val s = store(file = dir)
        s.load()
        assertTrue(s.ready)
        assertEquals(0, s.wordCount)
    }

    @Test
    fun clearForgetsWordsAndDeletesTheFileButKeepsTheSeed() {
        val file = File(folder.root, "typing_words.tsv")
        val s = store(file = file, seed = mapOf("yaxshi" to 30.0))
        s.load()
        s.onWord("yaxta")
        s.save()
        assertTrue(file.exists())
        s.clear()
        assertFalse(file.exists())
        assertEquals(0, s.wordCount)
        assertTrue(s.childCounts("yax", 's', 't', out))
        assertEquals(30.0, out[0], 1e-6)
        assertEquals(0.0, out[1], 1e-6)
    }

    @Test
    fun oldWordsFadeOnLoad() {
        val s = store()
        s.load()
        repeat(8) { s.onWord("salom") }
        s.save()
        day += 60
        val later = store()
        later.load()
        assertTrue(later.childCounts("sa", 'l', 'k', out))
        assertEquals(4.0, out[0], 1e-3)
    }

    @Test
    fun theSeedIsScaledToItsMass() {
        val seed = SeedLexicon.parse("yaxshi\t300\nyaxta\t100\nab1\t50\nbroken\nbad\tx\n", mass = 1000.0)
        assertEquals(setOf("yaxshi", "yaxta"), seed.keys)
        assertEquals(750.0, seed.getValue("yaxshi"), 1e-9)
        assertEquals(1000.0, seed.values.sum(), 1e-9)
        assertEquals(emptyMap<String, Double>(), SeedLexicon.parse(""))
    }

    @Test
    fun theBundledLexiconParses() {
        val file = File("../../tools/adaptive_touch_sim/lexicon_uz_new.tsv")
        assertTrue("missing ${file.absolutePath}", file.exists())
        val seed = SeedLexicon.parse(file.readText())
        assertEquals(12000, seed.size)
        assertEquals(SeedLexicon.DEFAULT_MASS, seed.values.sum(), 1e-3)
    }

    @Test
    fun theAppAssetIsTheLexiconBuiltByTheTool() {
        val tool = File("../../tools/adaptive_touch_sim/lexicon_uz_new.tsv")
        val asset = File("src/main/assets/lexicon_uz_new.tsv")
        assertTrue(tool.exists() && asset.exists())
        assertEquals(tool.readText(), asset.readText())
    }
}
