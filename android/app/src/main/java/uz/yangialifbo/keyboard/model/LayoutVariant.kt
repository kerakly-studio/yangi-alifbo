package uz.yangialifbo.keyboard.model

import androidx.annotation.StringRes
import uz.yangialifbo.keyboard.R

/**
 * The keyboard arrangements the user can pick from, stored verbatim in the
 * `layout_variant` preference and shared by name with iOS. The declaration order
 * is the order of the picker (LAYOUT_SPEC.md §2), the same on iOS.
 *
 * Two axes: the key order (classic Gboard, alphabet-adjacent or plain QWERTY) and
 * whether the two foreign letters `w` and `c` get their own keys.
 *
 * @param id value persisted in [uz.yangialifbo.keyboard.settings.KeyboardPrefs].
 * @param titleRes short Uzbek name shown in the host app.
 * @param descriptionRes one-line explanation shown under the name.
 * @param hasWc true when `w` and `c` are real keys. When false the keyboard carries
 *   28 letters and the `Ç -> c` / `V -> w` long-press rule applies, so URLs and email
 *   addresses can still be typed.
 */
enum class LayoutVariant(
    val id: String,
    @param:StringRes val titleRes: Int,
    @param:StringRes val descriptionRes: Int,
    val hasWc: Boolean,
) {
    /** QWERTY order, Uzbek letters only; the default (widest keys). */
    QWERTY_UZ("qwerty_uz", R.string.variant_qwerty_uz, R.string.variant_qwerty_uz_desc, false),

    /**
     * "Inglizcha (QWERTY)": the plain English arrangement with an apostrophe behind L; the new
     * letters are long presses on `s c g o`, and the suggestions rewrite `sh ch o' g'`. Android only.
     */
    QWERTY_EN("qwerty_en", R.string.variant_qwerty_en, R.string.variant_qwerty_en_desc, true),

    /** Gboard order with `w -> ş`, `c -> ç`, `oʻ -> ö`, `gʻ -> ğ`. */
    CLASSIC_UZ("classic_uz", R.string.variant_classic_uz, R.string.variant_classic_uz_desc, false),

    /** Each new letter sits next to its base letter; `w` and `c` are kept. */
    ALPHABET_WC("alphabet_wc", R.string.variant_alphabet_wc, R.string.variant_alphabet_wc_desc, true),

    /** Plain QWERTY with the new letters appended; `w` and `c` are kept. */
    QWERTY_WC("qwerty_wc", R.string.variant_qwerty_wc, R.string.variant_qwerty_wc_desc, true),

    /** Alphabet order, Uzbek letters only. */
    ALPHABET_UZ("alphabet_uz", R.string.variant_alphabet_uz, R.string.variant_alphabet_uz_desc, false),

    /** Pure alphabetical order, Uzbek letters only — the easiest to learn. */
    ABC_UZ("abc_uz", R.string.variant_abc_uz, R.string.variant_abc_uz_desc, false),

    /** Pure alphabetical order with `w` and `c` kept. */
    ABC_WC("abc_wc", R.string.variant_abc_wc, R.string.variant_abc_wc_desc, true),
    ;

    companion object {
        /** The variant used until the user picks another one: the one with the widest keys. */
        val DEFAULT: LayoutVariant = QWERTY_UZ

        /** Parses a stored id, falling back to [DEFAULT] for unknown values. */
        fun fromId(id: String?): LayoutVariant = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}
