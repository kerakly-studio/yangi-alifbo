package uz.yangialifbo.keyboard.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EmojiSearchTest {

    private val data: EmojiData by lazy {
        // Gradle runs unit tests from the module folder (android/app).
        EmojiData.parse(File("../../emoji/emoji.txt").readLines().asSequence())
    }
    private val lines by lazy { File("../../emoji/emoji_search.txt").readLines() }
    private val real by lazy { EmojiSearch.parse(lines.asSequence(), data.flat) }

    private fun texts(query: String, preferred: String = "uz") = real.search(query, preferred).map { it.text }

    private val small = EmojiSearch.parse(
        sequenceOf(
            "# comment",
            "31|one;scat|bir|раз",
            "32|cat|ikki;katta|два",
            "33|category|uch|три",
            "34|two|o‘rdak;shokolad|ёлка",
            "garbage",
        ),
        listOf("1", "2", "3", "4").map { Emoji(it, 1f) },
    )

    private fun found(query: String, preferred: String = "uz") = small.search(query, preferred).map { it.text }

    @Test
    fun wholeWordThenPrefixThenInside() {
        assertEquals(listOf("2", "3", "1"), found("cat"))
    }

    @Test
    fun shortQueriesMatchOnlyWordStarts() {
        assertEquals(listOf("2", "3"), found("ca"))
    }

    @Test
    fun apostrophesAndNewLettersAreTheOldSpelling() {
        for (query in listOf("o'rdak", "oʻrdak", "o’rdak", "o`rdak", "ördak", "ordak", "ORDAK")) {
            assertEquals(query, listOf("4"), found(query))
        }
        assertEquals(listOf("4"), found("şokolad"))
    }

    @Test
    fun cyrillicSearchesRussianAsTypedAndUzbekTransliterated() {
        assertEquals(listOf("4"), found("елка"))
        assertEquals(listOf("4"), found("ўрдак"))
        assertEquals(listOf("4"), found("шоколад"))
        assertEquals("yeyish", EmojiSearch.toLatin("ейиш"))
        assertEquals("kelajak", EmojiSearch.toLatin("келажак"))
    }

    @Test
    fun thePreferredLanguageComesFirst() {
        val search = EmojiSearch.parse(
            sequenceOf("31|tom|x|я", "32|x|tom|я"),
            listOf(Emoji("1", 1f), Emoji("2", 1f)),
        )
        assertEquals(listOf("2", "1"), search.search("tom", "uz").map { it.text })
        assertEquals(listOf("1", "2"), search.search("tom", "en").map { it.text })
    }

    @Test
    fun onlyAnExactNameOutranksThePanelOrder() {
        val search = EmojiSearch.parse(
            sequenceOf("31|face;smile|x|я", "32|cat smile|x|я", "33|smile|x|я"),
            listOf("1", "2", "3").map { Emoji(it, 1f) },
        )
        assertEquals(listOf("3", "1", "2"), search.search("smile").map { it.text })
    }

    @Test
    fun emptyAndUnknownQueriesFindNothing() {
        assertTrue(found("").isEmpty())
        assertTrue(found("  ' ").isEmpty())
        assertTrue(found("zzz").isEmpty())
    }

    @Test
    fun onlyShownEmojiAreFound() {
        val without = EmojiSearch.parse(lines.asSequence(), data.flat.filter { it.text != "😂" })
        assertTrue("😂" in texts("kulgi"))
        assertTrue("😂" !in without.search("kulgi").map { it.text })
    }

    @Test
    fun realWordsInEveryLanguage() {
        assertTrue("😂" in texts("kulgi"))
        assertTrue("😂" in texts("кулги"))
        assertTrue("🙂" in texts("smile", "en"))
        assertTrue("🙂" in texts("улыбка", "ru"))
        assertTrue("❤️" in texts("yurak"))
    }

    @Test
    fun resultsAreLimitedAndNeverRepeat() {
        val result = texts("yuz")
        assertEquals(EmojiSearch.LIMIT, result.size)
        assertEquals(result.size, result.distinct().size)
    }

    @Test
    fun queryBuffer() {
        val query = EmojiQuery()
        query.backspace()
        query.type("a")
        query.type("😀")
        query.backspace()
        assertEquals("a", query.text)
        repeat(100) { query.type("b") }
        assertEquals(40, query.text.length)
        query.clear()
        assertEquals("", query.text)
    }
}
