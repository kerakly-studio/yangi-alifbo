package uz.yangialifbo.keyboard.ime

/**
 * The "press `?123`, slide onto a symbol, lift" gesture of the iPhone keyboard: the
 * symbol page shows while the finger is down, the symbol under the finger is typed on
 * lift, and the keyboard goes back to the letters. A plain tap on `?123` is untouched
 * and keeps the symbol page open.
 *
 * Pure state, so the rules are unit tested; [KeyTouchHandler] feeds it the touches.
 */
class SymbolPeek {

    private enum class State { IDLE, CANDIDATE, PEEKING }

    private var state = State.IDLE

    /** True while the symbol page is shown only for this gesture. */
    val isPeeking: Boolean get() = state == State.PEEKING

    /** True while a press on `?123` may still turn into a peek. */
    val isCandidate: Boolean get() = state == State.CANDIDATE

    /**
     * A finger went down. Only the letter layer's `?123` is [eligible]: on a symbol
     * page the same key would switch to the other page, and that stays a plain tap.
     */
    fun begin(eligible: Boolean) {
        state = if (eligible) State.CANDIDATE else State.IDLE
    }

    /**
     * The finger moved. The symbol page opens once it has travelled at least
     * [travelled] >= [minTravel] and is over a key other than `?123`, so a sloppy tap
     * that drifts a little is still just a tap.
     *
     * @return true exactly once, when the symbol page must be mounted now.
     */
    fun onMove(travelled: Float, minTravel: Float, overOtherKey: Boolean): Boolean {
        if (state != State.CANDIDATE) return false
        if (travelled < minTravel || !overOtherKey) return false
        state = State.PEEKING
        return true
    }

    /** What to do when the finger lifts. */
    enum class Release {
        /** Not a peek: handle the touch as usual (a tap, a long press, ...). */
        NONE,

        /** Type the symbol under the finger, then go back to the letters. */
        TYPE_AND_RETURN,

        /** Nothing worth typing under the finger: just go back to the letters. */
        RETURN,
    }

    fun onRelease(overSymbol: Boolean): Release {
        val wasPeeking = isPeeking
        state = State.IDLE
        return when {
            !wasPeeking -> Release.NONE
            overSymbol -> Release.TYPE_AND_RETURN
            else -> Release.RETURN
        }
    }

    /** The gesture was cancelled; true when the letters must be put back. */
    fun cancel(): Boolean {
        val wasPeeking = isPeeking
        state = State.IDLE
        return wasPeeking
    }
}
