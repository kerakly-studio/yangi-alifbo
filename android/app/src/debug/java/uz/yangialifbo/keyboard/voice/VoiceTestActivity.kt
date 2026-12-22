package uz.yangialifbo.keyboard.voice

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Debug
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.io.File
import java.util.concurrent.Executors

/**
 * "Ovoz sinovi": debug-only screen for the tinyasr proof of concept. Lives in the debug source
 * set, so release builds contain neither this class, the RECORD_AUDIO permission nor the .so.
 */
class VoiceTestActivity : AppCompatActivity() {

    private val tag = ModelDownloader.TAG
    private val ui = Handler(Looper.getMainLooper())
    /** tinyasr is not thread-safe: every call goes through this one thread. */
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "voice-asr") }

    private lateinit var status: TextView
    private lateinit var stats: TextView
    private lateinit var output: TextView
    private lateinit var progress: ProgressBar
    private lateinit var download: Button
    private lateinit var hold: Button
    private lateinit var wavButton: Button
    /** What the keyboard measured in its last dictation (written by [VoiceDictation]). */
    private lateinit var lastSession: TextView
    private val sessionListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "last_session") ui.post { showLastSession() }
    }

    private var recognizer: VoiceRecognizer? = null
    private var recording = false
    private var audio: AudioRecord? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Ovoz sinovi"
        val pad = (16 * resources.displayMetrics.density).toInt()
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad) }
        fun text(size: Float, mono: Boolean = false) = TextView(this).apply {
            textSize = size; if (mono) typeface = Typeface.MONOSPACE; setTextIsSelectable(true)
        }
        status = text(14f)
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; visibility = View.GONE }
        download = Button(this).apply { text = "Modelni yuklab olish"; setOnClickListener { startDownload() } }
        wavButton = Button(this).apply { text = "WAV fayldan tanish"; setOnClickListener { runWavs() } }
        hold = Button(this).apply {
            text = "Bosib turib gapiring"
            @SuppressLint("ClickableViewAccessibility")
            setOnTouchListener { v, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { v.isPressed = true; startRecording(); true }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { v.isPressed = false; stopRecording(); true }
                    else -> true
                }
            }
        }
        val streamingSwitch = android.widget.Switch(this).apply {
            text = "Klaviaturada streaming (gapirganda matn maydonda paydo bo'ladi)"
            isChecked = VoiceSettings.streaming(this@VoiceTestActivity)
            setOnCheckedChangeListener { _, on -> VoiceSettings.setStreaming(this@VoiceTestActivity, on) }
        }
        // Tuning for a phone that cannot keep up (streaming RTF > 1, latency growing): read by the keyboard at each start.
        fun choice(label: String, items: List<String>, selected: Int, onPick: (Int) -> Unit) = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(TextView(this@VoiceTestActivity).apply { text = label; textSize = 14f }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(android.widget.Spinner(this@VoiceTestActivity).apply {
                adapter = android.widget.ArrayAdapter(this@VoiceTestActivity, android.R.layout.simple_spinner_dropdown_item, items)
                setSelection(selected)
                onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                    override fun onItemSelected(p: android.widget.AdapterView<*>?, v: View?, pos: Int, id: Long) = onPick(pos)
                    override fun onNothingSelected(p: android.widget.AdapterView<*>?) = Unit
                }
            })
        }
        val threadChoices = listOf("avto (katta yadrolar, ko'pi bilan 2)", "1", "2", "3", "4")
        val threadsRow = choice("Oqimlar soni", threadChoices, VoiceSettings.threads(this).coerceIn(0, 4)) {
            VoiceSettings.setThreads(this, it)
        }
        val lowCpuSwitch = android.widget.Switch(this).apply {
            text = "Tejamkor rejim: qayta dekod 2x siyrak, oraliqda greedy"
            isChecked = VoiceSettings.lowCpu(this@VoiceTestActivity)
            setOnCheckedChangeListener { _, on -> VoiceSettings.setLowCpu(this@VoiceTestActivity, on) }
        }
        val beamRow = choice("Gap yopuvchi dekod (beam)", listOf("4 (standart)", "1 (greedy, tezroq)"),
            if (VoiceSettings.beam(this) == VoiceSettings.BEAM_GREEDY) 1 else 0) {
            VoiceSettings.setBeam(this, if (it == 1) VoiceSettings.BEAM_GREEDY else VoiceSettings.BEAM_DEFAULT)
        }
        // Auto stop of the keyboard's dictation (read at each start).
        fun secs(sec: Int) = if (sec == 0) "o'chiq" else "$sec soniya"
        val silenceRow = choice("Gapdan keyin jimlik (to'xtash)", VoiceSettings.SILENCE_CHOICES.map(::secs),
            VoiceSettings.SILENCE_CHOICES.indexOf(VoiceSettings.silenceSec(this)).coerceAtLeast(0)) {
            VoiceSettings.setSilenceSec(this, VoiceSettings.SILENCE_CHOICES[it])
        }
        val startRow = choice("Gapirilmasa (to'xtash)", VoiceSettings.START_TIMEOUT_CHOICES.map(::secs),
            VoiceSettings.START_TIMEOUT_CHOICES.indexOf(VoiceSettings.startTimeoutSec(this)).coerceAtLeast(0)) {
            VoiceSettings.setStartTimeoutSec(this, VoiceSettings.START_TIMEOUT_CHOICES[it])
        }
        lastSession = text(12f, mono = true)
        // A plain field to try the keyboard's microphone key in (select this keyboard first).
        val field = android.widget.EditText(this).apply {
            hint = "Klaviatura sinovi: shu yerga bosing, 🎤 ni bosing"
            minLines = 2
            contentDescription = "keyboard_test_field"
        }
        output = text(20f)
        stats = text(12f, mono = true)
        listOf(status, progress, download, wavButton, hold, streamingSwitch, silenceRow, startRow, threadsRow, lowCpuSwitch, beamRow, field, lastSession, output, stats).forEach { column.addView(it) }
        val scroll = ScrollView(this).apply { addView(column) }
        // Targeting SDK 35+ draws edge to edge: keep the content out from under the system bars.
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val bars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            v.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }
        setContentView(scroll)

        refreshStatus()
        // Opened by the keyboard's microphone key: ask for what is missing.
        when (intent.getStringExtra(EXTRA_NEED)) {
            NEED_MIC -> {
                output.text = "Klaviaturadagi mikrofon uchun ruxsat kerak."
                if (!micGranted()) ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1)
            }
            NEED_MODEL -> output.text = if (NativeTinyAsr.available) {
                "Klaviaturadagi mikrofon uchun model kerak: «Modelni yuklab olish» ni bosing."
            } else {
                "libyangivoice yo'q: tools/voice/build_tinyasr_android.sh ni ishga tushiring."
            }
        }
        if (intent.getBooleanExtra("autorun", false)) {
            // For adb: `am start -n ... --ez autorun true` downloads (if needed), then runs the WAVs.
            if (ModelDownloader.isReady(filesDir)) runWavs() else startDownload(thenWavs = true)
        }
    }

    private fun showLastSession() {
        val last = VoiceSettings.lastSession(this)
        lastSession.text = if (last.isEmpty()) "Klaviaturadagi oxirgi sessiya: hali yo'q" else "Klaviaturadagi oxirgi sessiya, $last"
    }

    override fun onResume() {
        super.onResume()
        showLastSession()
        VoiceSettings.prefs(this).registerOnSharedPreferenceChangeListener(sessionListener)
    }

    override fun onPause() {
        VoiceSettings.prefs(this).unregisterOnSharedPreferenceChangeListener(sessionListener)
        super.onPause()
    }

    private fun refreshStatus() {
        val ready = ModelDownloader.isReady(filesDir)
        val mic = micGranted()
        status.text = buildString {
            append("ABI: ${Build.SUPPORTED_ABIS.first()}   libyangivoice: ${if (NativeTinyAsr.available) "bor" else "YO'Q (tools/voice/build_tinyasr_android.sh)"}\n")
            append("Model: ${if (ready) "tayyor (${ModelDownloader.modelFile(filesDir).length() / 1048576} MiB)" else "yuklanmagan"}   Mikrofon: ${if (mic) "ruxsat bor" else "ruxsat yo'q"}")
        }
        download.isEnabled = !ready
        wavButton.isEnabled = ready && NativeTinyAsr.available
        hold.isEnabled = ready && NativeTinyAsr.available
    }

    private fun micGranted() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun startDownload(thenWavs: Boolean = false) {
        download.isEnabled = false
        progress.visibility = View.VISIBLE
        worker.execute {
            try {
                ModelDownloader.download(filesDir) { name, done, total ->
                    ui.post {
                        progress.progress = if (total > 0) (done * 100 / total).toInt() else 0
                        status.text = "Yuklanmoqda $name: ${done / 1048576} / ${total / 1048576} MiB"
                    }
                }
                ui.post { progress.visibility = View.GONE; refreshStatus(); output.text = "Model yuklandi (SHA-256 logda: tag $tag)" }
                if (thenWavs) ui.post { runWavs() }
            } catch (e: Exception) {
                Log.e(tag, "download failed", e)
                ui.post { progress.visibility = View.GONE; refreshStatus(); output.text = "Yuklash xatosi: ${e.message}" }
            }
        }
    }

    /** Loads the model on the worker thread, once. Returns null (and shows why) on failure. */
    private fun recognizerOrNull(): VoiceRecognizer? {
        recognizer?.let { return it }
        return try {
            val pssBefore = Debug.getPss()
            val big = NativeTinyAsr.nativePinBigCores()
            // adb: --ei threads N (default 1) and --es langs CODE (default uz-Latn; "" = all of the model's).
            val threads = intent.getIntExtra("threads", 1)
            val langs = (intent.getStringExtra("langs") ?: "uz-Latn").ifEmpty { null }
            val r = VoiceRecognizer(
                ModelDownloader.modelFile(filesDir), ModelDownloader.vadFile(filesDir),
                langs = langs, threads = threads,
            )
            recognizer = r
            val pss = Debug.getPss()
            Log.i(tag, "model loaded in ${r.loadMillis} ms, langs=[${r.modelLangs}], bigCores=$big, threads=$threads, use=$langs, pss ${pssBefore / 1024} -> ${pss / 1024} MiB")
            ui.post { addStats("model yuklandi: ${r.loadMillis} ms | tillar: ${r.modelLangs} | katta yadro: $big | oqim: $threads | til: $langs | PSS ${pssBefore / 1024}->${pss / 1024} MiB") }
            r
        } catch (e: Throwable) {
            Log.e(tag, "load failed", e)
            ui.post { output.text = "Model yuklanmadi: ${e.message}" }
            null
        }
    }

    private fun addStats(line: String) { stats.append(line + "\n") }

    // ---- microphone --------------------------------------------------------------------------

    private fun startRecording() {
        if (!micGranted()) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1)
            return
        }
        if (recording) return
        recording = true
        output.text = ""
        val rate = 16_000
        val minBuf = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        @SuppressLint("MissingPermission")
        val rec = AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, rate))
        audio = rec
        rec.startRecording()
        val startedAt = SystemClock.elapsedRealtime()
        worker.execute {
            val r = recognizerOrNull()
            if (r == null) { recording = false; rec.release(); return@execute }
            r.pinToBigCores()
            var samples = 0L
            var cpuNanos = 0L
            val buf = ShortArray(rate / 10) // 100 ms
            r.openStream { partial -> ui.post { output.text = partial } }.use { stream ->
                while (recording) {
                    val n = rec.read(buf, 0, buf.size)
                    if (n <= 0) continue
                    val t = SystemClock.elapsedRealtimeNanos()
                    stream.push(buf, n)
                    cpuNanos += SystemClock.elapsedRealtimeNanos() - t
                    samples += n
                }
                val t = SystemClock.elapsedRealtimeNanos()
                val finalText = stream.finish()
                cpuNanos += SystemClock.elapsedRealtimeNanos() - t
                rec.stop(); rec.release()
                val dur = samples / rate.toDouble()
                val wall = (SystemClock.elapsedRealtime() - startedAt) / 1000.0
                ui.post {
                    output.text = finalText
                    addStats("mikrofon: audio %.2f s, tanish %.2f s, RTF %.3f, PSS %d MiB".format(dur, cpuNanos / 1e9, if (dur > 0) cpuNanos / 1e9 / dur else 0.0, Debug.getPss() / 1024) + " (devor %.1f s)".format(wall))
                }
            }
        }
    }

    private fun stopRecording() { recording = false }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refreshStatus()
    }

    // ---- WAV samples -------------------------------------------------------------------------

    /**
     * Reads the .wav files in `voice/samples/` and `manifest.tsv` (id TAB expected text) from the app's
     * files dir (adb-pushable, see tools/voice/README.md), recognizes each in both modes and
     * writes `voice/results.tsv` beside them.
     */
    private fun runWavs() {
        val dir = File(filesDir, "voice/samples")
        val manifest = File(dir, "manifest.tsv")
        if (!manifest.exists()) { output.text = "Namunalar yo'q: ${manifest.path}"; return }
        wavButton.isEnabled = false
        output.text = "WAV fayllar tanilmoqda..."
        worker.execute {
          try {
            val r = recognizerOrNull()
            if (r == null) { ui.post { wavButton.isEnabled = true }; return@execute }
            r.pinToBigCores()
            val rows = StringBuilder("id\tdur_s\tfile_ms\tfile_rtf\tfile_wer\tstream_ms\tstream_rtf\tstream_wer\texpected\tfile_text\tstream_text\n")
            var refWords = 0; var fileErr = 0; var streamErr = 0
            var durSum = 0.0; var fileMs = 0.0; var streamMs = 0.0; var fileRtfSum = 0.0; var streamRtfSum = 0.0; var count = 0
            val summary = StringBuilder()
            for (line in manifest.readLines().filter { it.isNotBlank() }) {
                val (id, expected) = line.split('\t', limit = 2)
                val wav = WavReader.read(File(dir, "$id.wav"))
                check(wav.sampleRate == 16_000) { "$id: ${wav.sampleRate} Hz" }
                val pcm = VoiceRecognizer.toFloat(wav.pcm, wav.pcm.size)
                val dur = wav.seconds

                var t = SystemClock.elapsedRealtimeNanos()
                val fileText = r.transcribe(pcm)
                val fms = (SystemClock.elapsedRealtimeNanos() - t) / 1e6

                t = SystemClock.elapsedRealtimeNanos()
                val streamText = r.openStream { }.use { s ->
                    var off = 0
                    while (off < wav.pcm.size) {
                        val n = minOf(1600, wav.pcm.size - off) // 100 ms
                        s.push(wav.pcm.copyOfRange(off, off + n), n); off += n
                    }
                    s.finish()
                }
                val sms = (SystemClock.elapsedRealtimeNanos() - t) / 1e6

                val ref = Wer.words(expected)
                val fe = Wer.distance(ref, Wer.words(fileText))
                val se = Wer.distance(ref, Wer.words(streamText))
                refWords += ref.size; fileErr += fe; streamErr += se
                durSum += dur; fileMs += fms; streamMs += sms
                fileRtfSum += fms / 1000 / dur; streamRtfSum += sms / 1000 / dur; count++
                rows.append("%s\t%.2f\t%.0f\t%.3f\t%.3f\t%.0f\t%.3f\t%.3f\t%s\t%s\t%s\n".format(
                    id, dur, fms, fms / 1000 / dur, fe.toDouble() / ref.size, sms, sms / 1000 / dur, se.toDouble() / ref.size, expected, fileText, streamText))
                Log.i(tag, "WAV $id dur=%.2f file=%.0fms WER=%d/%d stream=%.0fms WER=%d/%d | %s | %s".format(dur, fms, fe, ref.size, sms, se, ref.size, expected, fileText))
                summary.append("$id: ${fileText}\n")
                ui.post { output.text = summary.toString() }
            }
            val total = "UMUMIY n=%d, audio %.1f s | file: WER %.2f%% (%d/%d), o'rtacha RTF %.3f, jami %.1f s | stream: WER %.2f%% (%d/%d), o'rtacha RTF %.3f | PSS %d MiB".format(
                count, durSum, 100.0 * fileErr / refWords, fileErr, refWords, fileRtfSum / count, fileMs / 1000,
                100.0 * streamErr / refWords, streamErr, refWords, streamRtfSum / count, Debug.getPss() / 1024)
            rows.append("# ").append(total).append('\n')
            File(dir.parentFile, "results.tsv").writeText(rows.toString())
            Log.i(tag, total)
            ui.post { output.text = summary.toString(); addStats(total); wavButton.isEnabled = true }
          } catch (e: Throwable) {
            Log.e(tag, "WAV run failed", e)
            ui.post { output.text = "WAV xatosi: ${e.message}"; wavButton.isEnabled = true }
          }
        }
    }

    companion object {
        /** What the keyboard's microphone key found missing (an intent extra). */
        const val EXTRA_NEED = "need"
        const val NEED_MIC = "mic"
        const val NEED_MODEL = "model"
    }

    override fun onDestroy() {
        recording = false
        worker.execute { recognizer?.close(); recognizer = null }
        worker.shutdown()
        super.onDestroy()
    }
}
