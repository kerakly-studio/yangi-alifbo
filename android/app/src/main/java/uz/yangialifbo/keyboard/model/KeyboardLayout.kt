package uz.yangialifbo.keyboard.model

/**
 * An ordered set of [KeyRow]s belonging to one [LayerState].
 *
 * @param rows the letter or symbol rows, bottom row included.
 * @param toolbar optional strip drawn above [rows]. Kept apart from [rows] so the
 *   "every layer has the same number of rows" rule keeps describing the keys alone.
 * @param upperToolbar optional second strip above [toolbar], for the word suggestions.
 */
data class KeyboardLayout(
    val layer: LayerState,
    val rows: List<KeyRow>,
    val toolbar: KeyRow? = null,
    val upperToolbar: KeyRow? = null,
) {
    /** Number of key rows, toolbar excluded. */
    val rowCount: Int get() = rows.size

    /** The toolbar strips, top to bottom. */
    val toolbarRows: List<KeyRow> get() = listOfNotNull(upperToolbar, toolbar)

    /** Every row in drawing order, toolbar first. */
    val visualRows: List<KeyRow> get() = toolbarRows + rows

    /** Total height in units of the preset row height. */
    val heightUnits: Float get() = visualRows.fold(0f) { acc, row -> acc + row.heightFactor }

    fun withToolbar(toolbar: KeyRow?, upper: KeyRow? = null): KeyboardLayout =
        copy(toolbar = toolbar, upperToolbar = upper)
}
