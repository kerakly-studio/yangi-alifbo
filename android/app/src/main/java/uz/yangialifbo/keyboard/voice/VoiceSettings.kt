package uz.yangialifbo.keyboard.voice

import android.content.Context
import android.content.SharedPreferences

/** Debug-only switches of the voice PoC, set on the "Ovoz sinovi" screen. */
object VoiceSettings {
    private const val FILE = "voice_debug"
    // A new name on purpose: the old `keyboard_streaming` may still hold a "false" from earlier tests,
    // and the default has to be on for every install.
    private const val KEY_STREAMING = "keyboard_streaming_live"
    private const val KEY_THREADS = "threads"
    private const val KEY_LOW_CPU = "low_cpu"
    private const val KEY_BEAM = "beam"
    private const val KEY_LAST_SESSION = "last_session"
    private const val KEY_SILENCE_SEC = "silence_stop_sec"
    private const val KEY_START_TIMEOUT_SEC = "start_timeout_sec"

    /** [threads] value for "the phone's big cores" (see [VoiceDictation]). */
    const val THREADS_AUTO = 0
    const val BEAM_DEFAULT = 0
    const val BEAM_GREEDY = 1

    fun prefs(context: Context): SharedPreferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /**
     * Words appear in the field while speaking (default). Off = nothing until stop, then one
     * full-context pass.
     */
    fun streaming(context: Context): Boolean = prefs(context).getBoolean(KEY_STREAMING, true)

    fun setStreaming(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_STREAMING, on).apply()
    }

    /**
     * Threads of the recognizer. [THREADS_AUTO] = the phone's big cores, at most 2. Live decoding is made
     * of many small steps that tinyasr cannot split over threads (its header: 2 threads on the prime cores
     * gave ~1.5x on a Snapdragon 8 Elite, more none, little cores make it slower), and on the emulator
     * 4 threads did not beat 1 for live speech (streaming RTF 0.70 vs 0.62), while spinning threads cost
     * battery. Raise it by hand if the phone shows RTF > 1.
     */
    fun threads(context: Context): Int = prefs(context).getInt(KEY_THREADS, THREADS_AUTO)

    fun setThreads(context: Context, n: Int) {
        prefs(context).edit().putInt(KEY_THREADS, n).apply()
    }

    /**
     * tinyasr's `low_cpu`: re-decodes of the open sentence run half as often (every 0.64 s of audio
     * instead of 0.32 s, and wait 3x instead of 2x their own time), greedy search between sentence
     * ends, a shorter window for the end-of-turn check. Off by default: accuracy and the freshest text
     * first; turn it on when the phone cannot keep up (RTF over 1, latency growing).
     */
    fun lowCpu(context: Context): Boolean = prefs(context).getBoolean(KEY_LOW_CPU, false)

    fun setLowCpu(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_LOW_CPU, on).apply()
    }

    /** Beam of the passes that close a sentence ([BEAM_DEFAULT] = tinyasr's 4, [BEAM_GREEDY] = 1, faster). */
    fun beam(context: Context): Int = prefs(context).getInt(KEY_BEAM, BEAM_DEFAULT)

    fun setBeam(context: Context, beam: Int) {
        prefs(context).edit().putInt(KEY_BEAM, beam).apply()
    }

    /** Seconds of quiet after speech that end the dictation by itself; 0 = never. */
    fun silenceSec(context: Context): Int = prefs(context).getInt(KEY_SILENCE_SEC, DEFAULT_SILENCE_SEC)

    fun setSilenceSec(context: Context, sec: Int) {
        prefs(context).edit().putInt(KEY_SILENCE_SEC, sec).apply()
    }

    /** Seconds without any speech after which the dictation ends; 0 = never. */
    fun startTimeoutSec(context: Context): Int = prefs(context).getInt(KEY_START_TIMEOUT_SEC, DEFAULT_START_TIMEOUT_SEC)

    fun setStartTimeoutSec(context: Context, sec: Int) {
        prefs(context).edit().putInt(KEY_START_TIMEOUT_SEC, sec).apply()
    }

    const val DEFAULT_SILENCE_SEC = 3
    const val DEFAULT_START_TIMEOUT_SEC = 7
    val SILENCE_CHOICES = listOf(1, 2, 3, 4, 5, 8, 0)
    val START_TIMEOUT_CHOICES = listOf(3, 5, 7, 10, 15, 0)

    /** What the keyboard measured in its last dictation, as text for the test screen; empty if none yet. */
    fun lastSession(context: Context): String = prefs(context).getString(KEY_LAST_SESSION, "").orEmpty()

    fun setLastSession(context: Context, text: String) {
        prefs(context).edit().putString(KEY_LAST_SESSION, text).apply()
    }
}
