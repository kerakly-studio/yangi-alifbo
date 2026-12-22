package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import uz.yangialifbo.keyboard.model.KeyboardLanguage
import uz.yangialifbo.keyboard.model.Languages

/** The globe key rotates only through the languages the user enabled. */
class LanguageSwitcherTest {

    private val three: List<KeyboardLanguage> = listOf(Languages.UZ_NEW, Languages.byId("ru"), Languages.byId("en"))

    @Test
    fun rotatesInTheUsersOwnOrderAndWrapsAround() {
        assertEquals(Languages.byId("ru"), LanguageSwitcher.next(three, Languages.UZ_NEW))
        assertEquals(Languages.byId("en"), LanguageSwitcher.next(three, Languages.byId("ru")))
        assertEquals(Languages.UZ_NEW, LanguageSwitcher.next(three, Languages.byId("en")))
    }

    @Test
    fun oneOrNoLanguageMeansThereIsNothingToRotateTo() {
        assertNull(LanguageSwitcher.next(listOf(Languages.UZ_NEW), Languages.UZ_NEW))
        assertNull(LanguageSwitcher.next(emptyList(), Languages.UZ_NEW))
    }

    @Test
    fun aLanguageThatWasJustDisabledFallsBackToTheFirstEnabledOne() {
        assertEquals(Languages.UZ_NEW, LanguageSwitcher.next(three, Languages.byId("kaa")))
    }
}
