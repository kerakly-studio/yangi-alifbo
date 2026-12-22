package uz.yangialifbo.keyboard.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EmojiSupportTest {

    private val skins = listOf("a1", "a2", "a3", "a4", "a5")
    private val data = EmojiData(
        mapOf(
            EmojiCategory.FACES to listOf(Emoji("old", 1.0f), Emoji("new", 15.0f)),
            EmojiCategory.PEOPLE to listOf(Emoji("a", 1.0f, skins), Emoji("b", 1.0f, listOf("b1", "b2", "b3", "b4", "b5"))),
            EmojiCategory.FLAGS to listOf(Emoji("newflag", 15.0f)),
        ),
    )

    private fun support(drawn: Set<String>) = EmojiSupport.compute(data) { it in drawn }

    @Test
    fun hidesWhatHasNoGlyphAndDropsEmptyCategories() {
        val filtered = support(setOf("old", "a", "a1", "a2", "a3", "a4", "a5", "b", "b1", "b2", "b3", "b4", "b5")).filter(data)
        assertEquals(listOf(EmojiCategory.FACES, EmojiCategory.PEOPLE), filtered.categories.keys.toList())
        assertEquals(listOf("old"), filtered.categories.getValue(EmojiCategory.FACES).map { it.text })
    }

    @Test
    fun anEmojiWithAnUndrawableToneIsKeptWithoutTones() {
        val filtered = support(setOf("old", "a", "a1", "a2", "a3", "a4", "a5", "b", "b1")).filter(data)
        val people = filtered.categories.getValue(EmojiCategory.PEOPLE)
        assertEquals(skins, people[0].skins)
        assertEquals(emptyList<String>(), people[1].skins)
    }

    @Test
    fun cacheStringRoundTrips() {
        val s = support(setOf("old", "a"))
        val back = EmojiSupport.decode(s.encode())!!
        assertEquals(s.missing, back.missing)
        assertEquals(s.noSkins, back.noSkins)
        assertEquals(s.filter(data).flat, back.filter(data).flat)
    }

    @Test
    fun brokenCacheIsRejected() {
        assertNull(EmojiSupport.decode(null))
        assertNull(EmojiSupport.decode("1,2"))
        assertNull(EmojiSupport.decode("x;y"))
    }
}
