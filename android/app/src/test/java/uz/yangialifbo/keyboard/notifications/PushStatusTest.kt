package uz.yangialifbo.keyboard.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PushStatusTest {

    @Test fun detailIsShortenedAndSingleLine() {
        val long = "x".repeat(200)
        assertEquals(PushStatus.MAX_DETAIL, PushStatus.shorten(long).length)
        assertEquals("a b", PushStatus.shorten("a\nb"))
    }

    @Test fun topicsSucceedOnlyWhenAllDo() {
        assertTrue(PushStatus.topicsStep(listOf(null, null)).ok)
        val failed = PushStatus.topicsStep(listOf(null, RuntimeException("boom")))
        assertFalse(failed.ok)
        assertEquals("boom", failed.detail)
    }
}
