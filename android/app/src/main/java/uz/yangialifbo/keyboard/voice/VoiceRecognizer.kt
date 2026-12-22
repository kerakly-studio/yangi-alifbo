package uz.yangialifbo.keyboard.voice

import android.os.SystemClock
import org.json.JSONArray
import java.io.Closeable
import java.io.File

/**
 * Offline speech recognition with tinyasr (GPL-3.0-or-later; debug builds only for now).
 *
 * Model files are read from disk (the app's `filesDir/voice/`), never from the APK.
 * Audio is 16 kHz, mono; [ShortArray] means signed 16-bit PCM, [FloatArray] means [-1, 1].
 *
 * Not thread-safe: call everything from one thread (tinyasr's rule). That thread is also the
 * one [pinToBigCores] should be called on.
 */
class VoiceRecognizer(
    modelFile: File,
    vadFile: File,
    /** Language codes to recognize in, comma separated; null = all the model's. Changed between runs. */
    var langs: String? = null,
    threads: Int = 1,
) : Closeable {

    private var models: Long
    val loadMillis: Long
    /** The language codes the model file names, e.g. "uz_latin,uz_cyrillic". */
    val modelLangs: String

    init {
        check(NativeTinyAsr.available) { "libyangivoice.so is not in this build (run tools/voice/build_tinyasr_android.sh)" }
        val t0 = SystemClock.elapsedRealtime()
        models = NativeTinyAsr.nativeLoad(modelFile.absolutePath, vadFile.absolutePath)
        loadMillis = SystemClock.elapsedRealtime() - t0
        if (threads > 1) NativeTinyAsr.nativeSetThreads(models, threads)
        modelLangs = NativeTinyAsr.nativeLangs(models)
    }

    /** Whole recording at once (full-context pass, the more accurate one). Returns the text. */
    fun transcribe(pcm: FloatArray, beam: Int = 0): String {
        val f = NativeTinyAsr.nativeFileNew(models, langs, beam)
        try {
            val chunk = 16_000
            var off = 0
            val parts = ArrayList<Word>()
            val tmp = FloatArray(chunk)
            while (off < pcm.size) {
                val n = minOf(chunk, pcm.size - off)
                System.arraycopy(pcm, off, tmp, 0, n)
                NativeTinyAsr.nativeFilePush(f, tmp, n)
                off += n
                drain(f, parts)
            }
            NativeTinyAsr.nativeFileFinish(f)
            drain(f, parts)
            return join(parts)
        } finally {
            NativeTinyAsr.nativeFileFree(f)
        }
    }

    fun transcribe(pcm: ShortArray, beam: Int = 0): String = transcribe(toFloat(pcm, pcm.size), beam)

    private fun drain(f: Long, out: MutableList<Word>) {
        while (true) {
            val json = NativeTinyAsr.nativeFileNext(f) ?: break
            out += parseWords(JSONArray(json))
        }
    }

    /**
     * Live recognition: push audio as it arrives, get [onPartial] with the text so far.
     * [onUpdate], when given, gets every change as words: what was just committed (final) and what is
     * still open (it replaces the previous open words); it also runs for the last words at [Stream.finish].
     */
    fun openStream(
        beam: Int = 0,
        lowCpu: Boolean = false,
        onEndOfTurn: () -> Unit = {},
        onUpdate: ((Update) -> Unit)? = null,
        onPartial: (String) -> Unit,
    ): Stream = Stream(NativeTinyAsr.nativeSessionNew(models, langs, beam, lowCpu), onPartial, onEndOfTurn, onUpdate)

    /** What one push (or the finish) of a [Stream] changed. */
    class Update(
        /** Words that became final in this call, in order (a sentence the model closed). */
        val committed: List<Word>,
        /** The words still open after it; they replace the open words of the previous update. Null: unchanged. */
        val open: List<Word>?,
        /** The model's end-of-turn head said the sentence ends at this pause. */
        val endOfTurn: Boolean,
    )

    inner class Stream internal constructor(
        private var session: Long,
        private val onPartial: (String) -> Unit,
        private val onEndOfTurn: () -> Unit,
        private val onUpdate: ((Update) -> Unit)?,
    ) : Closeable {
        private val committed = ArrayList<Word>()
        private var lastOpen: List<Word> = emptyList()
        private var scratch = FloatArray(0)
        /** The final text of everything pushed so far plus the still-open words. */
        var text: String = ""
            private set

        /** [n] samples of signed 16-bit PCM. */
        fun push(pcm: ShortArray, n: Int = pcm.size) {
            if (scratch.size < n) scratch = FloatArray(n)
            for (i in 0 until n) scratch[i] = pcm[i] / 32768f
            handle(NativeTinyAsr.nativeSessionPush(session, scratch, n), emit = true)
        }

        /** Ends the audio; returns the final text. */
        fun finish(): String {
            handle(NativeTinyAsr.nativeSessionFinish(session), emit = false)
            text = join(committed)
            return text
        }

        private fun handle(json: String?, emit: Boolean) {
            if (json == null) return
            var open: List<Word>? = null
            var endOfTurn = false
            val fresh = ArrayList<Word>()
            val events = JSONArray(json)
            for (i in 0 until events.length()) {
                val e = events.getJSONObject(i)
                when (e.getString("type")) {
                    "commit" -> { val w = parseWords(e.getJSONArray("words")); committed += w; fresh += w }
                    "replace" -> { committed.clear(); committed += parseWords(e.getJSONArray("words")) }
                    "partial" -> open = parseWords(e.getJSONArray("open")) + parseWords(e.getJSONArray("tail"))
                    // The sentence ended at a pause (the model's end-of-turn head is surer than 0.5).
                    "eou" -> if (e.optDouble("p", 0.0) > 0.5) endOfTurn = true
                }
            }
            // No partial event: the open words did not change, unless a commit took them.
            val now = open ?: if (fresh.isEmpty()) lastOpen else emptyList()
            lastOpen = now
            text = join(committed + now)
            if (fresh.isNotEmpty() || open != null || endOfTurn) onUpdate?.invoke(Update(fresh, open, endOfTurn))
            if (emit) {
                onPartial(text)
                if (endOfTurn) onEndOfTurn()
            }
        }

        override fun close() {
            if (session != 0L) NativeTinyAsr.nativeSessionFree(session)
            session = 0
        }
    }

    /** Threads for the next passes; call while no stream or file of these models is running. */
    fun setThreads(threads: Int) {
        if (models != 0L) NativeTinyAsr.nativeSetThreads(models, threads.coerceAtLeast(1))
    }

    /** Pins the calling thread to the phone's big cores; returns how many (0 = unknown). */
    fun pinToBigCores(): Int = NativeTinyAsr.nativePinBigCores()

    override fun close() {
        if (models != 0L) NativeTinyAsr.nativeFree(models)
        models = 0
    }

    /** [end] is the second of the audio (counted from the stream's start) the word ends at; 0 if unknown. */
    class Word(val text: String, val join: Boolean, val end: Double = 0.0)

    companion object {
        fun parseWords(a: JSONArray): List<Word> =
            (0 until a.length()).map { val w = a.getJSONObject(it); Word(w.getString("text"), w.optBoolean("join"), w.optDouble("end", 0.0)) }

        /** Words are separated by a space unless the word is marked `join` (no space before it). */
        fun join(words: List<Word>): String {
            val sb = StringBuilder()
            for (w in words) {
                if (sb.isNotEmpty() && !w.join) sb.append(' ')
                sb.append(w.text)
            }
            return sb.toString().replace(" \n", "\n").replace("\n ", "\n")
        }

        fun toFloat(pcm: ShortArray, n: Int): FloatArray = FloatArray(n) { pcm[it] / 32768f }
    }
}
