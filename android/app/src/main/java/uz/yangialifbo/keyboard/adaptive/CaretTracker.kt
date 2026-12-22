package uz.yangialifbo.keyboard.adaptive

/**
 * Tells our own edits from changes made behind our back, by the caret positions the editor
 * reports (`onUpdateSelection`). Every edit the keyboard makes records where the caret should be
 * afterwards; an update that matches one of them is ours, anything else (a tap elsewhere, a paste,
 * another app writing) is [Update.EXTERNAL] and the word tracker has to resync. Pure Kotlin.
 *
 * The editor may report each edit separately, coalesce several, or send an update twice, so the
 * expected carets are kept in order and an update may consume several of them.
 */
class CaretTracker {

    enum class Update { OWN, EXTERNAL }

    /** The last caret the editor reported; -1 until the first report. */
    private var known = -1
    private val expected = ArrayDeque<Int>()

    /** Forget everything: new editor, new input session. [caret] is where it starts, or -1. */
    fun reset(caret: Int) {
        known = caret
        expected.clear()
    }

    /** Drops the expected carets: the last reported one is where the next edit starts. */
    fun settle() = expected.clear()

    /** The keyboard changed the text; the caret moves by [delta] units. */
    fun ownEdit(delta: Int) {
        val base = expected.lastOrNull() ?: known
        push(if (base == UNKNOWN || base < 0 || expected.lastOrNull() == UNKNOWN) UNKNOWN else base + delta)
    }

    /** The keyboard changed the text and where the caret ends up is not known (an editor action). */
    fun ownEditUnknown() = push(UNKNOWN)

    /** The editor reported the caret at [start] / [end]. */
    fun onUpdate(start: Int, end: Int): Update {
        if (start != end) {
            known = start
            expected.clear()
            return Update.EXTERNAL
        }
        val index = expected.indexOfFirst { it == start || it == UNKNOWN }
        val result = when {
            index >= 0 -> {
                repeat(index + 1) { expected.removeFirst() }
                Update.OWN
            }
            expected.isEmpty() && (known < 0 || start == known) -> Update.OWN
            else -> {
                expected.clear()
                Update.EXTERNAL
            }
        }
        known = start
        return result
    }

    private fun push(caret: Int) {
        expected.addLast(caret)
        // An editor that never reports (or reports late) must not make this grow without end.
        if (expected.size > CAPACITY) expected.removeFirst()
    }

    private companion object {
        const val UNKNOWN = Int.MIN_VALUE
        const val CAPACITY = 16
    }
}
