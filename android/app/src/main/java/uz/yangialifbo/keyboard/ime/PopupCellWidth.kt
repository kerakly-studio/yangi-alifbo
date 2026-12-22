package uz.yangialifbo.keyboard.ime

import kotlin.math.max
import kotlin.math.min

/**
 * Width of one cell of a long-press palette. Pure arithmetic, so the tablet cap is unit tested.
 *
 * A cell is as wide as the key it opens from (or, for a key with its own [scale], a share of a
 * one-unit key), never narrower than [MIN_WIDTH_ROWS] row heights, and never wider than [maxWidth]:
 * on a tablet a key is wide, and a palette of keys that wide only makes the finger travel.
 */
object PopupCellWidth {

    /** Smallest cell, in row heights. */
    const val MIN_WIDTH_ROWS = 0.8f

    fun of(keyWidth: Float, weight: Float, scale: Float, rowHeight: Float, maxWidth: Float): Int {
        val natural = if (scale != 1f) {
            // Relative to a one-unit key, not to this key (the comma is 1.25 units wide).
            keyWidth / weight * scale
        } else {
            max(keyWidth, rowHeight * MIN_WIDTH_ROWS)
        }
        return min(natural, maxWidth).toInt()
    }
}
