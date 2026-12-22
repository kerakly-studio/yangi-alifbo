package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The two-way mirror between our language and the system's subtype, and the end of the loop it could start. */
class SubtypeSyncTest {

    private val both = listOf("uz_new", "uz_cyrl")

    @Test
    fun onlyTheTwoUzbekLanguagesHaveASubtype() {
        assertEquals("lang=uz_new", SubtypeSync.extraFor("uz_new"))
        assertEquals("lang=uz_cyrl", SubtypeSync.extraFor("uz_cyrl"))
        assertNull(SubtypeSync.extraFor("ru"))
        assertEquals("uz_cyrl", SubtypeSync.languageIdFor("lang=uz_cyrl"))
        assertNull(SubtypeSync.languageIdFor("lang=other"))
        assertNull(SubtypeSync.languageIdFor(null))
    }

    @Test
    fun theSystemSwitcherMovesOurLanguage() {
        assertEquals("uz_cyrl", SubtypeSync.adopt("lang=uz_cyrl", "uz_new", both))
        assertEquals("uz_new", SubtypeSync.adopt("lang=uz_new", "uz_cyrl", both))
    }

    @Test
    fun theSystemCannotSwitchToALanguageThatIsNotEnabled() {
        assertNull(SubtypeSync.adopt("lang=uz_cyrl", "uz_new", listOf("uz_new")))
    }

    @Test
    fun aSubtypeOfTheLanguageAlreadyShownChangesNothing() {
        assertNull(SubtypeSync.adopt("lang=uz_new", "uz_new", both))
    }

    @Test
    fun aForeignSubtypeChangesNothing() {
        assertNull(SubtypeSync.adopt("something", "uz_new", both))
        assertNull(SubtypeSync.adopt(null, "uz_new", both))
    }

    @Test
    fun ourLanguageMovesTheSystemSubtype() {
        assertEquals("lang=uz_cyrl", SubtypeSync.push("uz_cyrl", "lang=uz_new"))
        assertEquals("lang=uz_new", SubtypeSync.push("uz_new", null))
    }

    @Test
    fun aLanguageWithoutASubtypeLeavesTheSystemAlone() {
        assertNull(SubtypeSync.push("ru", "lang=uz_new"))
    }

    @Test
    fun aSystemAlreadyInStepIsNotTouched() {
        assertNull(SubtypeSync.push("uz_cyrl", "lang=uz_cyrl"))
    }

    @Test
    fun noChangeEchoesBackAsAnother() {
        // The user taps our language key: we push, the system reports the subtype, adopting it is a no-op.
        var active = "uz_new"
        var system: String? = "lang=uz_new"
        active = "uz_cyrl"
        val pushed = SubtypeSync.push(active, system)
        assertEquals("lang=uz_cyrl", pushed)
        system = pushed
        assertNull(SubtypeSync.adopt(system, active, both))
        assertNull(SubtypeSync.push(active, system))

        // The user uses the system switcher: we adopt, then our push finds the system already there.
        system = "lang=uz_new"
        val adopted = SubtypeSync.adopt(system, active, both)
        assertEquals("uz_new", adopted)
        active = adopted!!
        assertNull(SubtypeSync.push(active, system))
    }

    @Test
    fun theHintAboutTheSystemSwitcherShowsUntilBothSubtypesAreOn() {
        assertEquals(false, SubtypeVisibility.bothEnabled(emptyList()))
        assertEquals(false, SubtypeVisibility.bothEnabled(listOf("lang=uz_new")))
        assertEquals(false, SubtypeVisibility.bothEnabled(listOf("lang=uz_cyrl", null)))
        assertEquals(true, SubtypeVisibility.bothEnabled(listOf("lang=uz_cyrl", "lang=uz_new")))
    }
}
