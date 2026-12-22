package uz.yangialifbo.keyboard.suggest

import org.junit.Assert.assertEquals
import org.junit.Test

class UzTransliteratorTest {

    private fun check(typed: String, expected: String) = assertEquals(typed, expected, UzTransliterator.convert(typed))

    @Test
    fun theOldSpellingsBecomeTheNewLetters() {
        check("yaxshimisiz", "yaxşimisiz")
        check("choy", "çoy")
        check("o'zbek", "özbek")
        check("O'zbekiston", "Özbekiston")
        check("g'isht", "ğişt")
        check("ma'no", "maʼno")
        check("Shahar", "Şahar")
    }

    @Test
    fun everyApostropheTheKeyboardsTypeCounts() {
        for (a in listOf("'", "’", "‘", "ʻ", "ʼ", "`", "´")) {
            check("o${a}zbek", "özbek")
            check("G${a}ofur", "Ğofur")
            check("ma${a}no", "maʼno")
        }
    }

    @Test
    fun capitalsFollowTheFirstLetterOfThePair() {
        check("SHAHAR", "ŞAHAR")
        check("CHOY", "ÇOY")
        check("O'ZBEK", "ÖZBEK")
        check("shAhar", "şAhar")
    }

    @Test
    fun theRestStays() {
        check("salom", "salom")
        check("tong", "tong")
        check("bog'", "boğ")
        check("'salom", "'salom") // a quote in front of a word
        check("s", "s")
        check("", "")
    }
}
