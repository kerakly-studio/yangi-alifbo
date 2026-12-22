package uz.yangialifbo.keyboard.model

/**
 * The emoji used last, newest first, without repeats. Pure: the caller persists
 * [encode] (a newline never occurs in an emoji) wherever it likes.
 */
class EmojiRecents(initial: List<String> = emptyList(), private val limit: Int = LIMIT) {

    private val items = ArrayList(initial.distinct().take(limit))

    val list: List<String> get() = items

    /** Moves [emoji] to the front, dropping the oldest when the list is full. */
    fun use(emoji: String) {
        items.remove(emoji)
        items.add(0, emoji)
        while (items.size > limit) items.removeAt(items.size - 1)
    }

    fun encode(): String = items.joinToString("\n")

    companion object {
        const val LIMIT = 30

        fun decode(raw: String?): EmojiRecents =
            EmojiRecents(raw?.split('\n')?.filter { it.isNotEmpty() }.orEmpty())
    }
}

/**
 * The skin tone picked for each emoji, remembered per emoji (not as one global tone).
 * Keyed by the plain, yellow emoji; the value is the tone index 0..4 (light to dark).
 * Choosing the plain one forgets the choice. Least recently chosen entries go first
 * once more than [limit] are kept.
 */
class SkinChoices(initial: Map<String, Int> = emptyMap(), private val limit: Int = LIMIT) {

    // Insertion order = recency: re-putting a key moves it to the end.
    private val map = LinkedHashMap<String, Int>().apply {
        for ((emoji, tone) in initial) if (tone in 0..4) put(emoji, tone)
    }

    /** The remembered tone of [base], or -1 for the plain emoji. */
    fun toneOf(base: String): Int = map[base] ?: -1

    /** Remembers [tone] (0..4) for [base]; -1 goes back to the plain emoji. */
    fun choose(base: String, tone: Int) {
        map.remove(base)
        if (tone !in 0..4) return
        map[base] = tone
        while (map.size > limit) map.remove(map.keys.first())
    }

    val size: Int get() = map.size

    fun encode(): String = map.entries.joinToString("\n") { "${it.key}=${it.value}" }

    companion object {
        const val LIMIT = 200

        fun decode(raw: String?): SkinChoices {
            val parsed = LinkedHashMap<String, Int>()
            for (line in raw?.split('\n').orEmpty()) {
                val at = line.lastIndexOf('=')
                if (at <= 0) continue
                val tone = line.substring(at + 1).toIntOrNull() ?: continue
                parsed[line.substring(0, at)] = tone
            }
            return SkinChoices(parsed)
        }
    }
}
