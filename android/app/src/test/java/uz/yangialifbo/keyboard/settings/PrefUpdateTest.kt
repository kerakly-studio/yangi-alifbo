package uz.yangialifbo.keyboard.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

/** Which preference changes rebuild the keyboard, which only repaint it, which do neither. */
class PrefUpdateTest {

    /** Every `KEY_*` constant of [KeyboardPrefs], found by reflection so a new one cannot be missed. */
    private fun allKeys(): Set<String> =
        KeyboardPrefs::class.java.declaredFields
            .filter { it.name.startsWith("KEY_") && Modifier.isStatic(it.modifiers) }
            .map { it.get(null) as String }
            .toSet()

    @Test
    fun everyKeyBelongsToExactlyOneGroup() {
        val groups = listOf(KeyboardPrefs.REBUILD_KEYS, KeyboardPrefs.APPEARANCE_KEYS, KeyboardPrefs.FLAG_KEYS)
        val keys = allKeys()
        assertEquals(21, keys.size)
        assertTrue("a retired key is still in use", keys.none { it in KeyboardPrefs.RETIRED_KEYS })
        assertEquals(keys, groups.flatten().toSet())
        assertEquals("a key sits in two groups", keys.size, groups.sumOf { it.size })
    }

    @Test
    fun layoutKeysRebuildTheKeyboard() {
        for (key in listOf(
            KeyboardPrefs.KEY_NUMBER_ROW,
            KeyboardPrefs.KEY_LAYOUT_VARIANT,
            KeyboardPrefs.KEY_KEYBOARD_HEIGHT,
            KeyboardPrefs.KEY_ENABLED_LANGUAGES,
            KeyboardPrefs.KEY_ACTIVE_LANGUAGE,
        )) {
            assertEquals(key, PrefUpdate.REBUILD, KeyboardPrefs.updateFor(key))
        }
    }

    @Test
    fun lookKeysOnlyRepaint() {
        for (key in listOf(
            KeyboardPrefs.KEY_THEME_MODE,
            KeyboardPrefs.KEY_BG_MODE,
            KeyboardPrefs.KEY_BG_COLOR,
            KeyboardPrefs.KEY_BG_IMAGE_PATH,
            KeyboardPrefs.KEY_BG_DIM,
            KeyboardPrefs.KEY_KEY_STYLE,
            KeyboardPrefs.KEY_KEY_OPACITY,
        )) {
            assertEquals(key, PrefUpdate.APPEARANCE, KeyboardPrefs.updateFor(key))
        }
    }

    @Test
    fun feedbackKeysDoNotTouchTheViewAtAll() {
        assertEquals(PrefUpdate.FLAGS, KeyboardPrefs.updateFor(KeyboardPrefs.KEY_HAPTICS))
        assertEquals(PrefUpdate.FLAGS, KeyboardPrefs.updateFor(KeyboardPrefs.KEY_SOUND))
        assertEquals(PrefUpdate.FLAGS, KeyboardPrefs.updateFor(KeyboardPrefs.KEY_DOUBLE_SPACE_PERIOD))
    }

    @Test
    fun anUnknownOrMissingKeyTakesTheSafeFullRebuild() {
        assertEquals(PrefUpdate.REBUILD, KeyboardPrefs.updateFor(null))
        assertEquals(PrefUpdate.REBUILD, KeyboardPrefs.updateFor("some_future_key"))
        assertTrue(KeyboardPrefs.updateFor("") == PrefUpdate.REBUILD)
    }
}
