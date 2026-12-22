package uz.yangialifbo.keyboard.suggest

import uz.yangialifbo.keyboard.adaptive.WordRules

/**
 * Rewrites a word typed in the old Latin habits into the new Uzbek alphabet:
 * `o'`→`ö`, `g'`→`ğ`, `sh`→`ş`, `ch`→`ç`, any other apostrophe → the tutuq belgisi (`ʼ`).
 * `ng` stays. The case follows the first letter of each pair (`Sh`, `SH` → `Ş`).
 *
 * The same rules build the lexicon (`tools/lexicon/build.py`). Whether the result may replace
 * what was typed is not decided here, see [SuggestionEngine.correction].
 */
object UzTransliterator {

    fun convert(word: String): String {
        val out = StringBuilder(word.length)
        var i = 0
        while (i < word.length) {
            val c = word[i]
            val next = word.getOrNull(i + 1)
            val pair: Char? = when {
                next == null -> null
                WordRules.isApostrophe(next.code) -> when (c) {
                    'o' -> 'ö'
                    'O' -> 'Ö'
                    'g' -> 'ğ'
                    'G' -> 'Ğ'
                    else -> null
                }
                next == 'h' || next == 'H' -> when (c) {
                    's' -> 'ş'
                    'S' -> 'Ş'
                    'c' -> 'ç'
                    'C' -> 'Ç'
                    else -> null
                }
                else -> null
            }
            when {
                pair != null -> {
                    out.append(pair)
                    i += 2
                }
                // An apostrophe is a tutuq belgisi only behind a letter; in front of a word it is a quote.
                WordRules.isApostrophe(c.code) && i > 0 && word[i - 1].isLetter() -> {
                    out.append(WordRules.TUTUQ)
                    i++
                }
                else -> {
                    out.append(c)
                    i++
                }
            }
        }
        return out.toString()
    }
}
