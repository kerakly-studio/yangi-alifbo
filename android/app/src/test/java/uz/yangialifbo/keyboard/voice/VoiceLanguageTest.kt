package uz.yangialifbo.keyboard.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import uz.yangialifbo.keyboard.model.LayoutVariant
import uz.yangialifbo.keyboard.model.Languages

class VoiceLanguageTest {
    @Test
    fun uzbekLatinLayoutsAskForLatin() {
        for (v in LayoutVariant.entries.filter { it != LayoutVariant.QWERTY_EN }) {
            assertEquals(v.id, "uz-Latn", VoiceLanguage.of(Languages.UZ_NEW.id, v))
        }
    }

    @Test
    fun theEnglishLayoutAsksForEnglish() {
        assertEquals("en", VoiceLanguage.of(Languages.UZ_NEW.id, LayoutVariant.QWERTY_EN))
    }

    @Test
    fun cyrillicAsksForCyrillicWhateverTheVariant() {
        for (v in LayoutVariant.entries) assertEquals("uz-Cyrl", VoiceLanguage.of("uz_cyrl", v))
    }

    @Test
    fun otherLanguagesHaveNoVoice() {
        assertNull(VoiceLanguage.of("ru", LayoutVariant.DEFAULT))
        assertNull(VoiceLanguage.of("ar", LayoutVariant.DEFAULT))
    }
}
