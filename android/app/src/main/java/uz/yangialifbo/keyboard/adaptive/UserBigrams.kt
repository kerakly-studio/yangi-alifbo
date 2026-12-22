package uz.yangialifbo.keyboard.adaptive

import kotlin.math.pow

/**
 * Which word the user types behind which, as aged counts, and the spellings whose correction the
 * user took back. Bounded, pure Kotlin, one thread; [WordStore] keeps it on disk.
 *
 * File format (UTF-8): the first line `#v1`, then `b<TAB>previous<TAB>next<TAB>count<TAB>day`
 * for a pair and `k<TAB>spelling` for a kept spelling. A line that does not parse is ignored.
 */
class UserBigrams(
    private val capacity: Int = DEFAULT_CAPACITY,
    private val halfLifeDays: Double = WordModel.HALF_LIFE_DAYS,
) {

    private class Entry(var count: Double, var lastDay: Int)

    private val pairs = HashMap<String, HashMap<String, Entry>>()

    /** Kept spellings, oldest first. */
    private val kept = LinkedHashSet<String>()

    /** Kept only until the keyboard goes: from a field that must not be learned from. */
    private val keptForNow = HashSet<String>()

    /** Taken back fewer than [REFUSALS_TO_KEEP] times: how often, while the keyboard process lives. */
    private val refusals = HashMap<String, Int>()

    /** Refused once: left alone until the keyboard goes. */
    private val refusedForNow = HashSet<String>()

    var size = 0
        private set

    fun add(previous: String, next: String, today: Int) {
        val followers = pairs.getOrPut(previous) { HashMap() }
        val entry = followers[next]
        if (entry == null) {
            followers[next] = Entry(1.0, today)
            if (++size > capacity + capacity / 10) compact(today)
        } else {
            entry.count = decayed(entry, today) + 1.0
            entry.lastDay = today
        }
    }

    fun undo(previous: String, next: String, today: Int) {
        val followers = pairs[previous] ?: return
        val entry = followers[next] ?: return
        entry.count = decayed(entry, today) - 1.0
        entry.lastDay = today
        if (entry.count <= 0.01) {
            followers.remove(next)
            size--
            if (followers.isEmpty()) pairs.remove(previous)
        }
    }

    /** The words typed behind [previous], most used first. */
    fun following(previous: String, today: Int): List<Pair<String, Double>> =
        pairs[previous]?.map { it.key to decayed(it.value, today) }?.sortedByDescending { it.second }.orEmpty()

    fun keep(spelling: String, remember: Boolean) {
        if (!isStorableSpelling(spelling)) return
        if (!remember) {
            keptForNow += spelling
            return
        }
        if (spelling in kept) return
        val times = (refusals[spelling] ?: 0) + 1
        if (times < REFUSALS_TO_KEEP) {
            refusals[spelling] = times
            refusedForNow += spelling
            return
        }
        refusals -= spelling
        refusedForNow -= spelling
        kept += spelling
        if (kept.size > KEPT_CAPACITY) kept.remove(kept.first())
    }

    fun isKept(spelling: String): Boolean = spelling in kept || spelling in keptForNow || spelling in refusedForNow

    /** The keyboard went away: what was left alone only for now is corrected again. */
    fun endSession() {
        keptForNow.clear()
        refusedForNow.clear()
    }

    fun clear() {
        pairs.clear()
        kept.clear()
        keptForNow.clear()
        refusals.clear()
        refusedForNow.clear()
        size = 0
    }

    /** Drops faded pairs and, above [capacity], the least used ones. */
    fun compact(today: Int) {
        val all = ArrayList<Triple<String, String, Double>>(size)
        for ((previous, followers) in pairs) {
            for ((next, entry) in followers) {
                val count = decayed(entry, today)
                if (count >= WordModel.MIN_SCORE) all += Triple(previous, next, count)
            }
        }
        if (all.size > capacity) {
            all.sortByDescending { it.third }
            all.subList(capacity, all.size).clear()
        }
        pairs.clear()
        for ((previous, next, count) in all) pairs.getOrPut(previous) { HashMap() }[next] = Entry(count, today)
        size = all.size
    }

    fun serialize(): String {
        val sb = StringBuilder(size * 24 + 8)
        sb.append(HEADER).append('\n')
        for ((previous, followers) in pairs) {
            for ((next, entry) in followers) {
                val count = Math.round(entry.count * 1000.0) / 1000.0
                sb.append("b\t").append(previous).append('\t').append(next).append('\t')
                    .append(count).append('\t').append(entry.lastDay).append('\n')
            }
        }
        for (spelling in kept) sb.append("k\t").append(spelling).append('\n')
        return sb.toString()
    }

    /** Replaces everything with the content of a saved file, aged to [today]. */
    fun load(text: String, today: Int) {
        clear()
        val lines = text.lineSequence().iterator()
        if (!lines.hasNext() || lines.next() != HEADER) return
        while (lines.hasNext()) {
            val parts = lines.next().split('\t')
            if (parts.size == 2 && parts[0] == "k") {
                keep(parts[1], remember = true)
            } else if (parts.size == 5 && parts[0] == "b") {
                val count = parts[3].toDoubleOrNull() ?: continue
                val day = parts[4].toIntOrNull() ?: continue
                if (count.isNaN() || count <= 0.0 || !isWord(parts[1]) || !isWord(parts[2])) continue
                if (pairs.getOrPut(parts[1]) { HashMap() }.put(parts[2], Entry(count, day)) == null) size++
            }
        }
        compact(today)
    }

    private fun decayed(e: Entry, today: Int): Double {
        val days = (today - e.lastDay).coerceAtLeast(0)
        return if (days == 0) e.count else e.count * 0.5.pow(days / halfLifeDays)
    }

    companion object {
        const val DEFAULT_CAPACITY = 20_000
        const val KEPT_CAPACITY = 1_000

        /**
         * A correction taken back this many times is never made again. Once may be a slip of the
         * thumb (or a test): the word is only left alone until the keyboard goes.
         */
        const val REFUSALS_TO_KEEP = 2
        const val HEADER = "#v1"

        /** Like [WordRules.isStorable], but one letter is a word here too (`u`). */
        private fun isWord(word: String): Boolean =
            WordRules.isStorable(word) || word.length == 1 && WordRules.isLatinLetter(word[0].code)

        private fun isStorableSpelling(s: String): Boolean =
            s.length in 1..WordTracker.MAX_TRACKED && s.all { it.isLetter() || WordRules.isApostrophe(it.code) }
    }
}
