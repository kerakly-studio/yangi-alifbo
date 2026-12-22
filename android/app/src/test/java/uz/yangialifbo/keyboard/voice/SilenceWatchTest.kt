package uz.yangialifbo.keyboard.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.voice.SilenceWatch.Verdict

class SilenceWatchTest {
    private fun SilenceWatch.feedFor(rms: Double, seconds: Double): Verdict {
        var last = Verdict.LISTEN
        repeat((seconds * 10).toInt()) { last = feed(rms, 100); if (last != Verdict.LISTEN) return last }
        return last
    }

    @Test fun stopsThreeSecondsAfterSpeech() {
        val w = SilenceWatch(3000, 7000)
        assertEquals(Verdict.LISTEN, w.feedFor(60.0, 1.0))
        assertEquals(Verdict.LISTEN, w.feedFor(2000.0, 2.0))
        assertTrue(w.spoke)
        assertEquals(Verdict.LISTEN, w.feedFor(60.0, 2.8))
        assertEquals(Verdict.SILENCE, w.feedFor(60.0, 0.3))
    }

    @Test fun aPauseShorterThanTheLimitKeepsListening() {
        val w = SilenceWatch(3000, 7000)
        w.feedFor(2000.0, 1.0)
        assertEquals(Verdict.LISTEN, w.feedFor(60.0, 2.5))
        assertEquals(Verdict.LISTEN, w.feedFor(2000.0, 1.0))
        assertEquals(Verdict.LISTEN, w.feedFor(60.0, 2.5))
        assertEquals(Verdict.SILENCE, w.feedFor(60.0, 1.0))
    }

    @Test fun stopsWhenNobodySpeaks() {
        val w = SilenceWatch(3000, 7000)
        assertEquals(Verdict.LISTEN, w.feedFor(50.0, 6.8))
        assertEquals(Verdict.NO_SPEECH, w.feedFor(50.0, 0.3))
        assertTrue(!w.spoke)
    }

    @Test fun oneClickIsNotSpeech() {
        val w = SilenceWatch(3000, 7000)
        w.feed(40.0, 100); w.feed(5000.0, 100)
        assertEquals(Verdict.NO_SPEECH, w.feedFor(40.0, 7.0))
    }

    @Test fun aSteadyHumIsNotSpeech() {
        val w = SilenceWatch(3000, 7000)
        assertEquals(Verdict.NO_SPEECH, w.feedFor(300.0, 8.0))
    }

    @Test fun speechRightAtTheStartIsStillHeard() {
        val w = SilenceWatch(3000, 7000)
        w.feedFor(1800.0, 1.0)
        assertTrue(w.spoke)
        assertEquals(Verdict.SILENCE, w.feedFor(80.0, 3.5))
    }

    @Test fun zeroTurnsEachCheckOff() {
        val w = SilenceWatch(0, 0)
        assertEquals(Verdict.LISTEN, w.feedFor(50.0, 30.0))
        w.feedFor(2000.0, 1.0)
        assertEquals(Verdict.LISTEN, w.feedFor(50.0, 30.0))
    }

    @Test fun levelIsClamped() {
        assertEquals(0f, SilenceWatch.level(0.0), 0f)
        assertEquals(1f, SilenceWatch.level(30000.0), 0f)
        assertTrue(SilenceWatch.level(1500.0) in 0.5f..0.95f)
    }
}
