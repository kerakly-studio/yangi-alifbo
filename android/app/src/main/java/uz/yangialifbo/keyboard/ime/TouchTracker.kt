package uz.yangialifbo.keyboard.ime

/**
 * The rules for several fingers on the keyboard at once (rollover). Same rules and the same
 * tests as the iOS `TouchTracker`.
 *
 * Pure: it knows pointer ids and an opaque key per pointer, nothing about Android, so the order
 * in which letters are typed is unit tested without a screen.
 *
 * - A plain key (letter, shift, space, enter) is typed when its finger lifts.
 * - When another finger lands while it is still down, it is typed **at that moment**, before the
 *   new finger does anything, so overlapping presses come out in the order they began.
 * - A touch doing something of its own (long-press palette, caret drag, backspace repeat, a
 *   language list) is *special*: another finger neither types it early nor cancels it.
 * - Every touch has its own state; none cancels another.
 */
class TouchTracker<K : Any> {

    /** Type [key] now. */
    data class Commit<K>(val id: Int, val key: K)

    private enum class Mode { PENDING, SPECIAL, DONE }

    private class Press<K>(var key: K?, var early: Boolean, var mode: Mode, val order: Int)

    private val presses = HashMap<Int, Press<K>>()
    private var counter = 0

    val hasSpecial: Boolean get() = presses.values.any { it.mode == Mode.SPECIAL }
    val isEmpty: Boolean get() = presses.isEmpty()

    private fun pendingIds(): List<Int> =
        presses.entries.filter { it.value.mode == Mode.PENDING }.sortedBy { it.value.order }.map { it.key }

    /**
     * A finger landed.
     *
     * @param key what is under it (null: nothing, tracked but never types).
     * @param early true when the key may be typed before its finger lifts.
     * @param special true when the key acts at once on its own (backspace, globe).
     */
    fun began(id: Int, key: K?, early: Boolean, special: Boolean = false): List<Commit<K>> {
        val out = ArrayList<Commit<K>>()
        for (other in pendingIds()) {
            if (other == id) continue
            val press = presses[other] ?: continue
            val pressKey = press.key ?: continue
            if (!press.early) continue
            press.mode = Mode.DONE
            out += Commit(other, pressKey)
        }
        counter++
        presses[id] = Press(key, early, if (special) Mode.SPECIAL else Mode.PENDING, counter)
        return out
    }

    /** The finger slid onto another key (only while nothing was typed for it). */
    fun moved(id: Int, key: K?, early: Boolean) {
        val press = presses[id] ?: return
        if (press.mode != Mode.PENDING) return
        press.key = key
        press.early = early
    }

    /** The touch started doing something of its own (palette opened, caret drag, peek …). */
    fun markSpecial(id: Int) {
        val press = presses[id] ?: return
        if (press.mode != Mode.DONE) press.mode = Mode.SPECIAL
    }

    /** The finger lifted. */
    fun ended(id: Int): List<Commit<K>> {
        val press = presses.remove(id) ?: return emptyList()
        val key = press.key
        return if (press.mode == Mode.PENDING && key != null) listOf(Commit(id, key)) else emptyList()
    }

    /** The system took the touch away: nothing is typed for it. */
    fun cancelled(id: Int) {
        presses.remove(id)
    }

    fun reset() = presses.clear()

    fun isTracking(id: Int): Boolean = presses.containsKey(id)

    /** True when the touch was already typed early (its lift must do nothing). */
    fun isDone(id: Int): Boolean = presses[id]?.mode == Mode.DONE
}
