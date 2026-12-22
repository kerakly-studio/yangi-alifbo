package uz.yangialifbo.keyboard.voice

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.inputmethod.InputConnection
import androidx.core.content.ContextCompat
import uz.yangialifbo.keyboard.BuildConfig
import uz.yangialifbo.keyboard.ime.VariantHost
import uz.yangialifbo.keyboard.ime.VariantTool
import java.io.File
import java.util.concurrent.Executors

/**
 * Dictation from the keyboard's microphone key. One tap starts listening; the words
 * appear in the field while they are spoken, as composing (underlined) text that the recognizer
 * may still correct. A sentence the model closes (it ends at a pause) is frozen and the next one
 * starts as new composing text after it, so dictation goes on until the key is tapped again (the
 * last part is frozen and listening stops) or 60 s are over. It also stops by itself after a silence
 * following speech, or when nobody speaks ([SilenceWatch], both limits on the "Ovoz sinovi" screen).
 * Typing, moving the caret, a layout or panel switch, a switch to another field or hiding the keyboard
 * freeze what is there and stop listening: nothing is lost. Backspace only does that and deletes nothing.
 * With the streaming switch off, nothing is shown until stop, then one full-context pass types it.
 *
 * The text goes straight to the editor's InputConnection ([DictationWriter]), not through the
 * keyboard's typing path: no automatic replacement, no suggestions, no learning for it.
 *
 * Threads: the main thread owns the state ([current]); one recorder thread per run reads the
 * microphone; every tinyasr call, the model load included, runs on [worker], the one background
 * thread. Chunks reach [worker] in order, so the audio heard while the model still loads is
 * recognized as soon as it is up.
 */
class VoiceDictation(private val host: VariantHost) : VariantTool {

    private val tag = "YangiVoice"
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "voice-kb-asr") }

    /** Worker thread only. */
    private var recognizer: VoiceRecognizer? = null
    private var bigCores = 1
    private var loadedThreads = 1
    @Volatile private var modelLoaded = false

    /** The run in progress (listening or finishing); main thread only. */
    private var current: Run? = null

    private val unloadTask = Runnable {
        worker.execute {
            recognizer?.close()
            recognizer = null
            modelLoaded = false
            Log.i(tag, "model unloaded (idle)")
        }
    }

    private inner class Run(val streaming: Boolean, val langs: String) {
        val startedAt = SystemClock.elapsedRealtime()
        /** Main thread: the editor connection the text goes to, and the writer on it (streaming only). */
        var ic: InputConnection? = null
        var writer: DictationWriter? = null
        val stats = DictationStats()
        /** Main thread: the end (s of audio) of the last word shown, for the latency measure. */
        var shownEnd = 0.0
        /** When the recorder had read how many samples: (samples, elapsedRealtime ms), in order. */
        val capture = ArrayList<LongArray>()
        @Volatile var capturedSamples = 0L
        @Volatile var pushedSamples = 0L
        var settings = ""
        @Volatile var stopRequested = false
        @Volatile var cancelled = false
        @Volatile var finishing = false
        /** Worker thread only. */
        var stream: VoiceRecognizer.Stream? = null
        var buffer = ShortArray(RATE * 10)
        var buffered = 0
        var failure: String? = null
        @Volatile var audioNanos = 0L
        @Volatile var asrNanos = 0L
        /** Worker thread: the closing pass after the audio ended (not part of the live RTF). */
        @Volatile var finishNanos = 0L
        /** Worker thread: end-of-turn watch (the model's own `eou` does not always come). */
        /** Recorder thread: stops the run after silence, or when nobody speaks. */
        var watch: SilenceWatch? = null
        var autoStopAsked = false
    }

    override fun onKey() {
        val run = current
        when {
            run == null -> start()
            run.finishing -> Unit
            else -> stop()
        }
    }

    override fun onInputFinished() {
        cancel()
    }

    /**
     * A key, a layout or panel switch: settle the composing text and stop listening, then the key does
     * its usual job. Streaming: what is on the screen is frozen as it is. Otherwise the pass over the
     * whole recording still types its text (it comes after the key, at the caret).
     */
    override fun onTyping() {
        val run = current ?: return
        if (run.streaming) cancel() else if (!run.finishing) stop()
    }

    /** Backspace only stops and settles the text; it deletes nothing. */
    override fun onBackspace(): Boolean {
        if (current == null) return false
        onTyping()
        return true
    }

    override fun onDestroy() {
        cancel()
        main.removeCallbacks(unloadTask)
        worker.execute { recognizer?.close(); recognizer = null }
        worker.shutdown()
    }

    // ---- start / stop ---------------------------------------------------------------------

    private fun start() {
        val context = host.context
        val files = context.filesDir
        val micOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val modelOk = NativeTinyAsr.available && VoiceModelStore.isReady(files)
        if (!micOk || !modelOk) {
            // Only an activity can ask for a permission or show the download: open the voice settings.
            openSettings()
            return
        }
        val langs = host.voiceLanguage()
        if (langs == null) { openSettings(); return }
        val run = Run(streaming = VoiceSettings.streaming(context), langs = langs)
        if (run.streaming) {
            val ic = host.inputConnection
            if (ic == null) { host.setBanner("Maydon yo'q"); main.postDelayed({ if (current == null) host.setBanner(null) }, 2000); return }
            run.ic = ic
            run.writer = DictationWriter(object : DictationField {
                override fun charBeforeCaret(): Char? = ic.getTextBeforeCursor(1, 0)?.lastOrNull()
                override fun setComposing(text: String) {
                    ic.beginBatchEdit()
                    ic.setComposingText(text, 1)
                    ic.endBatchEdit()
                }
                override fun finishComposing() { ic.finishComposingText() }
            })
        }
        current = run
        main.removeCallbacks(unloadTask)
        run.watch = SilenceWatch(
            VoiceSettings.silenceSec(context) * 1000L,
            VoiceSettings.startTimeoutSec(context) * 1000L,
        )
        host.setActive(true)
        host.setLevel(0f)
        host.setBanner(if (modelLoaded) LISTENING else LOADING)
        // adb: a file `voice/mic.wav` (16 kHz mono) is played in real time instead of the microphone
        // (the emulator has none); remove it to use the real one. Debug builds only: a release build always listens.
        val wav = if (!BuildConfig.DEBUG) null else File(files, "voice/mic.wav").takeIf { it.exists() }?.let { WavReader.read(it) }
        val rec = try {
            if (wav == null) createRecorder() else null
        } catch (e: Throwable) {
            Log.e(tag, "microphone failed", e)
            fail(run, "Mikrofon ochilmadi")
            return
        }
        worker.execute { prepare(run) }
        Thread({ record(run, rec, wav) }, "voice-kb-mic").start()
    }

    /** Ends the audio and types what was heard. */
    private fun stop() {
        val run = current ?: return
        run.stopRequested = true
        run.finishing = true
        host.setLevel(0f)
        host.setBanner(if (run.streaming) FINISHING else RECOGNIZING)
    }

    /** Throws the run away: nothing is typed. */
    private fun cancel() {
        val run = current ?: return
        current = null
        run.cancelled = true
        run.stopRequested = true
        // What is on the screen stays: the underline goes, the words remain.
        if (run.writer?.isOpen == true) {
            run.writer?.freeze()
            host.textChangedByTool()
        }
        report(run)
        host.setActive(false)
        host.setLevel(null)
        host.setBanner(null)
        scheduleUnload()
    }

    private fun fail(run: Run, message: String) {
        if (current !== run) return
        current = null
        run.cancelled = true
        run.stopRequested = true
        if (run.writer?.isOpen == true) {
            run.writer?.freeze()
            host.textChangedByTool()
        }
        host.setActive(false)
        host.setLevel(null)
        host.setBanner(message)
        main.postDelayed({ if (current == null) host.setBanner(null) }, 2500)
        scheduleUnload()
    }

    private fun scheduleUnload() {
        main.removeCallbacks(unloadTask)
        main.postDelayed(unloadTask, UNLOAD_AFTER_MS)
    }

    private fun openSettings() {
        val context = host.context
        try {
            context.startActivity(Intent(context, VoiceSettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Throwable) {
            Log.e(tag, "cannot open the voice settings", e)
        }
    }

    @SuppressLint("MissingPermission")
    private fun createRecorder(): AudioRecord {
        val minBuf = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = AudioRecord(
            MediaRecorder.AudioSource.MIC, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
            maxOf(minBuf, RATE),
        )
        check(rec.state == AudioRecord.STATE_INITIALIZED) { "AudioRecord not initialized" }
        rec.startRecording()
        return rec
    }

    // ---- recorder thread ------------------------------------------------------------------

    private fun record(run: Run, rec: AudioRecord?, wav: WavReader.Wav?) {
        val startedAt = SystemClock.elapsedRealtime()
        try {
            while (!run.stopRequested) {
                if (SystemClock.elapsedRealtime() - startedAt >= MAX_MS) {
                    main.post { if (current === run && !run.finishing) stop() }
                    break
                }
                val chunk = ShortArray(RATE / 10) // 100 ms
                val n = if (rec != null) {
                    rec.read(chunk, 0, chunk.size)
                } else {
                    // The file, paced like a microphone; silence once it ends.
                    Thread.sleep(100)
                    val from = (SystemClock.elapsedRealtime() - startedAt).toInt() / 100 * chunk.size
                    val have = (wav!!.pcm.size - from).coerceIn(0, chunk.size)
                    if (have > 0) System.arraycopy(wav.pcm, from, chunk, 0, have)
                    chunk.size
                }
                if (n <= 0) continue
                val rms = SilenceWatch.rms(chunk, n)
                val level = SilenceWatch.level(rms)
                val verdict = run.watch?.feed(rms, n * 1000L / RATE) ?: SilenceWatch.Verdict.LISTEN
                main.post { if (current === run && !run.finishing) host.setLevel(level) }
                if (verdict != SilenceWatch.Verdict.LISTEN && !run.autoStopAsked) {
                    run.autoStopAsked = true
                    Log.i(tag, "auto stop: $verdict")
                    main.post { if (current === run && !run.finishing) stop() }
                }
                run.capturedSamples += n
                synchronized(run.capture) { run.capture.add(longArrayOf(run.capturedSamples, SystemClock.elapsedRealtime())) }
                worker.execute { push(run, chunk, n) }
            }
        } catch (e: Throwable) {
            Log.e(tag, "recording failed", e)
            run.failure = "Yozish xatosi"
        } finally {
            try { rec?.stop() } catch (_: Throwable) {}
            rec?.release()
        }
        // After the last chunk in the queue.
        worker.execute { complete(run) }
    }

    // ---- worker thread --------------------------------------------------------------------

    private fun prepare(run: Run) {
        if (run.cancelled) return
        try {
            val r = recognizer ?: load()
            r.langs = run.langs
            if (run.cancelled) return
            val context = host.context
            val auto = VoiceSettings.threads(context) == VoiceSettings.THREADS_AUTO
            val threads = if (auto) bigCores.coerceIn(1, 2) else VoiceSettings.threads(context)
            if (threads != loadedThreads) { r.setThreads(threads); loadedThreads = threads }
            val lowCpu = VoiceSettings.lowCpu(context)
            val beam = VoiceSettings.beam(context)
            run.settings = "oqim %d (%s, katta yadro %d), tejamkor %s, beam %s, model yuklash %d ms".format(
                threads, if (auto) "avto" else "qo'lda", bigCores, if (lowCpu) "yoq" else "yo'q",
                if (beam == VoiceSettings.BEAM_GREEDY) "1 (greedy)" else "4", r.loadMillis)
            if (run.streaming) {
                run.stream = r.openStream(
                    beam = beam,
                    lowCpu = lowCpu,
                    onUpdate = { u -> main.post { applyUpdate(run, u) } },
                ) { }
            }
            main.post { if (current === run && !run.finishing) host.setBanner(LISTENING) }
        } catch (e: Throwable) {
            Log.e(tag, "model load failed", e)
            run.failure = "Model yuklanmadi"
            main.post { fail(run, "Model yuklanmadi") }
        }
    }

    private fun load(): VoiceRecognizer {
        val files = host.context.filesDir
        val big = NativeTinyAsr.nativePinBigCores()
        bigCores = big
        val r = VoiceRecognizer(
            VoiceModelStore.file(files, VoiceModelConfig.MODEL), VoiceModelStore.file(files, VoiceModelConfig.VAD),
            threads = 1,
        )
        loadedThreads = 1
        recognizer = r
        modelLoaded = true
        Log.i(tag, "keyboard: model loaded in ${r.loadMillis} ms, bigCores=$big")
        return r
    }

    private fun push(run: Run, chunk: ShortArray, n: Int) {
        if (run.cancelled || run.failure != null) return
        val t = SystemClock.elapsedRealtimeNanos()
        try {
            run.audioNanos += n * 1_000_000_000L / RATE
            val stream = run.stream
            val backlogMs = (run.capturedSamples - run.pushedSamples) * 1000 / RATE
            if (backlogMs > run.stats.peakBacklogMs) run.stats.peakBacklogMs = backlogMs
            run.pushedSamples += n
            if (run.streaming) {
                // The model closes sentences itself (commit); listening goes on until the key is tapped again.
                stream?.push(chunk, n)
            } else {
                if (run.buffered + n > run.buffer.size) run.buffer = run.buffer.copyOf(run.buffer.size * 2)
                System.arraycopy(chunk, 0, run.buffer, run.buffered, n)
                run.buffered += n
            }
        } catch (e: Throwable) {
            Log.e(tag, "push failed", e)
            run.failure = "Tanish xatosi"
        }
        run.asrNanos += SystemClock.elapsedRealtimeNanos() - t
    }

    private fun complete(run: Run) {
        var text: String? = null
        try {
            if (!run.cancelled && run.failure == null) {
                val t = SystemClock.elapsedRealtimeNanos()
                text = if (run.streaming) {
                    run.stream?.finish()
                } else {
                    recognizer?.transcribe(run.buffer.copyOf(run.buffered))
                }
                run.finishNanos = SystemClock.elapsedRealtimeNanos() - t
            }
        } catch (e: Throwable) {
            Log.e(tag, "finish failed", e)
            run.failure = "Tanish xatosi"
        } finally {
            run.stream?.close()
            run.stream = null
        }
        val audio = run.audioNanos / 1e9
        // Non-streaming: everything is in the one pass after stop, so its time counts as the recognition time.
        val live = if (run.streaming) run.asrNanos else run.finishNanos
        if (audio > 0) Log.i(tag, "keyboard: audio %.1f s, asr %.1f s (+ closing pass %.1f s), RTF %.2f, streaming=%b, text=[%s]".format(
            java.util.Locale.US, audio, run.asrNanos / 1e9, run.finishNanos / 1e9, live / 1e9 / audio, run.streaming, text))
        val failure = run.failure
        main.post {
            if (current !== run) return@post
            if (failure != null) fail(run, failure) else finish(run, text)
        }
    }

    // ---- main thread ----------------------------------------------------------------------

    /** Words from the recognizer, on the main thread: composing text for the open ones, frozen for a closed sentence. */
    private fun applyUpdate(run: Run, u: VoiceRecognizer.Update) {
        val writer = run.writer ?: return
        if (current !== run) return
        // The editor was switched under us (onInputFinished normally comes first): do not write into another field.
        if (host.inputConnection !== run.ic) { cancel(); return }
        try {
            writer.update(u.committed, u.open)
        } catch (e: Throwable) {
            Log.e(tag, "writing to the field failed", e)
            fail(run, "Maydonga yozilmadi")
            return
        }
        if (u.committed.isNotEmpty()) { run.stats.sentences++; host.textChangedByTool() }
        // Latency: the word's audio ended at [end] s; it is on the screen now.
        val end = (u.open?.lastOrNull() ?: u.committed.lastOrNull())?.end ?: 0.0
        if (end > run.shownEnd + 0.001) {
            run.shownEnd = end
            val need = (end * RATE).toLong()
            val heardAt = synchronized(run.capture) { run.capture.firstOrNull { it[0] >= need }?.get(1) }
            if (heardAt != null) run.stats.addLatency(SystemClock.elapsedRealtime() - heardAt)
        }
    }

    /** Logs the session's numbers and keeps them for the "Ovoz sinovi" screen. */
    private fun report(run: Run) {
        if (!run.streaming || run.stats.audioSeconds <= 0 && run.audioNanos <= 0) return
        run.stats.audioSeconds = run.audioNanos / 1e9
        run.stats.asrSeconds = run.asrNanos / 1e9
        run.stats.finishSeconds = run.finishNanos / 1e9
        val summary = run.stats.summary(run.settings)
        Log.i(tag, "keyboard session:\n$summary")
        VoiceSettings.setLastSession(host.context, "%s\n%s".format(
            java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date()), summary))
    }

    private fun finish(run: Run, text: String?) {
        current = null
        host.setActive(false)
        host.setLevel(null)
        host.setBanner(null)
        host.vibrate()
        scheduleUnload()
        if (run.streaming) {
            // The last part: whatever is still composing becomes ordinary text.
            if (run.writer?.isOpen == true) { run.writer?.freeze(); host.textChangedByTool() }
            report(run)
            return
        }
        val heard = text?.trim().orEmpty()
        if (heard.isEmpty()) return
        // A letter right before the caret: the dictated words start a new word.
        val before = host.inputConnection?.getTextBeforeCursor(1, 0)?.toString().orEmpty()
        val space = before.isNotEmpty() && before.last().isLetterOrDigit()
        host.insertPlainText(if (space) " $heard" else heard)
    }

    private companion object {
        const val RATE = 16_000
        const val MAX_MS = 60_000L
        const val UNLOAD_AFTER_MS = 2 * 60_000L
        const val LISTENING = "Tinglayapman..."
        const val LOADING = "Tayyorlanmoqda..."
        const val FINISHING = "Yakunlanmoqda..."
        const val RECOGNIZING = "Tanilmoqda..."
    }
}
