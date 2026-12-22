package uz.yangialifbo.keyboard.voice

import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/**
 * Debug only: fetches the Uzbek tinyasr model and the Silero VAD from the tinyasr repository
 * (github.com/dkaraush/tinyasr, `models/`) into `filesDir/voice/`, gunzips them (tinyasr reads
 * plain .tzf / .onnx) and logs SHA-256 of both the download and the unpacked file. Later this
 * moves to our own Cloudflare bucket.
 */
object ModelDownloader {
    const val TAG = "YangiVoice"
    const val BASE = "https://raw.githubusercontent.com/dkaraush/tinyasr/main/models/"
    const val MODEL_GZ = "uz.tzf.gz"
    const val VAD_GZ = "silero_vad.onnx.gz"
    const val MODEL = "uz.tzf"
    const val VAD = "silero_vad.onnx"

    fun voiceDir(filesDir: File) = File(filesDir, "voice").apply { mkdirs() }
    fun modelFile(filesDir: File) = File(voiceDir(filesDir), MODEL)
    fun vadFile(filesDir: File) = File(voiceDir(filesDir), VAD)
    fun isReady(filesDir: File) = modelFile(filesDir).length() > 0 && vadFile(filesDir).length() > 0

    /** [progress] gets (stepName, bytesDone, bytesTotal). Blocking: call off the main thread. */
    fun download(filesDir: File, progress: (String, Long, Long) -> Unit) {
        val dir = voiceDir(filesDir)
        fetch(MODEL_GZ, File(dir, MODEL), progress)
        fetch(VAD_GZ, File(dir, VAD), progress)
    }

    private fun fetch(name: String, target: File, progress: (String, Long, Long) -> Unit) {
        val gz = File(target.parentFile, "$name.part")
        val conn = URL(BASE + name).openConnection() as HttpURLConnection
        conn.connectTimeout = 20_000
        conn.readTimeout = 30_000
        try {
            check(conn.responseCode == 200) { "HTTP ${conn.responseCode} for $name" }
            val total = conn.contentLengthLong
            val sha = MessageDigest.getInstance("SHA-256")
            var done = 0L
            var lastReport = 0L
            conn.inputStream.use { input ->
                FileOutputStream(gz).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        sha.update(buf, 0, n)
                        done += n
                        if (done - lastReport > 256 * 1024) { lastReport = done; progress(name, done, total) }
                    }
                }
            }
            progress(name, done, total)
            Log.i(TAG, "downloaded $name: $done bytes, sha256=${hex(sha.digest())}")
            val sha2 = MessageDigest.getInstance("SHA-256")
            val tmp = File(target.parentFile, "${target.name}.part")
            GZIPInputStream(gz.inputStream().buffered(64 * 1024)).use { input ->
                FileOutputStream(tmp).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        sha2.update(buf, 0, n)
                    }
                }
            }
            check(tmp.renameTo(target)) { "cannot move ${tmp.name}" }
            Log.i(TAG, "unpacked ${target.name}: ${target.length()} bytes, sha256=${hex(sha2.digest())}")
        } finally {
            conn.disconnect()
            gz.delete()
        }
    }

    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
}
