package uz.yangialifbo.keyboard.voice

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/** A download that finished but the bytes are not the expected ones (wrong size or SHA-256). */
class ModelVerificationException(message: String) : IOException(message)

/**
 * Downloads, verifies and stores the voice model in `filesDir/voice/`.
 * A file is only moved to its final name after its SHA-256 and size match [VoiceModelConfig];
 * on a mismatch the partial files are deleted and [ModelVerificationException] is thrown.
 * Blocking: call off the main thread (a worker).
 */
object VoiceModelStore {
    fun dir(filesDir: File) = File(filesDir, "voice")
    fun file(filesDir: File, part: VoiceModelConfig.Part) = File(dir(filesDir), part.localName)
    fun isReady(filesDir: File) = VoiceModelConfig.PARTS.all { file(filesDir, it).length() > 0 }

    /** Frees the space: removes the unpacked model, the VAD and any leftover partial file. */
    fun delete(filesDir: File) {
        dir(filesDir).listFiles()?.forEach { if (it.isFile && (it.name.endsWith(".part") || VoiceModelConfig.PARTS.any { p -> p.localName == it.name })) it.delete() }
    }

    /** [progress] gets (bytes done of all parts, total bytes). [open] is injectable for tests. */
    fun download(
        filesDir: File,
        open: (String) -> InputStream = ::openUrl,
        isCancelled: () -> Boolean = { false },
        progress: (Long, Long) -> Unit,
    ) {
        dir(filesDir).mkdirs()
        var before = 0L
        val total = VoiceModelConfig.TOTAL_BYTES
        for (part in VoiceModelConfig.PARTS) {
            if (file(filesDir, part).length() == 0L) fetch(filesDir, part, open, isCancelled) { done -> progress(before + done, total) }
            before += part.sizeBytes
            progress(before, total)
        }
    }

    private fun fetch(filesDir: File, part: VoiceModelConfig.Part, open: (String) -> InputStream, isCancelled: () -> Boolean, progress: (Long) -> Unit) {
        val gz = File(dir(filesDir), part.remoteName + ".part")
        val tmp = File(dir(filesDir), part.localName + ".part")
        var last: IOException? = null
        try {
            for (url in part.urls) {
                try {
                    gz.delete()
                    copyAndHash(open(url), gz, isCancelled, progress)
                    verify(gz, part)
                } catch (e: IOException) {
                    last = e
                    gz.delete()
                    if (isCancelled()) throw e
                    continue
                }
                last = null
                break
            }
            last?.let { throw it }
            GZIPInputStream(gz.inputStream().buffered(64 * 1024)).use { input ->
                FileOutputStream(tmp).use { out -> input.copyTo(out, 64 * 1024) }
            }
            if (!tmp.renameTo(file(filesDir, part))) throw IOException("cannot move ${tmp.name}")
        } finally {
            gz.delete()
            tmp.delete()
        }
    }

    private fun copyAndHash(input: InputStream, target: File, isCancelled: () -> Boolean, progress: (Long) -> Unit) {
        var done = 0L
        var lastReport = 0L
        input.use { src ->
            FileOutputStream(target).use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    if (isCancelled()) throw IOException("cancelled")
                    val n = src.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    done += n
                    if (done - lastReport > 256 * 1024) { lastReport = done; progress(done) }
                }
            }
        }
    }

    /** Throws and deletes [file] when its size or SHA-256 differ from [part]. */
    fun verify(file: File, part: VoiceModelConfig.Part) {
        val actualSize = file.length()
        val actualSha = sha256(file)
        if (actualSize != part.sizeBytes || actualSha != part.sha256) {
            file.delete()
            throw ModelVerificationException("${part.remoteName}: size $actualSize sha256 $actualSha")
        }
    }

    fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n) }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun openUrl(url: String): InputStream {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 20_000
        conn.readTimeout = 30_000
        if (conn.responseCode != 200) { conn.disconnect(); throw IOException("HTTP ${conn.responseCode} for $url") }
        return conn.inputStream
    }
}
