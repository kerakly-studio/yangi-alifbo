package uz.yangialifbo.keyboard.model

import androidx.annotation.StringRes

/**
 * One entry of the language catalogue — plain data, so adding a language is a single
 * row in [Languages] and nothing in the keyboard has to change.
 *
 * @param id value persisted in `enabled_languages` / `active_language`, identical on iOS.
 * @param nativeName the language's own name in its own script ("Türkçe", "العربية", "한국어").
 * @param titleRes localized name, when the app ships one; `0` falls back to [nativeName].
 * @param spaceLabel short code drawn on the space bar.
 * @param script the writing system, see [Script].
 * @param isRtl true for right-to-left scripts; mirrors the caret keys and the brackets.
 * @param hasVariants true only for `uz_new`, whose arrangements `layout_variant` picks.
 * @param usesHangul true for Korean, whose jamo are composed into syllables.
 * @param layout the rows; `null` only for [hasVariants] languages, which resolve per variant.
 * @param periodLongPress extra marks (Arabic and Persian: the tashkil) this language wants
 *   on the bottom row's punctuation key, after [commaLongPress]. Both empty (most
 *   languages) means "use [CommonKeys.COMMA_VARIANTS]".
 * @param commaLongPress this language's own comma marks, placed first on that key.
 */
data class KeyboardLanguage(
    val id: String,
    val nativeName: String,
    val spaceLabel: String,
    val script: Script,
    @param:StringRes val titleRes: Int = 0,
    val isRtl: Boolean = false,
    val hasVariants: Boolean = false,
    val usesHangul: Boolean = false,
    val layout: LanguageLayout? = null,
    val periodLongPress: List<String> = emptyList(),
    val commaLongPress: List<String> = emptyList(),
) {
    /** Letters this language can type, for the catalogue's integrity tests. */
    val letters: List<String> get() = layout?.letters.orEmpty()
}
