package uz.yangialifbo.keyboard.voice

/** Word error rate with the normalisation used for the PoC table. */
object Wer {
    /** Lower case, apostrophe variants unified, punctuation removed, split on spaces. */
    fun words(s: String): List<String> =
        s.lowercase()
            .replace('ʻ', '\'').replace('ʼ', '\'').replace('’', '\'').replace('‘', '\'').replace('`', '\'').replace('´', '\'')
            .replace(Regex("[^\\p{L}\\p{N}']+"), " ")
            .trim().split(' ').filter { it.isNotEmpty() }

    /** Word-level Levenshtein distance. */
    fun distance(ref: List<String>, hyp: List<String>): Int {
        var prev = IntArray(hyp.size + 1) { it }
        for (i in 1..ref.size) {
            val cur = IntArray(hyp.size + 1)
            cur[0] = i
            for (j in 1..hyp.size) {
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (ref[i - 1] == hyp[j - 1]) 0 else 1)
            }
            prev = cur
        }
        return prev[hyp.size]
    }
}
