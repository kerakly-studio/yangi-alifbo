package uz.yangialifbo.keyboard.ime.hangul

/**
 * The Unicode Hangul syllable tables.
 *
 * A precomposed syllable is `0xAC00 + (initial * 21 + medial) * 28 + final`, so the
 * composer only ever needs these three ordered lists plus the two compound maps.
 */
internal object HangulTables {

    const val SYLLABLE_BASE = 0xAC00
    const val MEDIAL_COUNT = 21
    const val FINAL_COUNT = 28

    /** 19 leading consonants, in Unicode order. */
    val INITIALS = listOf(
        "ㄱ", "ㄲ", "ㄴ", "ㄷ", "ㄸ", "ㄹ", "ㅁ", "ㅂ", "ㅃ", "ㅅ",
        "ㅆ", "ㅇ", "ㅈ", "ㅉ", "ㅊ", "ㅋ", "ㅌ", "ㅍ", "ㅎ",
    )

    /** 21 vowels, in Unicode order. */
    val MEDIALS = listOf(
        "ㅏ", "ㅐ", "ㅑ", "ㅒ", "ㅓ", "ㅔ", "ㅕ", "ㅖ", "ㅗ", "ㅘ", "ㅙ",
        "ㅚ", "ㅛ", "ㅜ", "ㅝ", "ㅞ", "ㅟ", "ㅠ", "ㅡ", "ㅢ", "ㅣ",
    )

    /** 27 trailing consonants; index 0 is "no final". */
    val FINALS = listOf(
        "", "ㄱ", "ㄲ", "ㄳ", "ㄴ", "ㄵ", "ㄶ", "ㄷ", "ㄹ", "ㄺ", "ㄻ", "ㄼ", "ㄽ", "ㄾ",
        "ㄿ", "ㅀ", "ㅁ", "ㅂ", "ㅄ", "ㅅ", "ㅆ", "ㅇ", "ㅈ", "ㅊ", "ㅋ", "ㅌ", "ㅍ", "ㅎ",
    )

    /** Vowel pairs that merge into one medial, e.g. ㅗ + ㅏ = ㅘ. */
    val MEDIAL_PAIRS: Map<Pair<String, String>, String> = mapOf(
        ("ㅗ" to "ㅏ") to "ㅘ", ("ㅗ" to "ㅐ") to "ㅙ", ("ㅗ" to "ㅣ") to "ㅚ",
        ("ㅜ" to "ㅓ") to "ㅝ", ("ㅜ" to "ㅔ") to "ㅞ", ("ㅜ" to "ㅣ") to "ㅟ",
        ("ㅡ" to "ㅣ") to "ㅢ",
    )

    /** Consonant pairs that merge into one final, e.g. ㄱ + ㅅ = ㄳ. */
    val FINAL_PAIRS: Map<Pair<String, String>, String> = mapOf(
        ("ㄱ" to "ㅅ") to "ㄳ", ("ㄴ" to "ㅈ") to "ㄵ", ("ㄴ" to "ㅎ") to "ㄶ",
        ("ㄹ" to "ㄱ") to "ㄺ", ("ㄹ" to "ㅁ") to "ㄻ", ("ㄹ" to "ㅂ") to "ㄼ",
        ("ㄹ" to "ㅅ") to "ㄽ", ("ㄹ" to "ㅌ") to "ㄾ", ("ㄹ" to "ㅍ") to "ㄿ",
        ("ㄹ" to "ㅎ") to "ㅀ", ("ㅂ" to "ㅅ") to "ㅄ",
    )

    /** Splits a compound medial or final back into the two jamo it was typed from. */
    val SPLIT: Map<String, Pair<String, String>> =
        (MEDIAL_PAIRS + FINAL_PAIRS).entries.associate { (pair, merged) -> merged to pair }

    fun isVowel(jamo: String): Boolean = jamo in MEDIALS

    /** True when the jamo can start a syllable. */
    fun isInitial(jamo: String): Boolean = jamo in INITIALS

    /** True when the jamo can close a syllable. */
    fun isFinal(jamo: String): Boolean = jamo in FINALS && jamo.isNotEmpty()
}
