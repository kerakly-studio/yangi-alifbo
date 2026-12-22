package uz.yangialifbo.keyboard.suggest

import uz.yangialifbo.keyboard.model.Key
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * The built-in word list with the words that follow each word, read from `assets/lexicon/uz.bin`
 * (format: SUGGESTIONS_PLAN.md, written by `tools/lexicon/build.py`). Immutable, so it can be
 * built on one thread and read on another. Pure Kotlin.
 *
 * A word is known by its id, its place in the list, which is sorted by the lower-case spelling:
 * all words with one prefix are neighbours. The words live in two shared char arrays, not in
 * 60 000 [String]s.
 */
class Lexicon private constructor(
    /** All words as shown (`Toşkent`), back to back. */
    private val shown: CharArray,
    /** The same in lower case; equal lengths, so [starts] serves both. */
    private val lower: CharArray,
    private val starts: IntArray,
    private val frequencies: CharArray,
    private val nextStarts: IntArray,
    private val next: CharArray,
) {

    val size: Int get() = starts.size - 1

    /** The counts of all words together; summed here so that the parsing thread pays for it. */
    val totalCount: Double = (0 until size).sumOf { count(it) }.coerceAtLeast(1.0)

    /** The word as it is written, capital included. */
    fun word(id: Int): String = String(shown, starts[id], starts[id + 1] - starts[id])

    /** Larger means more frequent; the scale is logarithmic (`ln(count) × 2048`). */
    fun frequency(id: Int): Int = frequencies[id].code

    /** How often the word was seen in the corpus the list was built from. */
    fun count(id: Int): Double = kotlin.math.exp(frequency(id) / FREQUENCY_SCALE)

    /** The id of [word] (lower case, tutuq), or -1. */
    fun find(word: String): Int {
        val at = lowerBound(word)
        return if (at < size && length(at) == word.length && startsWith(at, word)) at else -1
    }

    operator fun contains(word: String): Boolean = find(word) >= 0

    /**
     * English words the old-to-new rule would change (`shop`, `machine`, `don't`): lower case,
     * apostrophes as `'`. Read with the list from [FOREIGN_ASSET] (`tools/lexicon/foreign.py`); set
     * once, before the lexicon is handed out.
     */
    @Volatile
    var foreign: Set<String> = emptySet()

    /** True when the lexicon knows a word that is, or starts with, [prefix] (lower case, tutuq). */
    fun knowsStart(prefix: String): Boolean {
        val at = lowerBound(prefix)
        return at < size && startsWith(at, prefix)
    }

    /** The ids of the up to [limit] most frequent words that start with [prefix] (lower case), best first. */
    fun completions(prefix: String, limit: Int): List<Int> {
        if (prefix.isEmpty() || limit <= 0) return emptyList()
        val best = IntArray(limit)
        var found = 0
        var id = lowerBound(prefix)
        while (id < size && startsWith(id, prefix)) {
            val weight = frequency(id)
            if (found < limit || weight > frequency(best[found - 1])) {
                var at = if (found < limit) found else limit - 1
                while (at > 0 && weight > frequency(best[at - 1])) {
                    best[at] = best[at - 1]
                    at--
                }
                best[at] = id
                if (found < limit) found++
            }
            id++
        }
        return best.copyOf(found).toList()
    }

    /** The ids of the words that most often follow word [id], best first. */
    fun following(id: Int): List<Int> = (nextStarts[id] until nextStarts[id + 1]).map { next[it].code }

    private fun length(id: Int): Int = starts[id + 1] - starts[id]

    private fun startsWith(id: Int, prefix: String): Boolean {
        if (length(id) < prefix.length) return false
        val from = starts[id]
        for (i in prefix.indices) if (lower[from + i] != prefix[i]) return false
        return true
    }

    /** The first id whose word is not below [key] in UTF-16 order. */
    private fun lowerBound(key: String): Int {
        var low = 0
        var high = size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (compare(middle, key) < 0) low = middle + 1 else high = middle
        }
        return low
    }

    private fun compare(id: Int, key: String): Int {
        val from = starts[id]
        val length = length(id)
        for (i in 0 until minOf(length, key.length)) {
            val d = lower[from + i].code - key[i].code
            if (d != 0) return d
        }
        return length - key.length
    }

    companion object {
        const val ASSET = "lexicon/uz.bin"
        const val FOREIGN_ASSET = "lexicon/foreign.txt"

        /** The foreign list's lines. */
        fun parseForeign(text: String): Set<String> = text.lineSequence().filter { it.isNotEmpty() }.toHashSet()

        private const val MAGIC = 0x584C5A55 // "UZLX", little-endian
        private const val VERSION = 1
        private const val FREQUENCY_SCALE = 2048.0

        /** Parses the asset. Throws [IllegalArgumentException] on anything that is not a whole version 1 file. */
        fun parse(bytes: ByteArray): Lexicon {
            val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            require(bytes.size >= 20 && buffer.int == MAGIC) { "not a lexicon" }
            require(buffer.short.toInt() == VERSION) { "unknown lexicon version" }
            buffer.short // reserved
            val words = buffer.int
            val textBytes = buffer.int
            val bigrams = buffer.int
            require(words in 0..0xFFFF && textBytes >= 0 && bigrams >= 0) { "bad lexicon header" }
            require(bytes.size.toLong() == 20L + words * 4L + textBytes + bigrams * 2L) { "truncated lexicon" }

            // The keyboard reads this at start, and a debug build interprets every loop: the text is
            // converted by the platform, and the loops below make no calls.
            val lengthsAt = buffer.position()
            val textAt = lengthsAt + words
            val text = String(bytes, textAt, textBytes, Charsets.UTF_8)
            val shown = text.toCharArray()
            val starts = IntArray(words + 1)
            var chars = 0
            for (id in 0 until words) {
                var left = bytes[lengthsAt + id].toInt() and 0xFF
                while (left > 0) {
                    require(chars < shown.size) { "bad word length" }
                    val c = shown[chars++].code
                    // The alphabet needs one- and two-byte sequences only (ö ğ ş ç ʼ).
                    require(c < 0x800) { "unexpected character" }
                    left -= if (c < 0x80) 1 else 2
                }
                require(left == 0) { "bad word length" }
                starts[id + 1] = chars
            }
            require(chars == shown.size) { "bad word length" }
            val lower = text.lowercase(Key.UZ_LOCALE).toCharArray()
            require(lower.size == shown.size) { "lower case changes a length" }

            val frequencies = chars(bytes, textAt + textBytes, words)
            val countsAt = textAt + textBytes + words * 2
            val nextStarts = IntArray(words + 1)
            for (id in 0 until words) nextStarts[id + 1] = nextStarts[id] + (bytes[countsAt + id].toInt() and 0xFF)
            require(nextStarts[words] == bigrams) { "bigram counts do not add up" }
            val next = chars(bytes, countsAt + words, bigrams)
            for (id in next) require(id.code < words) { "bad word id" }
            return Lexicon(shown, lower, starts, frequencies, nextStarts, next)
        }

        /** [count] little-endian u16 values of [bytes] from [at]; a buffer view would call a method per value. */
        private fun chars(bytes: ByteArray, at: Int, count: Int): CharArray {
            val out = CharArray(count)
            var p = at
            for (i in 0 until count) {
                out[i] = ((bytes[p].toInt() and 0xFF) or (bytes[p + 1].toInt() shl 8)).toChar()
                p += 2
            }
            return out
        }

        /** Lower case as the lexicon keys it. */
        fun key(word: String): String = word.lowercase(Key.UZ_LOCALE)
    }
}
