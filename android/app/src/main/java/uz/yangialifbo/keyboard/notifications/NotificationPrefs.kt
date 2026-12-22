package uz.yangialifbo.keyboard.notifications

import android.content.Context

/**
 * Everything the notifications feature remembers, on this device only. Nothing here is
 * ever sent to the server: the read ids in particular stay local.
 */
class NotificationPrefs(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Ids the user has already seen. */
    var readIds: Set<String>
        get() = prefs.getStringSet(KEY_READ, emptySet()).orEmpty().toSet()
        set(value) = prefs.edit().putStringSet(KEY_READ, value.toSet()).apply()

    /** Last good response body, shown when the network fails. */
    var cachedJson: String?
        get() = prefs.getString(KEY_CACHE, null)
        set(value) = prefs.edit().putString(KEY_CACHE, value).apply()

    /** The home screen has been seen with the keyboard fully set up. */
    var setupDoneSeen: Boolean
        get() = prefs.getBoolean(KEY_SETUP_SEEN, false)
        set(value) = prefs.edit().putBoolean(KEY_SETUP_SEEN, value).apply()

    var promptShownCount: Int
        get() = prefs.getInt(KEY_PROMPT_COUNT, 0)
        set(value) = prefs.edit().putInt(KEY_PROMPT_COUNT, value).apply()

    var promptLastShownMillis: Long
        get() = prefs.getLong(KEY_PROMPT_LAST, 0L)
        set(value) = prefs.edit().putLong(KEY_PROMPT_LAST, value).apply()

    /** The system permission dialog has been requested at least once. */
    var systemDialogAsked: Boolean
        get() = prefs.getBoolean(KEY_SYSTEM_ASKED, false)
        set(value) = prefs.edit().putBoolean(KEY_SYSTEM_ASKED, value).apply()

    /** Debug builds only: read the real notifications API instead of the bundled sample. */
    var debugUseRealApi: Boolean
        get() = prefs.getBoolean(KEY_DEBUG_API, false)
        set(value) = prefs.edit().putBoolean(KEY_DEBUG_API, value).apply()

    private companion object {
        const val KEY_DEBUG_API = "debug_use_real_api"
        const val FILE = "notifications"
        const val KEY_READ = "read_ids"
        const val KEY_CACHE = "cached_json"
        const val KEY_SETUP_SEEN = "setup_done_seen"
        const val KEY_PROMPT_COUNT = "prompt_shown_count"
        const val KEY_PROMPT_LAST = "prompt_last_shown"
        const val KEY_SYSTEM_ASKED = "system_dialog_asked"
    }
}
