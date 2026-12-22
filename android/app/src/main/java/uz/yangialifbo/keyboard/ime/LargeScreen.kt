package uz.yangialifbo.keyboard.ime

import uz.yangialifbo.keyboard.model.ScreenClass

/**
 * Picks the [ScreenClass] and the width of the keyboard plate. Pure arithmetic with no Android
 * types, so the thresholds are unit tested; the same rules and numbers are planned for iOS
 * (IPAD_PLAN.md, section 3).
 *
 * Two measures, both in dp: the **width** of the keyboard view (a floating keyboard or a narrow
 * window is narrow whatever the device) and the **shortest side** of the screen (an 11 inch tablet
 * in landscape is wider than a 13 inch one in portrait, but it is still the smaller device).
 */
object LargeScreen {

    /** Below this width, or on a screen whose short side is below [MIN_TABLET_SHORT_DP], it is a phone. */
    const val MIN_TABLET_WIDTH_DP = 600f

    /** A phone in landscape is wide but short; a tablet has at least this on its short side (the `sw600dp` rule). */
    const val MIN_TABLET_SHORT_DP = 600f

    /** [ScreenClass.LARGE] needs both the view width and the screen's short side at least this wide. */
    const val LARGE_MIN_WIDTH_DP = 900f
    const val LARGE_MIN_SHORT_DP = 900f

    fun classify(widthDp: Float, shortestDp: Float): ScreenClass = when {
        widthDp < MIN_TABLET_WIDTH_DP || shortestDp < MIN_TABLET_SHORT_DP -> ScreenClass.PHONE
        widthDp >= LARGE_MIN_WIDTH_DP && shortestDp >= LARGE_MIN_SHORT_DP -> ScreenClass.LARGE
        else -> ScreenClass.MEDIUM
    }

    /** [classify] for a view [widthPx] wide at [density]; a phone while the view has no size yet. */
    fun classOfPx(widthPx: Float, density: Float, shortestDp: Float): ScreenClass =
        if (widthPx <= 0f || density <= 0f) ScreenClass.PHONE else classify(widthPx / density, shortestDp)

    /** Widest the keyboard may be, in dp; unlimited on a phone. */
    fun plateMaxWidthDp(screenClass: ScreenClass): Float = when (screenClass) {
        ScreenClass.PHONE -> Float.POSITIVE_INFINITY
        ScreenClass.MEDIUM -> TouchTuning.PLATE_MEDIUM_DP
        ScreenClass.LARGE -> TouchTuning.PLATE_LARGE_DP
    }

    /**
     * Width of the centred keyboard plate in pixels: the view width, narrowed to the class's maximum.
     * Exactly [widthPx] on a phone, so nothing changes there.
     */
    fun plateWidthPx(widthPx: Float, density: Float, shortestDp: Float): Float {
        if (widthPx <= 0f || density <= 0f) return widthPx
        return minOf(widthPx, plateMaxWidthDp(classOfPx(widthPx, density, shortestDp)) * density)
    }
}
