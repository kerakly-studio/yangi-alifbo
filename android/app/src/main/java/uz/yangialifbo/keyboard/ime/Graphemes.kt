package uz.yangialifbo.keyboard.ime

/**
 * Finds the last user-perceived character of a text, so one backspace removes a whole
 * emoji instead of one code point of it.
 *
 * Covers what a keyboard user actually types: variation selectors (`❤️`), skin tones
 * (`👍🏽`), keycaps (`1️⃣`), flags (two regional indicators, `🇺🇿`), tag flags (`🏴󠁧󠁢󠁥󠁮󠁧󠁿`)
 * and zero-width-joiner sequences between pictographs (`👨‍👩‍👧‍👦`, `🏳️‍🌈`). Everything else,
 * including combining diacritics and a joiner between letters (Persian), is one code
 * point, exactly as before.
 *
 * Written out here rather than taken from `BreakIterator`: the platform's rules differ
 * between Android versions, while a keyboard has to behave the same everywhere. Pure
 * Kotlin, so it is unit tested on the JVM.
 */
object Graphemes {

    private const val ZWJ = 0x200D

    /**
     * Length in UTF-16 units of the last grapheme of [text], or 0 when [text] is empty.
     * Pass a window long enough for the longest sequence; 48 units is plenty.
     */
    fun lastLength(text: CharSequence): Int {
        if (text.isEmpty()) return 0
        val cps = codePointsOf(text)
        var end = cps.size - 1

        if (isRegionalIndicator(cps[end])) {
            var run = 0
            while (end - run >= 0 && isRegionalIndicator(cps[end - run])) run++
            // Flags are pairs counted from the start of the run; an odd tail is alone.
            return unitsOf(cps, end - (if (run % 2 == 0) 1 else 0), end)
        }

        var start = end
        while (true) {
            var base = end
            while (base > 0 && isExtend(cps[base])) base--
            start = base
            // A joiner between two pictographs glues the previous one on.
            if (base >= 2 && cps[base - 1] == ZWJ && isPictographic(cps[base]) && endsWithPictograph(cps, base - 2)) {
                end = base - 2
                continue
            }
            break
        }
        return unitsOf(cps, start, cps.size - 1)
    }

    /** True when the element ending at [index] is a pictograph followed only by extenders. */
    private fun endsWithPictograph(cps: IntArray, index: Int): Boolean {
        var base = index
        while (base > 0 && isExtend(cps[base])) base--
        return isPictographic(cps[base])
    }

    private fun isExtend(cp: Int): Boolean =
        cp in 0xFE00..0xFE0F || // variation selectors
            cp in 0x1F3FB..0x1F3FF || // skin tones
            cp in 0xE0020..0xE007F || // tag characters of subdivision flags
            cp == 0x20E3 // combining enclosing keycap

    private fun isRegionalIndicator(cp: Int): Boolean = cp in 0x1F1E6..0x1F1FF

    private fun isPictographic(cp: Int): Boolean =
        cp in 0x1F000..0x1FAFF ||
            cp in 0x2600..0x27BF ||
            cp in 0x2190..0x21FF ||
            cp in 0x2300..0x23FF ||
            cp in 0x2B00..0x2BFF ||
            cp == 0x00A9 || cp == 0x00AE || cp == 0x203C || cp == 0x2049 ||
            cp == 0x2122 || cp == 0x2139 || cp == 0x3030 || cp == 0x303D ||
            cp == 0x3297 || cp == 0x3299

    private fun codePointsOf(text: CharSequence): IntArray {
        // A window cut in the middle of a surrogate pair starts with a lone low half.
        val from = if (Character.isLowSurrogate(text[0])) 1 else 0
        val out = ArrayList<Int>(text.length)
        var i = from
        while (i < text.length) {
            val cp = Character.codePointAt(text, i)
            out += cp
            i += Character.charCount(cp)
        }
        return out.toIntArray()
    }

    private fun unitsOf(cps: IntArray, from: Int, to: Int): Int {
        var units = 0
        for (i in from..to) units += Character.charCount(cps[i])
        return units
    }
}
