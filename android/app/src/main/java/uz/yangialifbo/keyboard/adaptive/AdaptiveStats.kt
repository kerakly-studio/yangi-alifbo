package uz.yangialifbo.keyboard.adaptive

/**
 * Debug counts for judging the language bias on a real phone: for the presses that fell on an
 * unclear line between two letter keys (within the bias's reach), how often a backspace followed
 * within [WINDOW_MS], split into those where the language changed the key and those where it did
 * not. Counts only, never a letter or a word. Pure Kotlin; [AdaptiveStatsPrefs] keeps it.
 */
class AdaptiveStats(private val clock: () -> Long = System::currentTimeMillis) {

    /** One group: presses and the ones followed by a quick backspace. */
    data class Group(val presses: Long = 0, val undone: Long = 0) {
        /** Percentage of presses followed by a backspace within the window, 0 without presses. */
        val undonePercent: Double get() = if (presses == 0L) 0.0 else 100.0 * undone / presses
    }

    data class Snapshot(
        /** Every letter press while the bias was on. */
        val letters: Long = 0,
        /** On an unclear line and the language changed the key. */
        val changed: Group = Group(),
        /** On an unclear line and the language did not change the key. */
        val kept: Group = Group(),
    )

    private var letters = 0L
    private var changed = Group()
    private var kept = Group()

    /** Which group the last press belongs to, until a backspace claims it or the window passes. */
    private var pending: Boolean? = null
    private var pendingAt = 0L

    fun snapshot() = Snapshot(letters, changed, kept)

    fun restore(s: Snapshot) {
        letters = s.letters
        changed = s.changed
        kept = s.kept
        pending = null
    }

    fun reset() = restore(Snapshot())

    /** A letter was typed; [ambiguous] and [changed] come from `KeyHitTester.lastBiasInfo`. */
    fun onLetter(ambiguous: Boolean, changed: Boolean) {
        letters++
        if (!ambiguous) {
            pending = null
            return
        }
        if (changed) this.changed = this.changed.copy(presses = this.changed.presses + 1)
        else kept = kept.copy(presses = kept.presses + 1)
        pending = changed
        pendingAt = clock()
    }

    /** Anything other than a letter press (space, enter, symbols): the last press can no longer be undone. */
    fun onOtherInput() {
        pending = null
    }

    /** Backspace: counts against the last press if it came within the window; once per press. */
    fun onBackspace() {
        val group = pending ?: return
        pending = null
        if (clock() - pendingAt > WINDOW_MS) return
        if (group) changed = changed.copy(undone = changed.undone + 1)
        else kept = kept.copy(undone = kept.undone + 1)
    }

    companion object {
        const val WINDOW_MS = 1_500L
    }
}
