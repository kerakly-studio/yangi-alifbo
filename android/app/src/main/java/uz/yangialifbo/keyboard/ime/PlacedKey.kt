package uz.yangialifbo.keyboard.ime

import uz.yangialifbo.keyboard.model.Key

/**
 * A [Key] together with the pixel rectangle it occupies inside the keyboard view.
 *
 * @param inToolbar true for keys of the toolbar row, which get a stricter touch target
 *   (see [KeyHitTester]).
 */
data class PlacedKey(
    val key: Key,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val inToolbar: Boolean = false,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f

    /** Hit test with a small outward tolerance so edge keys stay comfortable. */
    fun contains(x: Float, y: Float, slop: Float = 0f): Boolean =
        x >= left - slop && x <= right + slop && y >= top - slop && y <= bottom + slop
}
