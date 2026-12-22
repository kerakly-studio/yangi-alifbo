package uz.yangialifbo.keyboard.adaptive

import uz.yangialifbo.keyboard.clipboard.writeFileAtomically
import uz.yangialifbo.keyboard.suggest.UserWords
import java.io.File

/**
 * The saved word list and the model built from it. Nothing here leaves the device.
 *
 * File format (UTF-8): the first line `#v1`, then one `word<TAB>count<TAB>day` line per word,
 * `day` being days since the epoch of the last use. A file of another version, or a line that
 * does not parse, is ignored rather than trusted.
 *
 * [load] runs off the main thread; until it finishes the store is not [ready] and ignores words.
 * Everything else is called on the main thread. The text is serialised on the calling thread and
 * handed to [writer] (the keyboard passes the async one).
 */
class WordStore(
    private val file: File,
    /** The built-in lexicon, weights already scaled (see [SeedLexicon.parse]); read once by [load]. */
    private val seedProvider: () -> Map<String, Double> = { emptyMap() },
    private val writer: (File, String) -> Unit = ::writeFileAtomically,
    private val today: () -> Int = { (System.currentTimeMillis() / DAY_MS).toInt() },
    /** Save after this many changes. */
    private val saveEvery: Int = 50,
    /** Where the word pairs go (format: [UserBigrams]); null keeps them in memory only. */
    private val bigramFile: File? = null,
) : WordTracker.Listener, UserWords {

    @Volatile
    private var model: WordModel? = null
    private var dirty = 0

    private val bigrams = UserBigrams()

    /** The pair reported last, taken back together with its word. */
    private var lastPair: Pair<String, String>? = null

    val ready: Boolean get() = model != null

    /** How long the last and the longest [save] took on the calling thread (serialising + handing over), in microseconds. */
    @Volatile
    var lastSaveMicros: Long = 0
        private set

    @Volatile
    var maxSaveMicros: Long = 0
        private set

    /** Forgets the measured save times (the debug screen's reset). */
    fun resetSaveTimes() {
        lastSaveMicros = 0
        maxSaveMicros = 0
    }

    /** Number of learned words (0 until ready). */
    val wordCount: Int get() = model?.size ?: 0

    /** Reads the file and the seed and builds the model. Call off the main thread. */
    fun load() {
        val built = WordModel()
        val saved = runCatching { if (file.exists()) parse(file.readText()) else emptyList() }.getOrDefault(emptyList())
        built.load(saved, runCatching(seedProvider).getOrDefault(emptyMap()), today())
        runCatching { bigramFile?.takeIf { it.exists() }?.let { bigrams.load(it.readText(), today()) } }
        // Publishes the pairs loaded above as well: nobody reads them before the model is there.
        model = built
    }

    override fun onWord(word: String) {
        val m = model ?: return
        m.add(word, today())
        changed()
    }

    override fun onWordUndone(word: String) {
        val m = model ?: return
        m.undo(word, today())
        lastPair?.takeIf { it.second == word }?.let { bigrams.undo(it.first, it.second, today()) }
        lastPair = null
        changed()
    }

    override fun onPair(previous: String, word: String) {
        if (model == null) return
        bigrams.add(previous, word, today())
        lastPair = previous to word
        changed()
    }

    /** The user took a correction of [spelling] back; [remember] writes that down. */
    fun keep(spelling: String, remember: Boolean) {
        if (model == null) return
        bigrams.keep(spelling, remember)
        if (remember) changed()
    }

    /** The keyboard went away: a correction taken back only once is made again from now on. */
    fun endSession() = bigrams.endSession()

    override fun count(word: String): Double = model?.count(word, today()) ?: 0.0

    override fun completions(prefix: String, limit: Int): List<Pair<String, Double>> =
        model?.completions(prefix, limit, today()).orEmpty()

    override fun following(previous: String): List<Pair<String, Double>> =
        if (model == null) emptyList() else bigrams.following(previous, today())

    override fun isKept(spelling: String): Boolean = model != null && bigrams.isKept(spelling)

    /** See [WordModel.childCounts]; false while not ready. */
    fun childCounts(prefix: String, a: Char, b: Char, out: DoubleArray): Boolean =
        model?.childCounts(prefix, a, b, out) ?: false

    /** Writes the list if anything changed since the last save; call when the keyboard goes away. */
    fun save() {
        val m = model ?: return
        if (dirty == 0) return
        dirty = 0
        val start = System.nanoTime()
        writer(file, serialize(m.entries()))
        bigramFile?.let { writer(it, bigrams.serialize()) }
        lastSaveMicros = (System.nanoTime() - start) / 1000
        if (lastSaveMicros > maxSaveMicros) maxSaveMicros = lastSaveMicros
    }

    /** Forgets every learned word and deletes the file. */
    fun clear() {
        model?.clear()
        bigrams.clear()
        lastPair = null
        dirty = 0
        file.delete()
        bigramFile?.delete()
    }

    private fun changed() {
        if (++dirty >= saveEvery) save()
    }

    companion object {
        const val DAY_MS = 86_400_000L
        const val HEADER = "#v1"

        fun serialize(entries: Collection<WordModel.Entry>): String {
            val sb = StringBuilder(entries.size * 16 + 8)
            sb.append(HEADER).append('\n')
            for (e in entries) {
                val count = Math.round(e.count * 1000.0) / 1000.0
                sb.append(e.word).append('\t').append(count).append('\t').append(e.lastDay).append('\n')
            }
            return sb.toString()
        }

        fun parse(text: String): List<WordModel.Entry> {
            val lines = text.lineSequence().iterator()
            if (!lines.hasNext() || lines.next() != HEADER) return emptyList()
            val result = ArrayList<WordModel.Entry>()
            while (lines.hasNext()) {
                val parts = lines.next().split('\t')
                if (parts.size != 3) continue
                val count = parts[1].toDoubleOrNull() ?: continue
                val day = parts[2].toIntOrNull() ?: continue
                if (count.isNaN() || count <= 0.0 || !WordRules.isStorable(parts[0])) continue
                result += WordModel.Entry(parts[0], count, day)
            }
            return result
        }
    }
}

/** The names of the files that hold what the user typed, in the app's private files. */
object KeyboardFiles {
    const val WORDS = "typing_words.tsv"
    const val PAIRS = "typing_bigrams.tsv"
}

/** The built-in lexicon: a `word<TAB>count` list, scaled so that all its words weigh [mass] together. */
object SeedLexicon {

    /** Weight of the whole seed, in "typed words" (ADAPTIVE_TOUCH_PLAN.md, chosen in stage 1). */
    const val DEFAULT_MASS = 20_000.0

    fun parse(text: String, mass: Double = DEFAULT_MASS): Map<String, Double> {
        val raw = LinkedHashMap<String, Double>()
        var total = 0.0
        for (line in text.lineSequence()) {
            val parts = line.split('\t')
            if (parts.size != 2) continue
            val count = parts[1].toDoubleOrNull() ?: continue
            if (count <= 0.0 || !WordRules.isStorable(parts[0])) continue
            raw[parts[0]] = count
            total += count
        }
        if (total <= 0.0) return emptyMap()
        val scale = mass / total
        return raw.mapValuesTo(LinkedHashMap()) { it.value * scale }
    }
}
