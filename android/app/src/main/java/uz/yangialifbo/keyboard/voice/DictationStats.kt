package uz.yangialifbo.keyboard.voice

/**
 * What one dictation measured: how long after a word's audio ended the word showed in the field
 * (the latency the speaker feels), and how much of real time the recognizer used.
 */
class DictationStats {
    var audioSeconds = 0.0
    /** Recognizer time spent on the live audio (the pushes); the closing pass after stop is [finishSeconds]. */
    var asrSeconds = 0.0
    var finishSeconds = 0.0
    var sentences = 0
    /** Most audio waiting for the recognizer at once, in ms (grows without end when RTF > 1). */
    var peakBacklogMs = 0L
    private val latencies = ArrayList<Long>()

    fun addLatency(ms: Long) { latencies.add(ms.coerceAtLeast(0)) }

    val latencyCount: Int get() = latencies.size
    val rtf: Double get() = if (audioSeconds > 0) asrSeconds / audioSeconds else 0.0

    /** [p] in 0..100, nearest rank; 0 with no samples. */
    fun percentile(p: Int): Long {
        if (latencies.isEmpty()) return 0
        val sorted = latencies.sorted()
        val rank = Math.ceil(p / 100.0 * sorted.size).toInt().coerceIn(1, sorted.size)
        return sorted[rank - 1]
    }

    /**
     * The phone falls behind: audio waits 3 s or more for the recognizer, or, over a longer talk, the last
     * third of the delays is over twice the first third and over 2 s. (Within one sentence the delay grows
     * by itself, since the open sentence is decoded again as it lengthens, and drops when it closes; a
     * short talk therefore proves nothing.)
     */
    fun isFallingBehind(): Boolean {
        if (peakBacklogMs >= 3000) return true
        if (latencies.size < 15) return false
        val third = latencies.size / 3
        val first = latencies.take(third).average()
        val last = latencies.takeLast(third).average()
        return last > first * 2 && last > 2000
    }

    fun summary(settings: String): String = buildString {
        append("audio %.1f s, jonli tanish %.1f s, streaming RTF %.2f (yakuniy dekod alohida: %.1f s)".format(
            java.util.Locale.US, audioSeconds, asrSeconds, rtf, finishSeconds))
        append(if (rtf > 1.0) "  (> 1: telefon ulgurmayapti)" else "")
        append('\n')
        if (latencies.isEmpty()) {
            append("kechikish: o'lchanmadi (so'z chiqmadi)")
        } else {
            append("kechikish (so'z audiosi tugaganidan maydonda ko'ringunicha), ms: medyana %d, p90 %d, maks %d, n=%d".format(java.util.Locale.US,
                percentile(50), percentile(90), percentile(100), latencyCount))
            if (isFallingBehind()) append("  (TELEFON ORQADA QOLYAPTI)")
        }
        append("\nnavbatdagi audio maks %d ms, gaplar: %d".format(java.util.Locale.US, peakBacklogMs, sentences))
        append("\nsozlamalar: ").append(settings)
    }
}
