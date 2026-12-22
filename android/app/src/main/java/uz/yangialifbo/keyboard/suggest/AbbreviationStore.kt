package uz.yangialifbo.keyboard.suggest

import org.json.JSONArray
import org.json.JSONObject
import uz.yangialifbo.keyboard.adaptive.WordRules
import uz.yangialifbo.keyboard.clipboard.writeFileAtomically
import uz.yangialifbo.keyboard.model.Key.Companion.UZ_LOCALE
import java.io.File

/** One shortcut and the text it stands for, as the user wrote them. */
data class Abbreviation(val shortcut: String, val phrase: String)

/**
 * The user's own shortcuts ("salam" → "Assalomu alaykum"), kept in one JSON file apart from the
 * learned words, so clearing those never touches them. The list lives in memory as a map keyed by
 * [key]; [reloadIfChanged] picks up an edit made from the settings screen.
 */
class AbbreviationStore(
    private val file: File,
    private val writer: (File, String) -> Unit = ::writeFileAtomically,
) {
    private var items = LinkedHashMap<String, Abbreviation>()
    private var loadedStamp = Long.MIN_VALUE

    val size: Int @Synchronized get() = items.size

    /** The list, in the order it was written. */
    @Synchronized
    fun all(): List<Abbreviation> = items.values.toList()

    @Synchronized
    fun find(shortcut: String): Abbreviation? = items[key(shortcut)]

    /** Adds [entry], or replaces the one with the same key; [replacing] is the key of the entry being edited. */
    @Synchronized
    fun put(entry: Abbreviation, replacing: String? = null) {
        if (replacing != null) items.remove(key(replacing))
        items[key(entry.shortcut)] = entry
        save()
    }

    @Synchronized
    fun remove(shortcut: String) {
        if (items.remove(key(shortcut)) != null) save()
    }

    /** Reads the file again when it is not the one read last. */
    @Synchronized
    fun reloadIfChanged() {
        val stamp = if (file.exists()) file.lastModified() else -1L
        if (stamp == loadedStamp) return
        loadedStamp = stamp
        items = LinkedHashMap()
        if (stamp < 0) return
        for (entry in runCatching { parse(file.readText()) }.getOrDefault(emptyList())) items[key(entry.shortcut)] = entry
    }

    private fun save() {
        writer(file, serialize(items.values))
        loadedStamp = if (file.exists()) file.lastModified() else Long.MIN_VALUE
    }

    companion object {
        @Volatile
        private var shared: AbbreviationStore? = null

        /** The one store of this process, shared by the keyboard and the settings screen. */
        fun shared(context: android.content.Context): AbbreviationStore =
            shared ?: synchronized(this) {
                shared ?: AbbreviationStore(File(context.applicationContext.filesDir, FILE_NAME)).also { shared = it }
            }

        const val FILE_NAME = "abbreviations.json"
        const val MAX_SHORTCUT = 30
        const val MAX_PHRASE = 500

        /** The key a shortcut is compared by: lower case, one kind of apostrophe. */
        fun key(shortcut: String): String = Lexicon.key(shortcut).map { if (WordRules.isApostrophe(it.code)) WordRules.TUTUQ else it }.joinToString("")

        /** Why [shortcut] cannot be one, or null: letters and apostrophes only (the keyboard reads words, not digits), 1 to 30 long. */
        fun shortcutProblem(shortcut: String): Problem? = when {
            shortcut.isEmpty() || shortcut.length > MAX_SHORTCUT -> Problem.LENGTH
            shortcut.any { !it.isLetter() && !WordRules.isApostrophe(it.code) } -> Problem.CHARACTERS
            else -> null
        }

        fun phraseProblem(phrase: String): Problem? =
            if (phrase.isBlank() || phrase.length > MAX_PHRASE) Problem.PHRASE else null

        enum class Problem { LENGTH, CHARACTERS, PHRASE }

        /** [phrase] in the case [typed] was written: a leading capital makes the first letter big, nothing else changes. */
        fun cased(phrase: String, typed: String): String {
            val first = typed.firstOrNull() ?: return phrase
            if (!first.isUpperCase() || phrase.isEmpty()) return phrase
            return phrase.substring(0, 1).uppercase(UZ_LOCALE) + phrase.substring(1)
        }

        fun serialize(entries: Collection<Abbreviation>): String {
            val array = JSONArray()
            for (e in entries) array.put(JSONObject().put("shortcut", e.shortcut).put("phrase", e.phrase))
            return JSONObject().put("version", 1).put("items", array).toString()
        }

        fun parse(text: String): List<Abbreviation> {
            val array = JSONObject(text).optJSONArray("items") ?: return emptyList()
            val result = ArrayList<Abbreviation>()
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val s = o.optString("shortcut")
                val p = o.optString("phrase")
                if (shortcutProblem(s) == null && phraseProblem(p) == null) result += Abbreviation(s, p)
            }
            return result
        }
    }
}
