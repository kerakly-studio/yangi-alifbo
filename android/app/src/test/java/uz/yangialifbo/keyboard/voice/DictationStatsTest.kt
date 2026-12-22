package uz.yangialifbo.keyboard.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DictationStatsTest {
    @Test fun percentilesUseTheNearestRank() {
        val s = DictationStats()
        (1..10).forEach { s.addLatency(it * 100L) }
        assertEquals(500, s.percentile(50))
        assertEquals(900, s.percentile(90))
        assertEquals(1000, s.percentile(100))
    }

    @Test fun noSamplesIsZero() {
        assertEquals(0, DictationStats().percentile(50))
    }

    @Test fun rtfIsRecognizerTimeOverAudioTime() {
        val s = DictationStats().apply { audioSeconds = 10.0; asrSeconds = 4.5 }
        assertEquals(0.45, s.rtf, 1e-9)
    }

    @Test fun fallingBehindIsReportedByBacklogOrByLatencyOverALongTalk() {
        val backlog = DictationStats().apply { peakBacklogMs = 3200; addLatency(500) }
        assertTrue(backlog.isFallingBehind())
        val growing = DictationStats().apply {
            (0 until 18).forEach { addLatency(if (it < 6) 700L else if (it < 12) 1800L else 3600L) }
        }
        assertTrue(growing.isFallingBehind())
        val steady = DictationStats().apply { (0 until 18).forEach { addLatency(600L + it % 3 * 50) } }
        assertFalse(steady.isFallingBehind())
        // A short talk: the delay rising within one sentence is normal.
        val shortTalk = DictationStats().apply { listOf(400L, 450, 500, 900, 1400, 2200, 3000).forEach(::addLatency) }
        assertFalse(shortTalk.isFallingBehind())
    }

    @Test fun summaryNamesTheNumbers() {
        val s = DictationStats().apply { audioSeconds = 10.0; asrSeconds = 12.0; peakBacklogMs = 3000; addLatency(800) }
        val text = s.summary("oqim 2")
        assertTrue(text, "RTF 1.20" in text)
        assertTrue(text, "telefon ulgurmayapti" in text)
        assertTrue(text, "medyana 800" in text)
        assertTrue(text, "oqim 2" in text)
    }
}
