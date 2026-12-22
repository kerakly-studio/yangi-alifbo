package uz.yangialifbo.keyboard.voice

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Minimal RIFF/WAVE reader: 16-bit PCM, mono, 16 kHz only (what the samples are converted to). */
object WavReader {
    class Wav(val pcm: ShortArray, val sampleRate: Int) {
        val seconds: Double get() = pcm.size.toDouble() / sampleRate
    }

    fun read(file: File): Wav = parse(file.readBytes())

    fun parse(bytes: ByteArray): Wav {
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        require(bytes.size > 44 && String(bytes, 0, 4) == "RIFF" && String(bytes, 8, 4) == "WAVE") { "not a WAV file" }
        var pos = 12
        var rate = 0; var channels = 0; var bits = 0; var format = 0
        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4)
            val size = b.getInt(pos + 4)
            val body = pos + 8
            if (id == "fmt ") {
                format = b.getShort(body).toInt()
                channels = b.getShort(body + 2).toInt()
                rate = b.getInt(body + 4)
                bits = b.getShort(body + 14).toInt()
            } else if (id == "data") {
                // 1 = PCM, 0xFFFE (-2 as a short) = WAVE_FORMAT_EXTENSIBLE, which afconvert writes for some inputs.
                require((format == 1 || format == -2) && bits == 16 && channels == 1) { "need 16-bit mono PCM (format=$format bits=$bits ch=$channels)" }
                val n = minOf(size, bytes.size - body) / 2
                val out = ShortArray(n)
                b.position(body)
                b.asShortBuffer().get(out)
                return Wav(out, rate)
            }
            pos = body + size + (size and 1)
        }
        error("no data chunk")
    }
}
