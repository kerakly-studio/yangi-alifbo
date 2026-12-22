package uz.yangialifbo.keyboard.model

import org.junit.Assert.assertEquals
import org.junit.Test

class SkinToneTest {

    @Test
    fun theToneIsRememberedPerEmojiNotGlobally() {
        val s = SkinChoices()
        s.choose("👋", 2)
        assertEquals(2, s.toneOf("👋"))
        assertEquals(-1, s.toneOf("👍"))
    }

    @Test
    fun choosingThePlainEmojiForgetsTheTone() {
        val s = SkinChoices()
        s.choose("👋", 3)
        s.choose("👋", -1)
        assertEquals(-1, s.toneOf("👋"))
        assertEquals(0, s.size)
    }

    @Test
    fun keepsTwoHundredAndDropsTheLeastRecentlyChosen() {
        val s = SkinChoices()
        for (i in 0 until 210) s.choose("e$i", i % 5)
        assertEquals(200, s.size)
        assertEquals(-1, s.toneOf("e0"))
        assertEquals(209 % 5, s.toneOf("e209"))
    }

    @Test
    fun rechoosingRefreshesRecency() {
        val s = SkinChoices(limit = 2)
        s.choose("a", 0); s.choose("b", 1); s.choose("a", 4); s.choose("c", 2)
        assertEquals(4, s.toneOf("a"))
        assertEquals(-1, s.toneOf("b"))
    }

    @Test
    fun roundTripsAndIgnoresBadLines() {
        val s = SkinChoices()
        s.choose("👋", 1); s.choose("👨‍👩‍👧", 4)
        val back = SkinChoices.decode(s.encode() + "\nbroken\nx=9\ny=z")
        assertEquals(1, back.toneOf("👋"))
        assertEquals(4, back.toneOf("👨‍👩‍👧"))
        assertEquals(2, back.size)
    }
}
