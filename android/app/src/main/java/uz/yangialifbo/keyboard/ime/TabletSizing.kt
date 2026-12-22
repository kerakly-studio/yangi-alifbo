package uz.yangialifbo.keyboard.ime

import uz.yangialifbo.keyboard.model.ScreenClass

/**
 * The sizes of the two tablet classes, measured on the system keyboard (iPad Pro 13 and 11 inch simulators, portrait,
 * 2x screenshots); the same numbers as `KeySizing.Tablet` on iOS. All in dp (fonts in sp).
 *
 * A row is [keyHeight] tall with [rowGap] below it, a key [keyGap] from its neighbour. [sidePadding] and
 * [verticalPadding] are what is left once the half gaps the geometry adds around every key are taken off the system's
 * margin (3.5 and 9 at the sides, 5.5 under the shortcut bar).
 */
class TabletSizing(
    val keyHeight: Float,
    val keyGap: Float,
    val rowGap: Float,
    val sidePadding: Float,
    val verticalPadding: Float,
    val letterFont: Float,
    val functionalFont: Float,
    val hintFont: Float,
    val numberFont: Float,
    val symbolFont: Float,
) {
    companion object {
        private val LARGE = TabletSizing(61f, 7f, 7f, 0f, 2f, 22f, 17.5f, 12f, 14.5f, 19f)
        private val MEDIUM = TabletSizing(55.5f, 10f, 9f, 4f, 1f, 22f, 16f, 12f, 14.5f, 19f)

        /** The number row of the 13 inch system keyboard is 45.5 tall; its pitch is that plus the row gap. */
        val NUMBER_ROW_FACTOR: Float = (45.5f + 7f) / (61f + 7f)

        fun of(screen: ScreenClass): TabletSizing? = when (screen) {
            ScreenClass.PHONE -> null
            ScreenClass.MEDIUM -> MEDIUM
            ScreenClass.LARGE -> LARGE
        }
    }
}
