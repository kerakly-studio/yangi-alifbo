package uz.yangialifbo.keyboard.voice

import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Decides from the loudness of 100 ms chunks when dictation should end by itself: [silenceMs] of quiet
 * after the person has spoken, or [startTimeoutMs] without any speech at all (0 = that check is off).
 *
 * An energy based voice activity check with a moving noise floor, not the model's own VAD (which the
 * recognizer does not expose per chunk). Speech is a chunk clearly above the floor, two in a row (a click
 * is not speech); quiet is a chunk near the floor. The floor follows the quietest recent level, so a
 * noisy room or a constant hum does not count as speech.
 */
class SilenceWatch(private val silenceMs: Long, private val startTimeoutMs: Long) {
    enum class Verdict { LISTEN, SILENCE, NO_SPEECH }

    /** Speech was heard at some point. */
    var spoke = false
        private set
    private var elapsed = 0L
    private var quiet = 0L
    private var loudRun = 0
    private var floor = -1.0

    /** One chunk of [ms] milliseconds with the RMS [rms] (16-bit sample units). */
    fun feed(rms: Double, ms: Long): Verdict {
        elapsed += ms
        // The first chunk may already be speech: never start the floor above a quiet room's.
        if (floor < 0) floor = rms.coerceIn(MIN_FLOOR, START_FLOOR_MAX)
        val loud = rms > maxOf(floor * ON_RATIO, MIN_ON)
        val near = rms < maxOf(floor * OFF_RATIO, MIN_OFF)
        // Down fast, up slowly and only while nobody speaks.
        if (rms < floor) floor += (rms - floor) * 0.5
        else if (!loud && !spoke) floor += (rms - floor) * 0.05
        floor = floor.coerceIn(MIN_FLOOR, MAX_FLOOR)
        if (!spoke) {
            loudRun = if (loud) loudRun + 1 else 0
            if (loudRun >= 2) { spoke = true; quiet = 0 }
        } else {
            quiet = if (near) quiet + ms else 0
        }
        return when {
            spoke && silenceMs > 0 && quiet >= silenceMs -> Verdict.SILENCE
            !spoke && startTimeoutMs > 0 && elapsed >= startTimeoutMs -> Verdict.NO_SPEECH
            else -> Verdict.LISTEN
        }
    }

    companion object {
        private const val MIN_FLOOR = 20.0
        private const val MAX_FLOOR = 700.0
        private const val START_FLOOR_MAX = 100.0
        private const val ON_RATIO = 3.0
        private const val OFF_RATIO = 2.0
        private const val MIN_ON = 350.0
        private const val MIN_OFF = 220.0

        fun rms(pcm: ShortArray, n: Int): Double {
            if (n <= 0) return 0.0
            var sum = 0.0
            for (i in 0 until n) sum += pcm[i].toDouble() * pcm[i]
            return sqrt(sum / n)
        }

        /** Loudness for the screen: -58 dBFS and below is 0, -18 dBFS and above is 1. */
        fun level(rms: Double): Float {
            val db = 20 * log10(maxOf(rms, 1.0) / 32768.0)
            return ((db + 58) / 40).toFloat().coerceIn(0f, 1f)
        }
    }
}
