package uz.yangialifbo.keyboard.ime

/**
 * An opinion about where the boundary between two neighbouring letter keys should lie, used by
 * [KeyHitTester.resolve] (ADAPTIVE_TOUCH_PLAN.md, section 3). The hit tester asks only about
 * letter keys of the same row, never about shift, backspace, space and the like, and never in
 * the toolbar, and it bounds whatever it is told (see [TouchTuning.LANG_MAX_SHIFT] and
 * [TouchTuning.LANG_HARD_LIMIT]), so an implementation cannot move a boundary far.
 */
interface BoundaryBias {

    /** Called once at the start of every [KeyHitTester.resolve] that uses this bias. */
    fun begin() {}

    /**
     * How far, in pixels, the boundary between [left] and [right] moves to the right (negative:
     * to the left). Positive means the left key is the likelier one, so it grows. `0f` (or NaN)
     * means no opinion and leaves the boundary exactly where it is. Called at most twice per touch.
     */
    fun shift(left: PlacedKey, right: PlacedKey): Float
}
