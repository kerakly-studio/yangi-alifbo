package uz.yangialifbo.keyboard.model

import org.junit.Assert.assertEquals
import org.junit.Test

class EmojiRecentsTest {

    @Test
    fun newestFirstWithoutRepeats() {
        val r = EmojiRecents()
        r.use("😀"); r.use("😂"); r.use("😀")
        assertEquals(listOf("😀", "😂"), r.list)
    }

    @Test
    fun keepsAtMostThirty() {
        val r = EmojiRecents()
        repeat(40) { r.use("x$it") }
        assertEquals(30, r.list.size)
        assertEquals("x39", r.list.first())
        assertEquals("x10", r.list.last())
    }

    @Test
    fun roundTripsThroughItsEncodingIncludingSequences() {
        val r = EmojiRecents()
        r.use("🏳️‍🌈"); r.use("👋🏽"); r.use("🇺🇿")
        assertEquals(r.list, EmojiRecents.decode(r.encode()).list)
    }

    @Test
    fun decodeToleratesNullAndEmpty() {
        assertEquals(emptyList<String>(), EmojiRecents.decode(null).list)
        assertEquals(emptyList<String>(), EmojiRecents.decode("").list)
    }
}
