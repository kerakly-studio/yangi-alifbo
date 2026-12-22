package uz.yangialifbo.keyboard.suggest

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import uz.yangialifbo.keyboard.suggest.AbbreviationStore.Companion.Problem
import java.io.File

class AbbreviationStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun store(file: File = File(folder.root, "abbreviations.json")) =
        AbbreviationStore(file, writer = { f, text -> f.writeText(text) })

    @Test
    fun keysIgnoreCaseAndTheKindOfApostrophe() {
        assertEquals(AbbreviationStore.key("O'Z"), AbbreviationStore.key("oʻz"))
        val s = store()
        s.put(Abbreviation("Salam", "Assalomu alaykum"))
        assertNotNull(s.find("SALAM"))
        assertNull(s.find("salom"))
    }

    @Test
    fun theListSurvivesAReload() {
        val file = File(folder.root, "abbreviations.json")
        store(file).put(Abbreviation("tel", "Mening raqamim \"1\"\n2"))
        val again = store(file)
        again.reloadIfChanged()
        assertEquals("Mening raqamim \"1\"\n2", again.find("tel")!!.phrase)
    }

    @Test
    fun editingMovesTheEntryToItsNewKey() {
        val s = store()
        s.put(Abbreviation("a1", "x"))
        s.put(Abbreviation("b1", "y"), replacing = "a1")
        assertNull(s.find("a1"))
        assertEquals("y", s.find("b1")!!.phrase)
        assertEquals(1, s.size)
    }

    @Test
    fun aBrokenFileIsAnEmptyList() {
        val file = File(folder.root, "abbreviations.json").apply { writeText("{oops") }
        val s = store(file)
        s.reloadIfChanged()
        assertEquals(0, s.size)
    }

    @Test
    fun theRulesForAShortcutAndItsText() {
        assertEquals(Problem.LENGTH, AbbreviationStore.shortcutProblem(""))
        assertEquals(Problem.LENGTH, AbbreviationStore.shortcutProblem("a".repeat(31)))
        assertEquals(Problem.CHARACTERS, AbbreviationStore.shortcutProblem("a b"))
        assertNull(AbbreviationStore.shortcutProblem("a".repeat(30)))
        assertNull(AbbreviationStore.shortcutProblem("o'z"))
        assertEquals(Problem.PHRASE, AbbreviationStore.phraseProblem("  "))
        assertEquals(Problem.PHRASE, AbbreviationStore.phraseProblem("a".repeat(501)))
        assertTrue(AbbreviationStore.phraseProblem("a".repeat(500)) == null)
    }
}
