package uz.yangialifbo.keyboard.model.languages

import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.model.KeyboardLanguage
import uz.yangialifbo.keyboard.model.LanguageLayout
import uz.yangialifbo.keyboard.model.Script
import uz.yangialifbo.keyboard.model.UzAlphabet

/**
 * Latin-script languages. Each uses that language's own standard arrangement — QWERTY,
 * QWERTZ, AZERTY or the national variant — with the letters a layout cannot fit reached
 * by long press on their base letter. See android/LANGUAGES.md for the sources.
 */
object LatinLanguages {

    private val QWERTY_1 = listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
    private val QWERTY_2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
    private val QWERTY_3 = listOf("z", "x", "c", "v", "b", "n", "m")

    private fun qwerty(longPress: Map<String, List<String>> = emptyMap()) =
        LanguageLayout(listOf(QWERTY_1, QWERTY_2, QWERTY_3), longPress)

    val ALL: List<KeyboardLanguage> = listOf(
        KeyboardLanguage(
            id = "en",
            nativeName = "English",
            titleRes = R.string.language_en,
            spaceLabel = "EN",
            script = Script.LATIN,
            layout = qwerty(
                mapOf(
                    "a" to listOf("à", "á", "â", "ä", "å", "ã"),
                    "e" to listOf("è", "é", "ê", "ë"),
                    "i" to listOf("ì", "í", "î", "ï"),
                    "o" to listOf("ò", "ó", "ô", "ö", "õ", "ø"),
                    "u" to listOf("ù", "ú", "û", "ü"),
                    "c" to listOf("ç"),
                    "n" to listOf("ñ"),
                    "s" to listOf("ß", "ś", "š"),
                    "y" to listOf("ý", "ÿ"),
                    "z" to listOf("ž", "ź"),
                ),
            ),
        ),
        KeyboardLanguage(
            id = "kaa",
            nativeName = "Qaraqalpaqsha",
            titleRes = R.string.language_kaa,
            spaceLabel = "QQ",
            script = Script.LATIN,
            layout = LanguageLayout(
                rows = listOf(QWERTY_1, QWERTY_2 + UzAlphabet.TUTUQ, QWERTY_3),
                longPress = mapOf(
                    "a" to listOf("á"), "g" to listOf("ǵ"), "n" to listOf("ń"),
                    "o" to listOf("ó"), "u" to listOf("ú"), "i" to listOf("ı"),
                    "c" to listOf("ç"), "s" to listOf("ş"),
                    UzAlphabet.TUTUQ to listOf("'", "ʻ", "`", "\""),
                ),
            ),
        ),
        // Turkish Q layout: ı sits on the QWERTY `i` key, dotted i closes the home row.
        KeyboardLanguage(
            id = "tr", nativeName = "Türkçe", spaceLabel = "TR", script = Script.LATIN,
            layout = LanguageLayout(
                rows = listOf(
                    listOf("q", "w", "e", "r", "t", "y", "u", "ı", "o", "p", "ğ", "ü"),
                    listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ş", "i"),
                    listOf("z", "x", "c", "v", "b", "n", "m", "ö", "ç"),
                ),
            ),
        ),
        // German QWERTZ.
        KeyboardLanguage(
            id = "de", nativeName = "Deutsch", spaceLabel = "DE", script = Script.LATIN,
            layout = LanguageLayout(
                rows = listOf(
                    listOf("q", "w", "e", "r", "t", "z", "u", "i", "o", "p", "ü"),
                    listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ö", "ä"),
                    listOf("y", "x", "c", "v", "b", "n", "m"),
                ),
                longPress = mapOf("s" to listOf("ß")),
            ),
        ),
        // French AZERTY.
        KeyboardLanguage(
            id = "fr", nativeName = "Français", spaceLabel = "FR", script = Script.LATIN,
            layout = LanguageLayout(
                rows = listOf(
                    listOf("a", "z", "e", "r", "t", "y", "u", "i", "o", "p"),
                    listOf("q", "s", "d", "f", "g", "h", "j", "k", "l", "m"),
                    listOf("w", "x", "c", "v", "b", "n"),
                ),
                longPress = mapOf(
                    "a" to listOf("à", "â", "æ"), "e" to listOf("é", "è", "ê", "ë"),
                    "i" to listOf("î", "ï"), "o" to listOf("ô", "œ"),
                    "u" to listOf("ù", "û", "ü"), "c" to listOf("ç"), "y" to listOf("ÿ"),
                ),
            ),
        ),
        KeyboardLanguage(
            id = "es", nativeName = "Español", spaceLabel = "ES", script = Script.LATIN,
            layout = LanguageLayout(
                rows = listOf(QWERTY_1, QWERTY_2 + "ñ", QWERTY_3),
                longPress = mapOf(
                    "a" to listOf("á"), "e" to listOf("é"), "i" to listOf("í"),
                    "o" to listOf("ó"), "u" to listOf("ú", "ü"),
                ),
            ),
        ),
        KeyboardLanguage(
            id = "it", nativeName = "Italiano", spaceLabel = "IT", script = Script.LATIN,
            layout = qwerty(
                mapOf(
                    "a" to listOf("à"), "e" to listOf("è", "é"), "i" to listOf("ì"),
                    "o" to listOf("ò"), "u" to listOf("ù"),
                ),
            ),
        ),
        KeyboardLanguage(
            id = "pt", nativeName = "Português", spaceLabel = "PT", script = Script.LATIN,
            layout = LanguageLayout(
                rows = listOf(QWERTY_1, QWERTY_2 + "ç", QWERTY_3),
                longPress = mapOf(
                    "a" to listOf("á", "à", "â", "ã"), "e" to listOf("é", "ê"),
                    "i" to listOf("í"), "o" to listOf("ó", "ô", "õ"), "u" to listOf("ú"),
                ),
            ),
        ),
        KeyboardLanguage(
            id = "pl", nativeName = "Polski", spaceLabel = "PL", script = Script.LATIN,
            layout = qwerty(
                mapOf(
                    "a" to listOf("ą"), "c" to listOf("ć"), "e" to listOf("ę"),
                    "l" to listOf("ł"), "n" to listOf("ń"), "o" to listOf("ó"),
                    "s" to listOf("ś"), "z" to listOf("ż", "ź"),
                ),
            ),
        ),
        KeyboardLanguage(
            id = "ro", nativeName = "Română", spaceLabel = "RO", script = Script.LATIN,
            layout = qwerty(
                mapOf(
                    "a" to listOf("ă", "â"), "i" to listOf("î"),
                    "s" to listOf("ș"), "t" to listOf("ț"),
                ),
            ),
        ),
        // Azerbaijani national Latin layout.
        KeyboardLanguage(
            id = "az", nativeName = "Azərbaycan", spaceLabel = "AZ", script = Script.LATIN,
            layout = LanguageLayout(
                rows = listOf(
                    listOf("q", "ü", "e", "r", "t", "y", "u", "i", "o", "p", "ö", "ğ"),
                    listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ı", "ə"),
                    listOf("z", "x", "c", "v", "b", "n", "m", "ç", "ş"),
                ),
            ),
        ),
        KeyboardLanguage(
            id = "tk", nativeName = "Türkmençe", spaceLabel = "TM", script = Script.LATIN,
            layout = qwerty(
                mapOf(
                    "a" to listOf("ä"), "c" to listOf("ç"), "n" to listOf("ň"),
                    "o" to listOf("ö"), "u" to listOf("ü"), "y" to listOf("ý"),
                    "s" to listOf("ş"), "z" to listOf("ž"),
                ),
            ),
        ),
        KeyboardLanguage(
            id = "id", nativeName = "Indonesia", spaceLabel = "ID", script = Script.LATIN,
            layout = qwerty(),
        ),
        KeyboardLanguage(
            id = "sv", nativeName = "Svenska", spaceLabel = "SV", script = Script.LATIN,
            layout = LanguageLayout(
                rows = listOf(
                    QWERTY_1 + "å",
                    QWERTY_2 + listOf("ö", "ä"),
                    QWERTY_3,
                ),
            ),
        ),
        KeyboardLanguage(
            id = "vi", nativeName = "Tiếng Việt", spaceLabel = "VI", script = Script.LATIN,
            layout = qwerty(
                mapOf(
                    "a" to listOf("á", "à", "ả", "ã", "ạ", "ă", "â"),
                    "e" to listOf("é", "è", "ẻ", "ẽ", "ẹ", "ê"),
                    "i" to listOf("í", "ì", "ỉ", "ĩ", "ị"),
                    "o" to listOf("ó", "ò", "ỏ", "õ", "ọ", "ô", "ơ"),
                    "u" to listOf("ú", "ù", "ủ", "ũ", "ụ", "ư"),
                    "y" to listOf("ý", "ỳ", "ỷ", "ỹ", "ỵ"),
                    "d" to listOf("đ"),
                ),
            ),
        ),
    )
}
