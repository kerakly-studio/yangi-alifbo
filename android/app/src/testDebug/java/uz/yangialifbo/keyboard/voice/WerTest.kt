package uz.yangialifbo.keyboard.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class WerTest {
    @Test fun normalisesCaseApostrophesAndPunctuation() {
        assertEquals(listOf("o'zbek", "tili", "bor"), Wer.words("O\u02BBzbek tili, bor."))
    }

    @Test fun distanceCountsSubstitutionsInsertionsDeletions() {
        assertEquals(0, Wer.distance(listOf("a", "b"), listOf("a", "b")))
        assertEquals(1, Wer.distance(listOf("a", "b"), listOf("a", "c")))
        assertEquals(1, Wer.distance(listOf("a", "b"), listOf("a")))
        assertEquals(2, Wer.distance(listOf("a"), listOf("x", "a", "y")))
    }
}
