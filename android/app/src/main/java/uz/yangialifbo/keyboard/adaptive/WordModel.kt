package uz.yangialifbo.keyboard.adaptive

import kotlin.math.pow

/**
 * The words the user has typed, as counts, plus a prefix tree over them and over an optional
 * built-in seed lexicon (ADAPTIVE_TOUCH_PLAN.md, sections 1 and 2). Pure Kotlin.
 *
 * Not thread safe: one thread (the keyboard's main thread) uses it. [load] builds a new model
 * elsewhere, see [WordStore].
 *
 * The prefix tree answers one question fast (a few hash lookups, no allocation): how often did
 * the letters `a` and `b` follow this prefix ([childCounts]).
 */
class WordModel(
    /** Most user words kept; the seed lexicon is on top of this. */
    private val capacity: Int = DEFAULT_CAPACITY,
    private val halfLifeDays: Double = HALF_LIFE_DAYS,
) {

    /** One user word: how often, as of [lastDay] (days since the epoch). */
    class Entry(val word: String, var count: Double, var lastDay: Int)

    private val entries = HashMap<String, Entry>()
    private var seed: Map<String, Double> = emptyMap()
    private var trie = Trie()

    /** Number of user words. */
    val size: Int get() = entries.size

    fun entries(): Collection<Entry> = entries.values

    /** How often the user typed [word], aged to [today]; the seed does not count. */
    fun count(word: String, today: Int): Double = entries[word]?.let { decayed(it, today) } ?: 0.0

    /** The user's words that start with [prefix], most used first. A plain scan: the list is bounded. */
    fun completions(prefix: String, limit: Int, today: Int): List<Pair<String, Double>> =
        entries.values
            .filter { it.word.startsWith(prefix) }
            .map { it.word to decayed(it, today) }
            .sortedByDescending { it.second }
            .take(limit)

    /** Replaces everything: the saved [saved] words (decayed to [today]) and the [seed] lexicon. */
    fun load(saved: Collection<Entry>, seed: Map<String, Double>, today: Int) {
        entries.clear()
        for (e in saved) {
            if (WordRules.isStorable(e.word) && e.count > 0.0) entries[e.word] = Entry(e.word, e.count, e.lastDay)
        }
        this.seed = seed
        compact(today)
    }

    /** A word was typed: count it. */
    fun add(word: String, today: Int) {
        val entry = entries[word]
        if (entry == null) {
            entries[word] = Entry(word, 1.0, today)
        } else {
            entry.count = decayed(entry, today) + 1.0
            entry.lastDay = today
        }
        trie.add(word, 1f)
        if (entries.size > capacity + capacity / 10) compact(today)
    }

    /** A word counted earlier was taken back. */
    fun undo(word: String, today: Int) {
        val entry = entries[word] ?: return
        entry.count = decayed(entry, today) - 1.0
        entry.lastDay = today
        if (entry.count <= 0.01) entries.remove(word)
        trie.add(word, -1f)
    }

    /** Forgets every user word; the seed stays. */
    fun clear() {
        entries.clear()
        trie = Trie()
        trie.addAll(seed, emptyList(), 0, halfLifeDays)
    }

    /**
     * How much weight words that start with `prefix + a` and `prefix + b` have. Writes the two
     * weights to [out] and returns true; false (and [out] untouched) when nothing starts with
     * the prefix, i.e. there is no evidence at all.
     */
    fun childCounts(prefix: String, a: Char, b: Char, out: DoubleArray): Boolean {
        val node = trie.find(prefix)
        if (node < 0) return false
        out[0] = trie.weightOf(trie.child(node, a)).toDouble()
        out[1] = trie.weightOf(trie.child(node, b)).toDouble()
        return true
    }

    /**
     * Ages the counts to [today], drops words that have faded (score below [MIN_SCORE]) and the
     * lowest scoring ones above [capacity], and rebuilds the tree from what is left.
     */
    fun compact(today: Int) {
        val iterator = entries.values.iterator()
        while (iterator.hasNext()) {
            val e = iterator.next()
            e.count = decayed(e, today)
            e.lastDay = today
            if (e.count < MIN_SCORE) iterator.remove()
        }
        if (entries.size > capacity) {
            val keep = entries.values.sortedByDescending { it.count }.take(capacity)
            entries.clear()
            for (e in keep) entries[e.word] = e
        }
        trie = Trie()
        trie.addAll(seed, entries.values, today, halfLifeDays)
    }

    private fun decayed(e: Entry, today: Int): Double {
        val days = (today - e.lastDay).coerceAtLeast(0)
        return if (days == 0) e.count else e.count * 0.5.pow(days / halfLifeDays)
    }

    companion object {
        const val DEFAULT_CAPACITY = 20_000
        const val HALF_LIFE_DAYS = 60.0

        /** Faded words below this score are dropped. */
        const val MIN_SCORE = 0.5
    }
}

/**
 * Prefix tree with flat arrays: node weights in a [FloatArray], edges in one open-addressing hash
 * table keyed by (node, letter). About 70 000 nodes take 2 to 3 MB.
 */
internal class Trie {
    private var weights = FloatArray(1024)
    private var nodes = 1

    private var bits = 12
    private var keys = LongArray(1 shl bits)
    private var children = IntArray(1 shl bits)
    private var used = 0

    fun addAll(seed: Map<String, Double>, entries: Collection<WordModel.Entry>, today: Int, halfLife: Double) {
        for ((word, weight) in seed) add(word, weight.toFloat())
        for (e in entries) {
            val days = (today - e.lastDay).coerceAtLeast(0)
            add(e.word, (e.count * 0.5.pow(days / halfLife)).toFloat())
        }
    }

    /** Adds [weight] to every node on the path of [word], creating nodes as needed. */
    fun add(word: String, weight: Float) {
        var node = 0
        for (c in word) {
            node = childOrCreate(node, c)
            weights[node] += weight
        }
    }

    fun find(prefix: String): Int {
        var node = 0
        for (c in prefix) {
            node = child(node, c)
            if (node < 0) return -1
        }
        return node
    }

    /** Child of [node] for [c], or -1. */
    fun child(node: Int, c: Char): Int {
        if (node < 0) return -1
        val key = keyOf(node, c)
        var slot = slotOf(key)
        val mask = keys.size - 1
        while (true) {
            val k = keys[slot]
            if (k == 0L) return -1
            if (k == key) return children[slot]
            slot = (slot + 1) and mask
        }
    }

    fun weightOf(node: Int): Float = if (node < 0) 0f else weights[node].coerceAtLeast(0f)

    private fun childOrCreate(node: Int, c: Char): Int {
        val existing = child(node, c)
        if (existing >= 0) return existing
        if ((used + 1) * 10 > keys.size * 6) grow()
        val created = nodes++
        if (created >= weights.size) weights = weights.copyOf(weights.size * 2)
        insert(keyOf(node, c), created)
        return created
    }

    private fun insert(key: Long, child: Int) {
        var slot = slotOf(key)
        val mask = keys.size - 1
        while (keys[slot] != 0L) slot = (slot + 1) and mask
        keys[slot] = key
        children[slot] = child
        used++
    }

    private fun grow() {
        val oldKeys = keys
        val oldChildren = children
        bits++
        keys = LongArray(1 shl bits)
        children = IntArray(1 shl bits)
        used = 0
        for (i in oldKeys.indices) if (oldKeys[i] != 0L) insert(oldKeys[i], oldChildren[i])
    }

    /** Never 0, which marks an empty slot. */
    private fun keyOf(node: Int, c: Char): Long = ((node.toLong() shl 16) or c.code.toLong()) + 1L

    private fun slotOf(key: Long): Int = ((key * -7046029254386353131L) ushr (64 - bits)).toInt()
}
