package uz.yangialifbo.keyboard.ime

import kotlin.math.abs

/**
 * Tracks whether a finger has travelled since a long-press palette opened, and decides
 * what lifting it means. Pure logic, so the rule is unit tested.
 *
 * A still finger on an ordinary key keeps the entry that was above it when the palette opened (the first one: `Ç` -> `c`). On a
 * pinnable palette (the toolbar's emoji key) a still finger instead leaves the palette
 * open, exactly as a plain tap does, and only a finger that slid picks an entry.
 */
class PaletteDrag {

    private var anchorX = 0f
    private var anchorY = 0f

    /** True once the finger has moved further than the threshold; stays true. */
    var moved: Boolean = false
        private set

    /** Starts tracking from the point where the palette opened. */
    fun start(x: Float, y: Float) {
        anchorX = x
        anchorY = y
        moved = false
    }

    /** Feeds a position; returns [moved]. */
    fun update(x: Float, y: Float, threshold: Float): Boolean {
        if (abs(x - anchorX) > threshold || abs(y - anchorY) > threshold) moved = true
        return moved
    }

    /** What lifting the finger does to the palette. */
    enum class Release {
        /** Type the selected entry and close the palette. */
        COMMIT,

        /** Leave the palette open and wait for a tap on an entry. */
        PIN,
    }

    fun releaseAction(pinnable: Boolean): Release =
        if (pinnable && !moved) Release.PIN else Release.COMMIT
}
