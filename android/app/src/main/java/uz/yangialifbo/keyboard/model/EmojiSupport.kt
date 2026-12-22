package uz.yangialifbo.keyboard.model

/**
 * Which emoji this phone's font can actually draw (an old phone shows a box for a new
 * emoji, which must never be offered).
 *
 * Working it out costs thousands of glyph look-ups, so it is done once and the answer is
 * cached as a string: indices into [EmojiData.flat], which is a fixed order.
 *
 * @property missing emoji with no glyph, hidden altogether.
 * @property noSkins emoji that is drawn but whose toned forms are not, offered without tones.
 */
class EmojiSupport(val missing: Set<Int>, val noSkins: Set<Int>) {

    /** [data] without what the phone cannot draw; categories left empty are dropped. */
    fun filter(data: EmojiData): EmojiData {
        var index = 0
        val result = LinkedHashMap<EmojiCategory, List<Emoji>>()
        for ((category, list) in data.categories) {
            val kept = ArrayList<Emoji>(list.size)
            for (emoji in list) {
                val i = index++
                when {
                    i in missing -> Unit
                    i in noSkins -> kept.add(emoji.copy(skins = emptyList()))
                    else -> kept.add(emoji)
                }
            }
            if (kept.isNotEmpty()) result[category] = kept
        }
        return EmojiData(result)
    }

    fun encode(): String = "${missing.sorted().joinToString(",")};${noSkins.sorted().joinToString(",")}"

    companion object {
        /** Runs [hasGlyph] over every emoji (and its toned forms) of [data]. */
        fun compute(data: EmojiData, hasGlyph: (String) -> Boolean): EmojiSupport {
            val missing = HashSet<Int>()
            val noSkins = HashSet<Int>()
            data.flat.forEachIndexed { i, emoji ->
                if (!hasGlyph(emoji.text)) {
                    missing.add(i)
                } else if (emoji.skins.isNotEmpty() && !emoji.skins.all(hasGlyph)) {
                    noSkins.add(i)
                }
            }
            return EmojiSupport(missing, noSkins)
        }

        /** Reads [encode]'s output; null when it is malformed (the caller recomputes). */
        fun decode(raw: String?): EmojiSupport? {
            val parts = raw?.split(';') ?: return null
            if (parts.size != 2) return null
            return try {
                EmojiSupport(ints(parts[0]), ints(parts[1]))
            } catch (_: NumberFormatException) {
                null
            }
        }

        private fun ints(s: String): Set<Int> = if (s.isEmpty()) emptySet() else s.split(',').map { it.toInt() }.toSet()
    }
}
