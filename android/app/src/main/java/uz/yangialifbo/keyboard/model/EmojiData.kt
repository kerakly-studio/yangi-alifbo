package uz.yangialifbo.keyboard.model

/**
 * One emoji of the shared `emoji/emoji.txt` (made by `tools/emoji/build_emoji.py`).
 *
 * @property text the emoji as it is typed.
 * @property version the Unicode emoji version it was added in (13.0, ...).
 * @property skins the five skin-toned forms (light to dark), or empty when it has none.
 */
data class Emoji(val text: String, val version: Float, val skins: List<String> = emptyList())

/** The panel's sections, in display order. [RECENTS] is filled at run time, never from the file. */
enum class EmojiCategory(val fileId: String?) {
    RECENTS(null),
    FACES("faces"),
    PEOPLE("people"),
    ANIMALS("animals"),
    FOOD("food"),
    TRAVEL("travel"),
    ACTIVITIES("activities"),
    OBJECTS("objects"),
    SYMBOLS("symbols"),
    FLAGS("flags");

    companion object {
        fun ofFileId(id: String): EmojiCategory? = entries.firstOrNull { it.fileId == id }
    }
}

/** What the emoji panel shows: every category of the file, in order, as lists of [Emoji]. */
class EmojiData(val categories: Map<EmojiCategory, List<Emoji>>) {

    /** Every emoji of the file in one fixed order; indices into it are what [EmojiSupport] caches. */
    val flat: List<Emoji> by lazy { categories.values.flatten() }

    companion object {
        /** Reads the file format; unknown categories and malformed lines are skipped. */
        fun parse(lines: Sequence<String>): EmojiData {
            val result = LinkedHashMap<EmojiCategory, MutableList<Emoji>>()
            var current: MutableList<Emoji>? = null
            for (line in lines) {
                if (line.isEmpty() || line.startsWith("#")) continue
                if (line.startsWith("@ ")) {
                    val category = EmojiCategory.ofFileId(line.substring(2).trim())
                    current = category?.let { result.getOrPut(it) { ArrayList() } }
                    continue
                }
                val target = current ?: continue
                parseEmoji(line)?.let(target::add)
            }
            return EmojiData(result)
        }

        private fun parseEmoji(line: String): Emoji? {
            val parts = line.split('|')
            if (parts.size < 3) return null
            val text = fromHex(parts[0]) ?: return null
            val version = parts[1].toFloatOrNull() ?: return null
            val skins = if (parts[2].isEmpty()) emptyList() else parts[2].split(';').map { fromHex(it) ?: return null }
            return Emoji(text, version, skins)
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
