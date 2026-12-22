package uz.yangialifbo.keyboard.model.languages

import uz.yangialifbo.keyboard.model.KeyboardLanguage
import uz.yangialifbo.keyboard.model.LanguageLayout
import uz.yangialifbo.keyboard.model.Script

/**
 * Scripts that are neither Latin, Cyrillic nor right-to-left: Greek, Georgian, Armenian
 * and Korean. Korean additionally runs its jamo through
 * [uz.yangialifbo.keyboard.ime.hangul.HangulComposer] to build syllables.
 */
object OtherScriptLanguages {

    val ALL: List<KeyboardLanguage> = listOf(
        // Standard Greek arrangement.
        KeyboardLanguage(
            id = "el", nativeName = "Ελληνικά", spaceLabel = "EL", script = Script.GREEK,
            layout = LanguageLayout(
                rows = listOf(
                    listOf("ς", "ε", "ρ", "τ", "υ", "θ", "ι", "ο", "π"),
                    listOf("α", "σ", "δ", "φ", "γ", "η", "ξ", "κ", "λ"),
                    listOf("ζ", "χ", "ψ", "ω", "β", "ν", "μ"),
                ),
                longPress = mapOf(
                    "α" to listOf("ά"), "ε" to listOf("έ"), "η" to listOf("ή"),
                    "ι" to listOf("ί", "ϊ"), "ο" to listOf("ό"),
                    "υ" to listOf("ύ", "ϋ"), "ω" to listOf("ώ"), "σ" to listOf("ς"),
                ),
            ),
        ),
        // Georgian, mapped onto the QWERTY positions as the national layout does; the
        // aspirated and ejective pairs sit on long press.
        KeyboardLanguage(
            id = "ka", nativeName = "ქართული", spaceLabel = "ქა", script = Script.GEORGIAN,
            layout = LanguageLayout(
                rows = listOf(
                    listOf("ქ", "წ", "ე", "რ", "ტ", "ყ", "უ", "ი", "ო", "პ"),
                    listOf("ა", "ს", "დ", "ფ", "გ", "ჰ", "ჯ", "კ", "ლ"),
                    listOf("ზ", "ხ", "ც", "ვ", "ბ", "ნ", "მ"),
                ),
                longPress = mapOf(
                    "გ" to listOf("ღ"), "ტ" to listOf("თ"), "ს" to listOf("შ"),
                    "დ" to listOf("ძ"), "წ" to listOf("ჭ"), "ც" to listOf("ჩ"),
                    "ჯ" to listOf("ჟ"),
                ),
            ),
        ),
        // Armenian phonetic, the arrangement used on phones; the remaining letters are
        // reached from their phonetic neighbour.
        KeyboardLanguage(
            id = "hy", nativeName = "Հայերեն", spaceLabel = "ՀԱ", script = Script.ARMENIAN,
            layout = LanguageLayout(
                rows = listOf(
                    listOf("ք", "ո", "ե", "ր", "տ", "ը", "ւ", "ի", "օ", "պ"),
                    listOf("ա", "ս", "դ", "ֆ", "գ", "հ", "յ", "կ", "լ"),
                    listOf("զ", "խ", "ց", "վ", "բ", "ն", "մ"),
                ),
                longPress = mapOf(
                    "ե" to listOf("է"), "տ" to listOf("թ"), "զ" to listOf("ժ"),
                    "ց" to listOf("ծ", "չ"), "դ" to listOf("ձ"), "գ" to listOf("ղ"),
                    "ս" to listOf("շ"), "ր" to listOf("ռ"), "պ" to listOf("փ"),
                    "կ" to listOf("ճ", "ջ"),
                ),
            ),
        ),
        // Korean Dubeolsik (2-set). Keys emit jamo; HangulComposer builds the syllables.
        KeyboardLanguage(
            id = "ko", nativeName = "한국어", spaceLabel = "한",
            script = Script.HANGUL, usesHangul = true,
            layout = LanguageLayout(
                rows = listOf(
                    listOf("ㅂ", "ㅈ", "ㄷ", "ㄱ", "ㅅ", "ㅛ", "ㅕ", "ㅑ", "ㅐ", "ㅔ"),
                    listOf("ㅁ", "ㄴ", "ㅇ", "ㄹ", "ㅎ", "ㅗ", "ㅓ", "ㅏ", "ㅣ"),
                    listOf("ㅋ", "ㅌ", "ㅊ", "ㅍ", "ㅠ", "ㅜ", "ㅡ"),
                ),
                longPress = mapOf(
                    "ㅂ" to listOf("ㅃ"), "ㅈ" to listOf("ㅉ"), "ㄷ" to listOf("ㄸ"),
                    "ㄱ" to listOf("ㄲ"), "ㅅ" to listOf("ㅆ"),
                    "ㅐ" to listOf("ㅒ"), "ㅔ" to listOf("ㅖ"),
                ),
            ),
        ),
    )
}
