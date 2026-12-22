package uz.yangialifbo.keyboard.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Suggestions start on for a new install and off after an update; the value is written once. */
class SuggestionsDefaultTest {

    @Test
    fun aCleanInstallStartsWithSuggestionsOn() {
        assertEquals(true, KeyboardPrefs.initialSuggestions(emptySet(), updated = false))
    }

    @Test
    fun anUpdateStartsWithSuggestionsOffEvenWithNothingStored() {
        assertEquals(false, KeyboardPrefs.initialSuggestions(emptySet(), updated = true))
        assertEquals(false, KeyboardPrefs.initialSuggestions(setOf(KeyboardPrefs.KEY_HAPTICS), updated = true))
    }

    @Test
    fun oldPreferencesAloneMeanAnOldUser() {
        assertEquals(false, KeyboardPrefs.initialSuggestions(setOf(KeyboardPrefs.KEY_LAYOUT_VARIANT), updated = false))
    }

    @Test
    fun aStoredValueIsLeftAlone() {
        for (updated in listOf(false, true)) {
            assertNull(KeyboardPrefs.initialSuggestions(setOf(KeyboardPrefs.KEY_SUGGESTIONS), updated))
            assertNull(
                KeyboardPrefs.initialSuggestions(setOf(KeyboardPrefs.KEY_SUGGESTIONS, KeyboardPrefs.KEY_HAPTICS), updated),
            )
        }
    }
}
