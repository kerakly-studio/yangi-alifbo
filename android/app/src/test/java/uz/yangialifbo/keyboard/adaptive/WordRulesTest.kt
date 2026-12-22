package uz.yangialifbo.keyboard.adaptive

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WordRulesTest {

    @Test
    fun ordinaryWordsAreStorable() {
        for (w in listOf("yaxshi", "bilan", "uçun", "yöq", "aʼlo", "sanʼat", "ōz", "aaa", "ng")) assertTrue(w, WordRules.isStorable(w))
    }

    @Test
    fun lengthIsBounded() {
        assertFalse(WordRules.isStorable("a"))
        assertFalse(WordRules.isStorable(""))
        assertTrue(WordRules.isStorable("ab".repeat(12)))
        assertFalse(WordRules.isStorable("ab".repeat(12) + "c"))
    }

    @Test
    fun digitsOtherScriptsAndUpperCaseAreRejected() {
        for (w in listOf("ab1", "1ab", "салом", "مرحبا", "Yaxshi", "ab-cd", "ab cd", "ab.")) assertFalse(w, WordRules.isStorable(w))
    }

    @Test
    fun tutukOnlyInsideTheWord() {
        assertFalse(WordRules.isStorable("ʼlo"))
        assertFalse(WordRules.isStorable("salomʼ"))
        assertFalse(WordRules.isStorable("aʼʼlo"))
    }

    @Test
    fun keyMashingIsRejected() {
        assertFalse(WordRules.isStorable("aaaa"))
        assertFalse(WordRules.isStorable("baaaab"))
        assertTrue(WordRules.isStorable("baaab"))
    }

    @Test
    fun apostropheFamily() {
        for (c in "'’‘ʻʼ") assertTrue("$c", WordRules.isApostrophe(c.code))
        assertFalse(WordRules.isApostrophe('a'.code))
        assertFalse(WordRules.isApostrophe('"'.code))
    }
}
