package uz.yangialifbo.keyboard.model

/**
 * The single source of truth for the new Uzbek Latin alphabet and for the rows of all
 * five [LayoutVariant]s, copied verbatim from section 2 of LAYOUT_SPEC.md.
 *
 * 28 letters plus the tutuq belgisi:
 * `a b ç d e f g ğ h i j k l m n o ö p q r s ş t u v x y z` + `ʼ`
 *
 * The old alphabet maps onto it as `w -> ş`, `c -> ç`, `oʻ -> ö`, `gʻ -> ğ`. Two
 * variants additionally expose `w` and `c` as real keys; see [LayoutVariant.hasWc].
 */
object UzAlphabet {

    /**
     * Every letter of the alphabet in official order, lowercase.
     *
     * Note the collation: **Ç follows Ş**, it does not take C's old place.
     */
    val LETTERS: List<String> = listOf(
        "a", "b", "d", "e", "f", "g", "ğ", "h", "i", "j", "k", "l", "m", "n",
        "o", "ö", "p", "q", "r", "s", "ş", "ç", "t", "u", "v", "x", "y", "z",
    )

    /** The plain apostrophe of `qwerty_en`: English needs it as it is. */
    const val APOSTROPHE: String = "'"

    /** The apostrophe-like tutuq belgisi — a letter-grade character, not punctuation. */
    const val TUTUQ: String = "ʼ"

    /** Latin letters that only the `*_wc` variants put on a key of their own. */
    val FOREIGN_LETTERS: List<String> = listOf("c", "w")

    /** Old alphabet -> new alphabet substitutions, shown on the host app's info screen. */
    val OLD_TO_NEW: List<Pair<String, String>> = listOf(
        "w" to "ş",
        "c" to "ç",
        "oʻ" to "ö",
        "gʻ" to "ğ",
    )

    /** Long-press variants of the diacritic letters and the tutuq belgisi. */
    private val VARIANTS: Map<String, List<String>> = mapOf(
        "ö" to listOf("o", "ō", "ô"),
        "ğ" to listOf("g", "ģ"),
        "ş" to listOf("s", "ś"),
        "ç" to listOf("ć"),
        // Gboard-style quote family, slide-to-select; tutuq repeats the default tap
        // so a straight lift changes nothing, and sliding right walks the alternates.
        TUTUQ to CommonKeys.TUTUQ_QUOTE_FAMILY,
    )

    // region Variant rows — copied verbatim from LAYOUT_SPEC.md section 2.

    /** `classic_uz` — Gboard order, no `w` / `c`. */
    private val CLASSIC_UZ = listOf(
        listOf("q", "ş", "e", "r", "t", "y", "u", "i", "o", "p", "ö"),
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ğ", TUTUQ),
        listOf("z", "x", "ç", "v", "b", "n", "m"),
    )

    /** `alphabet_wc` — each new letter next to its base letter, with `w` and `c`. */
    private val ALPHABET_WC = listOf(
        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "ö", "p"),
        listOf("a", "s", "ş", "d", "f", "g", "ğ", "h", "j", "k", "l"),
        listOf("z", "x", "c", "ç", "v", "b", "n", "m", TUTUQ),
    )

    /** `qwerty_wc` — plain QWERTY with the new letters appended, with `w` and `c`. */
    private val QWERTY_WC = listOf(
        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p", "ö"),
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ğ", TUTUQ),
        listOf("z", "x", "c", "v", "b", "n", "m", "ş", "ç"),
    )

    /** `alphabet_uz` — alphabet order, Uzbek letters only. */
    private val ALPHABET_UZ = listOf(
        listOf("q", "e", "r", "t", "y", "u", "i", "o", "ö", "p"),
        listOf("a", "s", "ş", "d", "f", "g", "ğ", "h", "j", "k", "l"),
        listOf("z", "x", "ç", "v", "b", "n", "m", TUTUQ),
    )

    /**
     * `qwerty_uz` — QWERTY order, 26 letters on the rows, the default. `ö`, `ğ` and the
     * tutuq belgisi sit in the middle of the toolbar above them, so every letter key is
     * as wide as a key of a 10-letter row.
     */
    private val QWERTY_UZ = listOf(
        listOf("q", "ş", "e", "r", "t", "y", "u", "i", "o", "p"),
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
        listOf("z", "x", "ç", "v", "b", "n", "m"),
    )

    /** What `qwerty_uz` moves to the toolbar, left to right. */
    private val QWERTY_UZ_TOOLBAR = listOf("ö", "ğ", TUTUQ)

    /** The 9-letter second row is centred: half a key of blank on each side. */
    private val QWERTY_UZ_INDENTS = listOf(0f, 0.5f, 0f)

    /**
     * On `qwerty_uz` the top row has no spare corner for `ö` / `ğ`, so `o` and `g` carry
     * them as hints: `o` offers `ō ô 9 ö` with the `9` right above the key, `ö` to its
     * right and the other two to its left; `g` offers `ğ ģ`.
     */
    private val QWERTY_UZ_HINTS = mapOf("o" to "ö", "g" to "ğ")
    private val QWERTY_UZ_PINNED = mapOf(
        "o" to listOf("ō", "ô", "9", "ö"),
        "g" to listOf("ğ", "ģ"),
    )
    private val QWERTY_UZ_ANCHORS = mapOf("o" to 2)

    /** `abc_uz` — pure alphabetical order, Uzbek letters only. */
    private val ABC_UZ = listOf(
        listOf("a", "b", "d", "e", "f", "g", "ğ", "h", "i", "j"),
        listOf("k", "l", "m", "n", "o", "ö", "p", "q", "r", "s"),
        listOf("ş", "ç", "t", "u", "v", "x", "y", "z", TUTUQ),
    )

    /** `abc_wc` — official order; `c` and `w`, absent from the alphabet, sit by Ç and V. */
    private val ABC_WC = listOf(
        listOf("a", "b", "d", "e", "f", "g", "ğ", "h", "i", "j", "k"),
        listOf("l", "m", "n", "o", "ö", "p", "q", "r", "s", "ş", "ç"),
        listOf("c", "t", "u", "v", "w", "x", "y", "z", TUTUQ),
    )

    /**
     * `qwerty_en` — exactly Gboard's English rows. The apostrophe of `o'`, `g'` and `ma'no` is on the
     * symbol page (typing it goes back to the letters) and in the period key's palette.
     */
    private val QWERTY_EN = listOf(
        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
        listOf("z", "x", "c", "v", "b", "n", "m"),
    )

    /** On `qwerty_en` the new letters hide behind their old ones, shown as hints. */
    private val QWERTY_EN_HINTS = mapOf("o" to "ö", "g" to "ğ", "s" to "ş", "c" to "ç")
    private val QWERTY_EN_PINNED = mapOf(
        "o" to listOf("ō", "ô", "9", "ö"),
        "g" to listOf("ğ", "ģ"),
        "s" to listOf("ş", "ś"),
        "c" to listOf("ç", "ć"),
    )

    // endregion

    /**
     * The three letter rows of [variant], outer list top to bottom. Used both to build
     * the keyboard and to draw the previews in the host app.
     */
    fun rowsOf(variant: LayoutVariant): List<List<String>> = when (variant) {
        LayoutVariant.CLASSIC_UZ -> CLASSIC_UZ
        LayoutVariant.ALPHABET_WC -> ALPHABET_WC
        LayoutVariant.QWERTY_WC -> QWERTY_WC
        LayoutVariant.ALPHABET_UZ -> ALPHABET_UZ
        LayoutVariant.QWERTY_UZ -> QWERTY_UZ
        LayoutVariant.ABC_UZ -> ABC_UZ
        LayoutVariant.ABC_WC -> ABC_WC
        LayoutVariant.QWERTY_EN -> QWERTY_EN
    }

    /**
     * The rows and long-press table of [variant], ready for [LetterLayoutBuilder].
     *
     * On a variant without `w` / `c` keys the escape hatch is mandatory: `Ç` offers `c`
     * as its first option and `V` offers `w`, so `www.` and email addresses stay typable.
     */
    fun layoutFor(variant: LayoutVariant): LanguageLayout = LanguageLayout(
        rows = rowsOf(variant),
        longPress = VARIANTS,
        leadingLongPress = if (variant.hasWc) {
            emptyMap()
        } else {
            mapOf("ç" to listOf("c"), "v" to listOf("w"))
        },
        toolbarLetters = if (variant == LayoutVariant.QWERTY_UZ) QWERTY_UZ_TOOLBAR else emptyList(),
        phoneToolbarLetters = if (variant == LayoutVariant.QWERTY_UZ) QWERTY_UZ_TOOLBAR else emptyList(),
        // Both nine-letter second rows are centred, as on Gboard.
        indents = if (variant == LayoutVariant.QWERTY_UZ || variant == LayoutVariant.QWERTY_EN) QWERTY_UZ_INDENTS else emptyList(),
        hints = when (variant) {
            LayoutVariant.QWERTY_UZ -> QWERTY_UZ_HINTS
            LayoutVariant.QWERTY_EN -> QWERTY_EN_HINTS
            else -> emptyMap()
        },
        pinnedLongPress = when (variant) {
            LayoutVariant.QWERTY_UZ -> QWERTY_UZ_PINNED
            LayoutVariant.QWERTY_EN -> QWERTY_EN_PINNED
            else -> emptyMap()
        },
        // `o` is arranged the same on both QWERTY variants.
        pinnedAnchors = if (variant == LayoutVariant.QWERTY_UZ || variant == LayoutVariant.QWERTY_EN) {
            QWERTY_UZ_ANCHORS
        } else {
            emptyMap()
        },
    )

    /** Convenience used by the tests and the host app previews. */
    fun lettersLayout(variant: LayoutVariant, numberRow: Boolean): KeyboardLayout =
        LetterLayoutBuilder.build(layoutFor(variant), numberRow, Languages.UZ_NEW.spaceLabel)
}
