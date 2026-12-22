package uz.yangialifbo.keyboard.model.languages

import uz.yangialifbo.keyboard.model.KeyboardLanguage
import uz.yangialifbo.keyboard.model.LanguageLayout
import uz.yangialifbo.keyboard.model.Script

/**
 * Right-to-left languages. The key rows themselves are the standard national
 * arrangements and are *not* reversed — only the text direction is right to left, which
 * the editor handles. What the keyboard does flip is the caret keys and the paired
 * punctuation, see `RtlSupport`.
 */
object RtlLanguages {

    /**
     * Tashkil (harakat) diacritics offered on the `.` key for Arabic and Persian:
     * fatha, damma, kasra, sukun, shadda, then the three tanwin marks.
     */
    private val ARABIC_PERIOD_LONG_PRESS: List<String> =
        listOf("َ", "ُ", "ِ", "ْ", "ّ", "ً", "ٌ", "ٍ")

    /** Arabic punctuation offered on the `,` key: its own comma leads. */
    private val ARABIC_COMMA_LONG_PRESS: List<String> = listOf("،", "؛", "؟")

    val ALL: List<KeyboardLanguage> = listOf(
        // Standard Arabic (102-key) arrangement.
        KeyboardLanguage(
            id = "ar", nativeName = "العربية", spaceLabel = "ع",
            script = Script.ARABIC, isRtl = true,
            periodLongPress = ARABIC_PERIOD_LONG_PRESS,
            commaLongPress = ARABIC_COMMA_LONG_PRESS,
            layout = LanguageLayout(
                rows = listOf(
                    listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج", "د"),
                    listOf("ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك", "ط"),
                    listOf("ئ", "ء", "ؤ", "ر", "لا", "ى", "ة", "و", "ز", "ظ"),
                ),
                longPress = mapOf(
                    "ا" to listOf("أ", "إ", "آ", "ء"),
                    "ه" to listOf("ة"),
                    "و" to listOf("ؤ"),
                    "ي" to listOf("ى", "ئ"),
                    "ل" to listOf("لا", "لأ", "لإ"),
                ),
            ),
        ),
        // Standard Persian arrangement: چ, گ, پ and ی distinguish it from Arabic.
        KeyboardLanguage(
            id = "fa", nativeName = "فارسی", spaceLabel = "فا",
            script = Script.ARABIC, isRtl = true,
            periodLongPress = ARABIC_PERIOD_LONG_PRESS,
            commaLongPress = ARABIC_COMMA_LONG_PRESS,
            layout = LanguageLayout(
                rows = listOf(
                    listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج", "چ"),
                    listOf("ش", "س", "ی", "ب", "ل", "ا", "ت", "ن", "م", "ک", "گ"),
                    listOf("ظ", "ط", "ز", "ر", "ذ", "د", "پ", "و"),
                ),
                longPress = mapOf(
                    "ا" to listOf("آ", "أ", "إ"),
                    "ه" to listOf("ة"),
                    "و" to listOf("ؤ"),
                    "ی" to listOf("ي", "ئ"),
                    "ک" to listOf("ك"),
                ),
            ),
        ),
        // Standard Hebrew arrangement; the five final forms close the rows.
        KeyboardLanguage(
            id = "he", nativeName = "עברית", spaceLabel = "עב",
            script = Script.HEBREW, isRtl = true,
            layout = LanguageLayout(
                rows = listOf(
                    listOf("ק", "ר", "א", "ט", "ו", "ן", "ם", "פ"),
                    listOf("ש", "ד", "ג", "כ", "ע", "י", "ח", "ל", "ך", "ף"),
                    listOf("ז", "ס", "ב", "ה", "נ", "מ", "צ", "ת", "ץ"),
                ),
            ),
        ),
    )
}
