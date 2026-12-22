package uz.yangialifbo.keyboard.voice

import uz.yangialifbo.keyboard.model.LayoutVariant
import uz.yangialifbo.keyboard.model.Languages

/** Which language the recognizer is asked for, decided by the keyboard layout in use. */
object VoiceLanguage {
    const val UZ_LATIN = "uz-Latn"
    const val UZ_CYRILLIC = "uz-Cyrl"
    const val ENGLISH = "en"

    /**
     * The new Uzbek alphabet: Latin Uzbek, except the English layout (`qwerty_en`), which is for typing English.
     * Uzbek Cyrillic: Cyrillic Uzbek. Every other language has no voice (null): the model is Uzbek and English.
     */
    fun of(languageId: String, variant: LayoutVariant): String? = when (languageId) {
        Languages.UZ_NEW.id -> if (variant == LayoutVariant.QWERTY_EN) ENGLISH else UZ_LATIN
        "uz_cyrl" -> UZ_CYRILLIC
        else -> null
    }
}
