package uz.yangialifbo.keyboard.adaptive

import android.content.Context

/**
 * Debug numbers the keyboard leaves for the About screen (same app, another component): the
 * counts of [AdaptiveStats], how many words are learned and how long saving took. Counts and
 * times only, never a letter or a word. Used in debug builds.
 */
class AdaptiveDebugPrefs(context: Context) {

    private val prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    fun load(): AdaptiveStats.Snapshot = AdaptiveStats.Snapshot(
        letters = prefs.getLong("letters", 0),
        changed = AdaptiveStats.Group(prefs.getLong("changed", 0), prefs.getLong("changed_undone", 0)),
        kept = AdaptiveStats.Group(prefs.getLong("kept", 0), prefs.getLong("kept_undone", 0)),
    )

    var wordCount: Int
        get() = prefs.getInt("words", 0)
        private set(value) { prefs.edit().putInt("words", value).apply() }

    var lastSaveMicros: Long
        get() = prefs.getLong("save_last_us", -1)
        private set(value) { prefs.edit().putLong("save_last_us", value).apply() }

    var maxSaveMicros: Long
        get() = prefs.getLong("save_max_us", -1)
        private set(value) { prefs.edit().putLong("save_max_us", value).apply() }

    fun save(snapshot: AdaptiveStats.Snapshot, words: Int, lastSaveMicros: Long, maxSaveMicros: Long) {
        prefs.edit()
            .putLong("letters", snapshot.letters)
            .putLong("changed", snapshot.changed.presses)
            .putLong("changed_undone", snapshot.changed.undone)
            .putLong("kept", snapshot.kept.presses)
            .putLong("kept_undone", snapshot.kept.undone)
            .putInt("words", words)
            .putLong("save_last_us", lastSaveMicros)
            .putLong("save_max_us", maxSaveMicros)
            .apply()
    }

    fun resetStats() {
        prefs.edit().remove("letters").remove("changed").remove("changed_undone").remove("kept").remove("kept_undone")
            .remove("save_last_us").remove("save_max_us").apply()
    }

    companion object {
        const val FILE_NAME = "uz.yangialifbo.keyboard_adaptive_debug"
    }
}
