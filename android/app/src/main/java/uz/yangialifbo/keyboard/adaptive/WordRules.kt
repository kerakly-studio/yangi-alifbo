package uz.yangialifbo.keyboard.adaptive

/**
 * What counts as a word for "Aqlli bosish" (ADAPTIVE_TOUCH_PLAN.md, section 1). Pure rules,
 * shared by the tracker (what to learn) and the store (what a file may contain).
 */
object WordRules {

    const val MIN_LENGTH = 2
    const val MAX_LENGTH = 24

    /** The tutuq belgisi, U+02BC: the one apostrophe words are stored with. */
    const val TUTUQ = 'ʼ'

    /** Every apostrophe-like character a word may be typed with; all are stored as [TUTUQ]. */
    private const val APOSTROPHES = "'’‘ʻʼʽʹ´`"

    fun isApostrophe(c: Int): Boolean = c < 0x10000 && APOSTROPHES.indexOf(c.toChar()) >= 0

    /** A letter of the Latin script (the new Uzbek alphabet, with diacritics): never Cyrillic or Arabic. */
    fun isLatinLetter(c: Int): Boolean =
        Character.isLetter(c) && Character.UnicodeScript.of(c) == Character.UnicodeScript.LATIN

    /**
     * True for a word worth remembering: 2 to 24 characters, Latin letters and tutuq only
     * (no digits, no other scripts), tutuq only inside the word, and no letter four times in a
     * row (key mashing).
     */
    fun isStorable(word: String): Boolean {
        if (word.length < MIN_LENGTH || word.length > MAX_LENGTH) return false
        if (word.first() == TUTUQ || word.last() == TUTUQ) return false
        var run = 1
        for (i in word.indices) {
            val c = word[i]
            if (c == TUTUQ) {
                if (i > 0 && word[i - 1] == TUTUQ) return false
            } else if (!isLatinLetter(c.code) || Character.isUpperCase(c)) {
                return false
            }
            if (i > 0 && word[i] == word[i - 1]) {
                run++
                if (run >= 4) return false
            } else {
                run = 1
            }
        }
        return true
    }
}
