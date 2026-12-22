package uz.yangialifbo.keyboard.ime

import uz.yangialifbo.keyboard.model.ScreenClass

/**
 * Sizes of the emoji and clipboard panels on a tablet (IPAD_PLAN.md, A5). The panels cover the
 * keys, so they sit in the same centred plate; a phone keeps its own numbers. Plain arithmetic, so
 * the numbers are unit tested.
 */
object PanelMetrics {

    /** Emoji cell width in dp: bigger on a tablet, where the keys are bigger too. */
    fun emojiCellDp(screen: ScreenClass): Int = if (screen == ScreenClass.PHONE) 42 else 54

    /** Emoji cell height in dp. */
    fun emojiCellHeightDp(screen: ScreenClass): Int = if (screen == ScreenClass.PHONE) 44 else 54

    /** The row of the emoji search field, at the top of the panel and of the search, in dp. */
    const val EMOJI_FIELD_DP = 40

    /**
     * How much taller the keyboard gets while the emoji panel is open: what a phone's strips above
     * the keys ([stripsPx]) lack to hold the search field, so the grid is never smaller than the keys.
     */
    fun emojiExtraHeightPx(screen: ScreenClass, stripsPx: Int, density: Float): Int =
        if (screen == ScreenClass.PHONE) ((EMOJI_FIELD_DP * density).toInt() - stripsPx).coerceAtLeast(0) else 0

    /** Emoji glyph size in sp. */
    fun emojiSizeSp(screen: ScreenClass): Float = if (screen == ScreenClass.PHONE) 26f else 32f

    /** How many emoji fit side by side in [contentWidthPx] (the panel without the empty sides). */
    fun emojiColumns(contentWidthPx: Int, cellPx: Float, min: Int): Int =
        (contentWidthPx / cellPx).toInt().coerceAtLeast(min)

    /** Clipboard entries side by side: long entries get a full line on a phone, two columns on a tablet. */
    fun clipboardColumns(screen: ScreenClass): Int = if (screen == ScreenClass.PHONE) 1 else 2

    /** The empty space to the left and right of the plate, in pixels (zero when the plate is the whole view). */
    fun sideInsetPx(viewWidthPx: Int, plateLeft: Float, plateRight: Float): Pair<Int, Int> =
        Pair(plateLeft.toInt().coerceAtLeast(0), (viewWidthPx - plateRight).toInt().coerceAtLeast(0))
}
