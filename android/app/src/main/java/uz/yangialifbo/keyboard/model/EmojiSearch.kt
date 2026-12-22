package uz.yangialifbo.keyboard.model

/**
 * The emoji search over `emoji/emoji_search.txt` (made by `tools/emoji/build_search.py`).
 * Pure: no views, no files, nothing remembered about a query.
 */
class EmojiSearch private constructor(private val entries: List<Entry>) {

    /** @param words one array per [LANGUAGES] entry: normalised phrases, the name first. */
    private class Entry(val emoji: Emoji, val words: Array<List<String>>)

    /**
     * The emoji matching [query], best first, each once, at most [limit].
     *
     * Order: a whole word, then the start of a word, then inside a word; among equals the
     * [preferred] language, then Uzbek, then the others; the emoji named exactly so; then
     * the order of the panel (faces first). A Cyrillic query also searches the Uzbek words, turned into Latin.
     */
    fun search(query: String, preferred: String = UZ, limit: Int = LIMIT): List<Emoji> {
        val plain = normalize(query)
        if (plain.isEmpty()) return emptyList()
        val latin = if (query.any(::isCyrillic)) normalize(toLatin(query)) else plain
        val order = (listOf(preferred, UZ) + LANGUAGES).distinct().filter { it in LANGUAGES }

        val found = ArrayList<Pair<Int, Emoji>>()
        for (entry in entries) {
            var best = NO_MATCH
            order.forEachIndexed { rank, language ->
                val needle = if (language == UZ) latin else plain
                entry.words[LANGUAGES.indexOf(language)].forEachIndexed { i, phrase ->
                    val tier = tierOf(phrase, needle)
                    val named = i == 0 && phrase == needle
                    if (tier != NO_MATCH) best = minOf(best, tier * 100 + rank * 2 + if (named) 0 else 1)
                }
            }
            if (best != NO_MATCH) found.add(best to entry.emoji)
        }
        // A stable sort: equals stay in the order of the panel.
        return found.sortedBy { it.first }.take(limit).map { it.second }
    }

    private fun tierOf(phrase: String, needle: String): Int {
        if (needle.isEmpty()) return NO_MATCH
        var best = NO_MATCH
        var at = phrase.indexOf(needle)
        while (at >= 0) {
            val end = at + needle.length
            val startsWord = at == 0 || !phrase[at - 1].isLetterOrDigit()
            val endsWord = end == phrase.length || !phrase[end].isLetterOrDigit()
            val tier = when {
                startsWord && endsWord -> WHOLE
                startsWord -> PREFIX
                needle.length >= MIN_INSIDE -> INSIDE
                else -> NO_MATCH
            }
            best = minOf(best, tier)
            at = phrase.indexOf(needle, at + 1)
        }
        return best
    }

    companion object {
        const val UZ = "uz"
        const val LIMIT = 30

        /** The language fields of a line, in file order. */
        val LANGUAGES = listOf("en", UZ, "ru")

        private const val WHOLE = 0
        private const val PREFIX = 1
        private const val INSIDE = 2
        private const val MIN_INSIDE = 3
        private const val NO_MATCH = Int.MAX_VALUE

        /** Every apostrophe-like mark; all are dropped, so `o'zbek`, `oʻzbek` and `ozbek` are one word. */
        private const val APOSTROPHES = "'ʼʻ`‘’´"

        /**
         * Reads the file, keeping only the emoji of [shown] (what this phone can draw),
         * in the order of [shown].
         */
        fun parse(lines: Sequence<String>, shown: List<Emoji>): EmojiSearch {
            val byText = HashMap<String, Array<List<String>>>()
            for (line in lines) {
                if (line.isEmpty() || line.startsWith("#")) continue
                val parts = line.split('|')
                if (parts.size != LANGUAGES.size + 1) continue
                val text = fromHex(parts[0]) ?: continue
                byText[text] = Array(LANGUAGES.size) { i ->
                    parts[i + 1].split(';').map(::normalize).filter { it.isNotEmpty() }
                }
            }
            return EmojiSearch(shown.mapNotNull { emoji -> byText[emoji.text]?.let { Entry(emoji, it) } })
        }

        /** Lower case, the new letters in their old spelling, no apostrophes, `ё` as `е`, single spaces. */
        fun normalize(text: String): String {
            val out = StringBuilder(text.length)
            for (c in text.lowercase(Key.UZ_LOCALE)) {
                when (c) {
                    in APOSTROPHES -> Unit
                    'ş' -> out.append("sh")
                    'ç' -> out.append("ch")
                    'ö' -> out.append('o')
                    'ğ' -> out.append('g')
                    'ё' -> out.append('е')
                    ' ' -> if (out.isNotEmpty() && out.last() != ' ') out.append(' ')
                    else -> out.append(c)
                }
            }
            return out.toString().trimEnd()
        }

        private fun isCyrillic(c: Char): Boolean = c in 'Ѐ'..'ӿ'

        private val CYRILLIC_VOWELS = "аеёиоуўэюя"

        private val TO_LATIN = mapOf(
            'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'ё' to "yo", 'ж' to "j",
            'з' to "z", 'и' to "i", 'й' to "y", 'к' to "k", 'л' to "l", 'м' to "m", 'н' to "n",
            'о' to "o", 'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t", 'у' to "u", 'ф' to "f",
            'х' to "x", 'ч' to "ch", 'ш' to "sh", 'щ' to "sh", 'ъ' to "", 'ы' to "i", 'ь' to "",
            'э' to "e", 'ю' to "yu", 'я' to "ya", 'ў' to "o", 'қ' to "q", 'ғ' to "g", 'ҳ' to "h",
        )

        /** Uzbek Cyrillic as Uzbek Latin; other characters pass through. */
        fun toLatin(text: String): String {
            val lower = text.lowercase(Key.UZ_LOCALE)
            val out = StringBuilder()
            lower.forEachIndexed { i, c ->
                val opens = i == 0 || !lower[i - 1].isLetter()
                when (c) {
                    'е' -> out.append(if (opens || lower[i - 1] in CYRILLIC_VOWELS) "ye" else "e")
                    'ц' -> out.append(if (opens) "s" else "ts")
                    else -> out.append(TO_LATIN[c] ?: c.toString())
                }
            }
            return out.toString()
        }

        private fun fromHex(hex: String): String? = try {
            val sb = StringBuilder()
            for (cp in hex.trim().split(' ')) sb.appendCodePoint(cp.toInt(16))
            sb.toString()
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}

/** What is being typed into the search. Held in memory only; [clear] forgets it. */
class EmojiQuery {
    var text: String = ""
        private set

    fun type(input: String) {
        if (text.length + input.length <= MAX) text += input
    }

    /** Removes the last code point; nothing happens when already empty. */
    fun backspace() {
        if (text.isNotEmpty()) text = text.substring(0, text.offsetByCodePoints(text.length, -1))
    }

    fun clear() {
        text = ""
    }

    private companion object {
        const val MAX = 40
    }
}
