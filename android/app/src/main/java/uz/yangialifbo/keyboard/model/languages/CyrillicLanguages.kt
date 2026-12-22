package uz.yangialifbo.keyboard.model.languages

import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.model.KeyboardLanguage
import uz.yangialifbo.keyboard.model.LanguageLayout
import uz.yangialifbo.keyboard.model.Script

/**
 * Cyrillic languages. Ukrainian, Belarusian, Bulgarian and Serbian use their own
 * national arrangements; the Turkic and Iranian Cyrillic languages use the ЙЦУКЕН base
 * with their extra letters on long press, which is what mobile keyboards do because a
 * phone row cannot hold 35 keys. See android/LANGUAGES.md.
 */
object CyrillicLanguages {

    private val JCUKEN_1 =
        listOf("й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х", "ъ")
    private val JCUKEN_2 = listOf("ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж", "э")
    private val JCUKEN_3 = listOf("я", "ч", "с", "м", "и", "т", "ь", "б", "ю")

    private val RUSSIAN_EXTRAS = mapOf(
        "е" to listOf("ё"),
        "ь" to listOf("ъ"),
        "и" to listOf("й"),
    )

    private fun jcuken(extra: Map<String, List<String>>) =
        LanguageLayout(listOf(JCUKEN_1, JCUKEN_2, JCUKEN_3), RUSSIAN_EXTRAS + extra)

    val ALL: List<KeyboardLanguage> = listOf(
        KeyboardLanguage(
            id = "uz_cyrl",
            nativeName = "Ўзбекча",
            titleRes = R.string.language_uz_cyrl,
            spaceLabel = "ЎЗ",
            script = Script.CYRILLIC,
            layout = LanguageLayout(
                // The Russian rows with ъ taken off; the Uzbek letters sit in the toolbar.
                rows = listOf(JCUKEN_1 - "ъ", JCUKEN_2, JCUKEN_3),
                longPress = RUSSIAN_EXTRAS,
                toolbarLetters = listOf("ў", "қ", "ғ", "ҳ", "ъ"),
            ),
        ),
        KeyboardLanguage(
            id = "ru",
            nativeName = "Русский",
            titleRes = R.string.language_ru,
            spaceLabel = "RU",
            script = Script.CYRILLIC,
            layout = LanguageLayout(listOf(JCUKEN_1, JCUKEN_2, JCUKEN_3), RUSSIAN_EXTRAS),
        ),
        // Ukrainian national layout: ї closes the top row, і and є the home row.
        KeyboardLanguage(
            id = "uk", nativeName = "Українська", spaceLabel = "UK", script = Script.CYRILLIC,
            layout = LanguageLayout(
                rows = listOf(
                    listOf("й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х", "ї"),
                    listOf("ф", "і", "в", "а", "п", "р", "о", "л", "д", "ж", "є"),
                    listOf("я", "ч", "с", "м", "и", "т", "ь", "б", "ю"),
                ),
                longPress = mapOf("г" to listOf("ґ"), "і" to listOf("ї", "и")),
            ),
        ),
        // Belarusian national layout: ў replaces щ, і replaces и, ' replaces ъ.
        KeyboardLanguage(
            id = "be", nativeName = "Беларуская", spaceLabel = "BE", script = Script.CYRILLIC,
            layout = LanguageLayout(
                rows = listOf(
                    listOf("й", "ц", "у", "к", "е", "н", "г", "ш", "ў", "з", "х", "'"),
                    listOf("ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж", "э"),
                    listOf("я", "ч", "с", "м", "і", "т", "ь", "б", "ю"),
                ),
                longPress = mapOf("е" to listOf("ё")),
            ),
        ),
        // Bulgarian phonetic — the arrangement most Bulgarians use on a phone.
        KeyboardLanguage(
            id = "bg", nativeName = "Български", spaceLabel = "BG", script = Script.CYRILLIC,
            layout = LanguageLayout(
                rows = listOf(
                    listOf("я", "в", "е", "р", "т", "ъ", "у", "и", "о", "п", "ш", "щ"),
                    listOf("а", "с", "д", "ф", "г", "х", "й", "к", "л", "ю"),
                    listOf("з", "ь", "ц", "ж", "б", "н", "м", "ч"),
                ),
            ),
        ),
        // Serbian Cyrillic ЉЊЕРТЗ.
        KeyboardLanguage(
            id = "sr", nativeName = "Српски", spaceLabel = "SR", script = Script.CYRILLIC,
            layout = LanguageLayout(
                rows = listOf(
                    listOf("љ", "њ", "е", "р", "т", "з", "у", "и", "о", "п", "ш", "ђ"),
                    listOf("а", "с", "д", "ф", "г", "х", "ј", "к", "л", "ч", "ћ"),
                    listOf("ж", "џ", "ц", "в", "б", "н", "м"),
                ),
            ),
        ),
        KeyboardLanguage(
            id = "kk", nativeName = "Қазақша", spaceLabel = "KK", script = Script.CYRILLIC,
            layout = jcuken(
                mapOf(
                    "а" to listOf("ә"), "г" to listOf("ғ"), "к" to listOf("қ"),
                    "н" to listOf("ң"), "о" to listOf("ө"), "у" to listOf("ұ", "ү"),
                    "ы" to listOf("і"), "х" to listOf("һ"),
                ),
            ),
        ),
        KeyboardLanguage(
            id = "ky", nativeName = "Кыргызча", spaceLabel = "KY", script = Script.CYRILLIC,
            layout = jcuken(
                mapOf("н" to listOf("ң"), "о" to listOf("ө"), "у" to listOf("ү")),
            ),
        ),
        KeyboardLanguage(
            id = "tg", nativeName = "Тоҷикӣ", spaceLabel = "TG", script = Script.CYRILLIC,
            layout = jcuken(
                mapOf(
                    "г" to listOf("ғ"), "и" to listOf("ӣ"), "к" to listOf("қ"),
                    "у" to listOf("ӯ"), "х" to listOf("ҳ"), "ч" to listOf("ҷ"),
                ),
            ),
        ),
        // Mongolian standard layout; е and щ, which the national layout keeps off the
        // letter block, sit on long press.
        KeyboardLanguage(
            id = "mn", nativeName = "Монгол", spaceLabel = "MN", script = Script.CYRILLIC,
            layout = LanguageLayout(
                rows = listOf(
                    listOf("ф", "ц", "у", "ж", "э", "н", "г", "ш", "ү", "з", "к", "ъ"),
                    listOf("й", "ы", "б", "ө", "а", "х", "р", "о", "л", "д", "п"),
                    listOf("я", "ч", "ё", "с", "м", "и", "т", "ь", "в", "ю"),
                ),
                longPress = mapOf("э" to listOf("е"), "ш" to listOf("щ")),
            ),
        ),
    )
}
