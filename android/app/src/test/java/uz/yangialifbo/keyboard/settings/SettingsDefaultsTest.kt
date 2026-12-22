package uz.yangialifbo.keyboard.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The preference contract shared verbatim with iOS (LAYOUT_SPEC.md section 5). */
class SettingsDefaultsTest {

    @Test
    fun preferenceKeysAreTheOnesTheSpecNames() {
        assertEquals("uz.yangialifbo.keyboard_prefs", KeyboardPrefs.FILE_NAME)
        assertEquals("haptics_enabled", KeyboardPrefs.KEY_HAPTICS)
        assertEquals("sound_enabled", KeyboardPrefs.KEY_SOUND)
        assertEquals("number_row_enabled", KeyboardPrefs.KEY_NUMBER_ROW)
        assertEquals("theme_mode", KeyboardPrefs.KEY_THEME_MODE)
        assertEquals("layout_variant", KeyboardPrefs.KEY_LAYOUT_VARIANT)
        assertEquals("keyboard_height", KeyboardPrefs.KEY_KEYBOARD_HEIGHT)
        assertEquals("enabled_languages", KeyboardPrefs.KEY_ENABLED_LANGUAGES)
        assertEquals("active_language", KeyboardPrefs.KEY_ACTIVE_LANGUAGE)
        assertEquals("bg_mode", KeyboardPrefs.KEY_BG_MODE)
        assertEquals("bg_color", KeyboardPrefs.KEY_BG_COLOR)
        assertEquals("bg_image_path", KeyboardPrefs.KEY_BG_IMAGE_PATH)
        assertEquals("bg_dim", KeyboardPrefs.KEY_BG_DIM)
        assertEquals("key_style", KeyboardPrefs.KEY_KEY_STYLE)
        assertEquals("key_opacity", KeyboardPrefs.KEY_KEY_OPACITY)
    }

    @Test
    fun defaultsMatchTheSpec() {
        assertTrue(KeyboardPrefs.DEFAULT_HAPTICS)
        assertTrue(!KeyboardPrefs.DEFAULT_SOUND)
        // The number row ships off: digit hints on the top letter row instead.
        assertTrue(!KeyboardPrefs.DEFAULT_NUMBER_ROW)
        assertTrue(KeyboardPrefs.DEFAULT_DOUBLE_SPACE_PERIOD)
        assertEquals("double_space_period", KeyboardPrefs.KEY_DOUBLE_SPACE_PERIOD)
        assertEquals(35, KeyboardPrefs.DEFAULT_BG_DIM)
        assertEquals(85, KeyboardPrefs.DEFAULT_KEY_OPACITY)
        assertEquals(0, KeyboardPrefs.MIN_DIM)
        assertEquals(80, KeyboardPrefs.MAX_DIM)
        assertEquals(40, KeyboardPrefs.MIN_OPACITY)
        assertEquals(100, KeyboardPrefs.FULL_OPACITY)
    }

    @Test
    fun keyboardHeightHasFourPresetsAndNormalIsTheDefault() {
        assertEquals(4, KeyboardHeight.entries.size)
        assertEquals(KeyboardHeight.NORMAL, KeyboardHeight.DEFAULT)
        assertEquals(listOf("compact", "normal", "tall", "xtall"), KeyboardHeight.entries.map { it.id })
        assertEquals(KeyboardHeight.NORMAL, KeyboardHeight.fromId(null))
        assertEquals(KeyboardHeight.NORMAL, KeyboardHeight.fromId("huge"))
        for (height in KeyboardHeight.entries) {
            assertEquals(height, KeyboardHeight.fromId(height.id))
            assertNotEquals("${height.id} dimen", 0, height.dimenRes)
        }
    }

    @Test
    fun backgroundModeDefaultsToTheTheme() {
        assertEquals(BackgroundMode.THEME, BackgroundMode.DEFAULT)
        assertEquals(listOf("theme", "color", "image"), BackgroundMode.entries.map { it.id })
        assertEquals(BackgroundMode.THEME, BackgroundMode.fromId("rainbow"))
        for (mode in BackgroundMode.entries) assertEquals(mode, BackgroundMode.fromId(mode.id))
    }

    @Test
    fun keyStyleDefaultsToAutoAndResolvesFromBrightness() {
        assertEquals(KeyStyle.AUTO, KeyStyle.DEFAULT)
        assertEquals(listOf("light", "dark", "auto"), KeyStyle.entries.map { it.id })
        // A bright background gets light keys with dark labels, a dark one the reverse.
        assertEquals(KeyStyle.LIGHT, KeyStyle.resolve(KeyStyle.AUTO, 0.9f))
        assertEquals(KeyStyle.DARK, KeyStyle.resolve(KeyStyle.AUTO, 0.1f))
        assertEquals(KeyStyle.LIGHT, KeyStyle.resolve(KeyStyle.AUTO, KeyStyle.MID_LUMINANCE))
        // An explicit choice is never overridden.
        assertEquals(KeyStyle.DARK, KeyStyle.resolve(KeyStyle.DARK, 0.9f))
        assertEquals(KeyStyle.LIGHT, KeyStyle.resolve(KeyStyle.LIGHT, 0.1f))
    }

    @Test
    fun themeModeDefaultsToFollowingTheSystem() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromId(null))
        assertEquals(listOf("system", "light", "dark"), ThemeMode.entries.map { it.id })
    }
}
