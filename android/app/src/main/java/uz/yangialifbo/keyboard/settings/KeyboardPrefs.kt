package uz.yangialifbo.keyboard.settings

import android.content.Context
import android.content.SharedPreferences
import uz.yangialifbo.keyboard.model.KeyboardLanguage
import uz.yangialifbo.keyboard.model.Languages
import uz.yangialifbo.keyboard.model.LayoutVariant

/**
 * Typed wrapper over the single preference file shared by the host app and the IME.
 *
 * The file name and the key names are identical on iOS (an App Group `UserDefaults`
 * suite), so the two platforms can be kept in sync by inspection.
 */
class KeyboardPrefs(context: Context) {

    private val appContext: Context = context.applicationContext

    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    /** Light vibration on every key press. */
    var hapticsEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTICS, DEFAULT_HAPTICS)
        set(value) = prefs.edit().putBoolean(KEY_HAPTICS, value).apply()

    /** Audible click on every key press. */
    var soundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND, DEFAULT_SOUND)
        set(value) = prefs.edit().putBoolean(KEY_SOUND, value).apply()

    /** A second space right after the first types a period (the iPhone habit). */
    var doubleSpacePeriodEnabled: Boolean
        get() = prefs.getBoolean(KEY_DOUBLE_SPACE_PERIOD, DEFAULT_DOUBLE_SPACE_PERIOD)
        set(value) = prefs.edit().putBoolean(KEY_DOUBLE_SPACE_PERIOD, value).apply()

    /**
     * "Aqlli bosish": the boundary between two letter keys follows the word being typed, and the
     * words typed are learned (on this device only). Off in release builds for now.
     */
    var adaptiveTouchEnabled: Boolean
        get() = prefs.getBoolean(KEY_ADAPTIVE_TOUCH, DEFAULT_ADAPTIVE_TOUCH)
        set(value) = prefs.edit().putBoolean(KEY_ADAPTIVE_TOUCH, value).apply()

    /** Word completions and next words in the toolbar. */
    var suggestionsEnabled: Boolean
        get() = prefs.getBoolean(KEY_SUGGESTIONS, DEFAULT_SUGGESTIONS)
        set(value) = prefs.edit().putBoolean(KEY_SUGGESTIONS, value).apply()

    /**
     * Writes [suggestionsEnabled] once, on the first start of a version that has it: on for a new
     * install, off for someone updating, whose keyboard should not change shape by itself.
     * Has to run before anything else writes to the file.
     */
    fun settleSuggestionsDefault() {
        val info = appContext.packageManager.getPackageInfo(appContext.packageName, 0)
        val updated = info.firstInstallTime != info.lastUpdateTime
        initialSuggestions(prefs.all.keys, updated)?.let { suggestionsEnabled = it }
    }

    /**
     * Deletes keys no version reads any more, once: a no-op when none is stored. Runs after
     * [settleSuggestionsDefault], which has to see the file as the previous version left it.
     */
    fun dropRetiredKeys() {
        val stored = prefs.all.keys
        val retired = RETIRED_KEYS.filter { it in stored }
        if (retired.isEmpty()) return
        val edit = prefs.edit()
        retired.forEach(edit::remove)
        edit.apply()
    }

    /** The automatic replacement works only together with the suggestions. */
    val autoCorrectActive: Boolean get() = suggestionsEnabled && autoCorrectEnabled

    /** A separator puts the new-alphabet spelling in place of the old one (`sh` → `ş`). */
    var autoCorrectEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTOCORRECT, DEFAULT_AUTOCORRECT)
        set(value) = prefs.edit().putBoolean(KEY_AUTOCORRECT, value).apply()

    /** Debug: draw the touch zones over the keys, with the language's moved boundaries. */
    var adaptiveZonesVisible: Boolean
        get() = prefs.getBoolean(KEY_ADAPTIVE_ZONES, false)
        set(value) = prefs.edit().putBoolean(KEY_ADAPTIVE_ZONES, value).apply()

    /** Setting these to a new value tells the running keyboard to forget the learned words / the debug counts. */
    fun requestClearLearnedWords() = prefs.edit().putLong(KEY_ADAPTIVE_CLEAR, System.nanoTime()).apply()
    fun requestResetAdaptiveStats() = prefs.edit().putLong(KEY_ADAPTIVE_RESET_STATS, System.nanoTime()).apply()

    /** Keeps a permanent digit row above the letters. */
    var numberRowEnabled: Boolean
        get() = prefs.getBoolean(KEY_NUMBER_ROW, DEFAULT_NUMBER_ROW)
        set(value) = prefs.edit().putBoolean(KEY_NUMBER_ROW, value).apply()

    /** Which of the five Uzbek-new key arrangements the keyboard mounts. */
    var layoutVariant: LayoutVariant
        get() = LayoutVariant.fromId(prefs.getString(KEY_LAYOUT_VARIANT, LayoutVariant.DEFAULT.id))
        set(value) = prefs.edit().putString(KEY_LAYOUT_VARIANT, value.id).apply()

    /** Row height preset. */
    var keyboardHeight: KeyboardHeight
        get() = KeyboardHeight.fromId(prefs.getString(KEY_KEYBOARD_HEIGHT, KeyboardHeight.DEFAULT.id))
        set(value) = prefs.edit().putString(KEY_KEYBOARD_HEIGHT, value.id).apply()

    /** Ordered list the globe key cycles through; never empty. */
    var enabledLanguages: List<KeyboardLanguage>
        get() = Languages.parseList(prefs.getString(KEY_ENABLED_LANGUAGES, null))
        set(value) = prefs.edit().putString(KEY_ENABLED_LANGUAGES, Languages.joinList(value)).apply()

    /** Last language used; clamped to [enabledLanguages] on read. */
    var activeLanguage: KeyboardLanguage
        get() {
            val stored = Languages.byId(prefs.getString(KEY_ACTIVE_LANGUAGE, null))
            val enabled = enabledLanguages
            return if (stored in enabled) stored else enabled.first()
        }
        set(value) = prefs.edit().putString(KEY_ACTIVE_LANGUAGE, value.id).apply()

    /** Keyboard palette: follow the system, or pin light / dark. */
    var themeMode: ThemeMode
        get() = ThemeMode.fromId(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.id))
        set(value) = prefs.edit().putString(KEY_THEME_MODE, value.id).apply()

    /** What fills the keyboard behind the keys. */
    var backgroundMode: BackgroundMode
        get() = BackgroundMode.fromId(prefs.getString(KEY_BG_MODE, BackgroundMode.DEFAULT.id))
        set(value) = prefs.edit().putString(KEY_BG_MODE, value.id).apply()

    /** Flat background colour, used when [backgroundMode] is [BackgroundMode.COLOR]. */
    var backgroundColor: Int
        get() = prefs.getInt(KEY_BG_COLOR, DEFAULT_BG_COLOR)
        set(value) = prefs.edit().putInt(KEY_BG_COLOR, value).apply()

    /**
     * Absolute path of the background photo inside the app's own storage. The gallery
     * URI is never stored — an IME has no access to it.
     */
    var backgroundImagePath: String?
        get() = prefs.getString(KEY_BG_IMAGE_PATH, null)
        set(value) = prefs.edit().putString(KEY_BG_IMAGE_PATH, value).apply()

    /** Scrim strength over the photo, `0..80`. */
    var backgroundDim: Int
        get() = prefs.getInt(KEY_BG_DIM, DEFAULT_BG_DIM).coerceIn(MIN_DIM, MAX_DIM)
        set(value) = prefs.edit().putInt(KEY_BG_DIM, value.coerceIn(MIN_DIM, MAX_DIM)).apply()

    /** Key and label contrast over a custom background. */
    var keyStyle: KeyStyle
        get() = KeyStyle.fromId(prefs.getString(KEY_KEY_STYLE, KeyStyle.DEFAULT.id))
        set(value) = prefs.edit().putString(KEY_KEY_STYLE, value.id).apply()

    /** Key surface opacity in percent, `40..100`. Always 100 on the plain theme. */
    var keyOpacity: Int
        get() = if (backgroundMode == BackgroundMode.THEME) {
            FULL_OPACITY
        } else {
            prefs.getInt(KEY_KEY_OPACITY, DEFAULT_KEY_OPACITY).coerceIn(MIN_OPACITY, FULL_OPACITY)
        }
        set(value) = prefs.edit().putInt(KEY_KEY_OPACITY, value.coerceIn(MIN_OPACITY, FULL_OPACITY)).apply()

    /** Returns every background setting to its default, keeping the chosen palette. */
    fun resetBackground() {
        prefs.edit()
            .remove(KEY_BG_MODE)
            .remove(KEY_BG_COLOR)
            .remove(KEY_BG_IMAGE_PATH)
            .remove(KEY_BG_DIM)
            .remove(KEY_KEY_STYLE)
            .remove(KEY_KEY_OPACITY)
            .apply()
    }

    /** Registers [listener]; callers must unregister it to avoid leaking the IME view. */
    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(listener)

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)

    companion object {
        const val FILE_NAME = "uz.yangialifbo.keyboard_prefs"

        const val KEY_HAPTICS = "haptics_enabled"
        const val KEY_SOUND = "sound_enabled"
        const val KEY_NUMBER_ROW = "number_row_enabled"
        const val KEY_DOUBLE_SPACE_PERIOD = "double_space_period"
        const val KEY_ADAPTIVE_TOUCH = "adaptive_touch_enabled"
        const val KEY_ADAPTIVE_ZONES = "adaptive_zones_visible"
        const val KEY_ADAPTIVE_CLEAR = "adaptive_clear_requested"
        const val KEY_ADAPTIVE_RESET_STATS = "adaptive_reset_stats_requested"
        const val KEY_SUGGESTIONS = "suggestions_enabled"
        const val KEY_AUTOCORRECT = "autocorrect_enabled"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_LAYOUT_VARIANT = "layout_variant"
        const val KEY_KEYBOARD_HEIGHT = "keyboard_height"
        const val KEY_ENABLED_LANGUAGES = "enabled_languages"
        const val KEY_ACTIVE_LANGUAGE = "active_language"
        const val KEY_BG_MODE = "bg_mode"
        const val KEY_BG_COLOR = "bg_color"
        const val KEY_BG_IMAGE_PATH = "bg_image_path"
        const val KEY_BG_DIM = "bg_dim"
        const val KEY_KEY_STYLE = "key_style"
        const val KEY_KEY_OPACITY = "key_opacity"

        const val DEFAULT_HAPTICS = true
        const val DEFAULT_SOUND = false
        const val DEFAULT_NUMBER_ROW = false
        const val DEFAULT_DOUBLE_SPACE_PERIOD = true
        val DEFAULT_ADAPTIVE_TOUCH = uz.yangialifbo.keyboard.BuildConfig.DEBUG
        const val DEFAULT_SUGGESTIONS = true
        const val DEFAULT_AUTOCORRECT = true
        const val DEFAULT_BG_COLOR = 0xFF2E6BE6.toInt()
        const val DEFAULT_BG_DIM = 35
        const val DEFAULT_KEY_OPACITY = 85

        const val MIN_DIM = 0
        const val MAX_DIM = 80
        const val MIN_OPACITY = 40
        const val FULL_OPACITY = 100

        /**
         * What to write into [KEY_SUGGESTIONS]; null when it has a value. An earlier version ran
         * here if any other key is stored or the package was [updated] since its first install
         * (someone who never changed a setting has no keys).
         */
        fun initialSuggestions(storedKeys: Set<String>, updated: Boolean): Boolean? =
            if (KEY_SUGGESTIONS in storedKeys) null else storedKeys.isEmpty() && !updated

        /**
         * Keys that change what keys exist or how big they are: the keyboard is rebuilt
         * (rows, key sizes, the language flags that depend on the active language).
         */
        val REBUILD_KEYS: Set<String> = setOf(
            KEY_NUMBER_ROW,
            KEY_LAYOUT_VARIANT,
            KEY_KEYBOARD_HEIGHT,
            KEY_ENABLED_LANGUAGES,
            KEY_ACTIVE_LANGUAGE,
            KEY_SUGGESTIONS,
        )

        /** Keys that only change how the keyboard looks: palette, background and key paint. */
        val APPEARANCE_KEYS: Set<String> = setOf(
            KEY_THEME_MODE,
            KEY_BG_MODE,
            KEY_BG_COLOR,
            KEY_BG_IMAGE_PATH,
            KEY_BG_DIM,
            KEY_KEY_STYLE,
            KEY_KEY_OPACITY,
        )

        /** Keys the view or the input logic merely read on each press: on or off. */
        val FLAG_KEYS: Set<String> = setOf(
            KEY_HAPTICS,
            KEY_SOUND,
            KEY_DOUBLE_SPACE_PERIOD,
            KEY_ADAPTIVE_TOUCH,
            KEY_ADAPTIVE_ZONES,
            KEY_ADAPTIVE_CLEAR,
            KEY_ADAPTIVE_RESET_STATS,
            KEY_AUTOCORRECT,
        )

        /**
         * Keys an earlier version wrote and none reads now. `alphabet_variant` remembered the
         * arrangement the settings' "Yangi alifbo / Inglizcha QWERTY" toggle went back to; the
         * toggle is gone and `layout_variant` alone says what the keyboard shows.
         */
        val RETIRED_KEYS: Set<String> = setOf("alphabet_variant")

        /**
         * How much of the keyboard a change of [key] has to refresh. An unknown or
         * missing key (a cleared file, a key added later and not yet classified) takes
         * the full rebuild, which is always correct, just slower.
         */
        fun updateFor(key: String?): PrefUpdate = when (key) {
            in APPEARANCE_KEYS -> PrefUpdate.APPEARANCE
            in FLAG_KEYS -> PrefUpdate.FLAGS
            else -> PrefUpdate.REBUILD
        }
    }
}

/** The amount of work a preference change costs the keyboard, cheapest last. */
enum class PrefUpdate {
    /** Rows, key sizes and language flags are rebuilt, then everything repainted. */
    REBUILD,

    /** Palette and background are resolved again and repainted; the rows stay. */
    APPEARANCE,

    /** Only the feedback flags are re-read; nothing is rebuilt or repainted. */
    FLAGS,
}
