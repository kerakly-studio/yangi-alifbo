package uz.yangialifbo.keyboard.ime

/**
 * Geometry of the long-press palette: a grid of equal cells inside a padded surface.
 * Pure arithmetic, so the "which entry is under the finger" rule is unit tested.
 *
 * Entries are numbered in reading order, top row first. Two fillings:
 * - **plain** (default): every row is full from the left, the last row may be short;
 * - **[bottomAligned]**: every row but the top one is full and the top row holds the
 *   remainder, pushed to the **right** (`: ; -` above `! ? . ʼ`). The row nearest the
 *   key is always complete, which is where the anchor entry sits.
 */
class PaletteGrid(
    val count: Int,
    val columns: Int,
    val cellWidth: Int,
    val cellHeight: Int,
    val padding: Int,
    val bottomAligned: Boolean = false,
) {
    val rows: Int get() = if (columns <= 0) 0 else (count + columns - 1) / columns

    /** Entries in the top row of a bottom-aligned grid (1..columns). */
    private val topCount: Int
        get() = if (!bottomAligned || count <= 0) columns else count - (rows - 1) * columns

    /** First column of the top row of a bottom-aligned grid. */
    private val topStart: Int get() = columns - topCount

    /** Entry in the cell at ([row], [column]), or -1 for a cell with no entry. */
    fun indexAtCell(row: Int, column: Int): Int {
        if (row !in 0 until rows || column !in 0 until columns) return -1
        if (!bottomAligned) {
            val index = row * columns + column
            return if (index < count) index else -1
        }
        if (row == 0) {
            val offset = column - topStart
            return if (offset in 0 until topCount) offset else -1
        }
        val index = topCount + (row - 1) * columns + column
        return if (index < count) index else -1
    }

    /** Row and column of the cell that holds [index]. */
    fun cellOf(index: Int): Pair<Int, Int> {
        if (!bottomAligned) return index / columns to index % columns
        if (index < topCount) return 0 to topStart + index
        val rest = index - topCount
        return 1 + rest / columns to rest % columns
    }

    fun columnOf(index: Int): Int = cellOf(index).second

    /** Entry under ([x], [y]) in the palette's own coordinates, or -1 outside every cell. */
    fun indexAt(x: Float, y: Float): Int {
        val localX = x - padding
        val localY = y - padding
        if (localX < 0f || localY < 0f || cellWidth <= 0 || cellHeight <= 0) return -1
        return indexAtCell((localY / cellHeight).toInt(), (localX / cellWidth).toInt())
    }

    /**
     * Left edge of the palette so that the cell of [anchorIndex] sits right above a key
     * centred at [keyCenterX], pushed inwards to stay on a screen [screenWidth] wide.
     * Pushing moves the whole palette; the order of the entries never changes.
     */
    fun originX(keyCenterX: Float, anchorIndex: Int, screenWidth: Int): Int {
        val width = columns * cellWidth + padding * 2
        val index = anchorIndex.coerceIn(0, maxOf(count - 1, 0))
        val column = if (count <= 0) 0 else columnOf(index)
        val anchorCenter = padding + column * cellWidth + cellWidth / 2f
        return (keyCenterX - anchorCenter).toInt().coerceIn(0, maxOf(0, screenWidth - width))
    }

    /**
     * The entry that is above a finger at [x] (palette coordinates) the moment the
     * palette opens. The palette sits above the key, so only the horizontal position
     * matters: the column under the finger in the row **nearest the key** (the bottom
     * row of a bottom-aligned grid, the first row otherwise), clamped into the grid and
     * never past the last entry; -1 for an empty grid.
     */
    fun initialIndexAt(x: Float): Int {
        if (count <= 0 || columns <= 0 || cellWidth <= 0) return -1
        if (!bottomAligned) return firstRowIndexAt(x)
        val column = ((x - padding) / cellWidth).toInt().coerceIn(0, columns - 1)
        return indexAtCell(rows - 1, column)
    }

    /**
     * The entry of the **first row** whose column lies under [x] (palette coordinates),
     * clamped into the grid and never past the last entry; -1 for an empty grid.
     */
    fun firstRowIndexAt(x: Float): Int {
        if (count <= 0 || columns <= 0 || cellWidth <= 0) return -1
        val column = ((x - padding) / cellWidth).toInt().coerceIn(0, columns - 1)
        return column.coerceAtMost(count - 1)
    }

    /** Like [indexAt], but a touch outside the grid snaps to the nearest cell. */
    fun nearestIndex(x: Float, y: Float): Int {
        if (count <= 0 || columns <= 0 || cellWidth <= 0 || cellHeight <= 0) return -1
        val column = ((x - padding) / cellWidth).toInt().coerceIn(0, columns - 1)
        val row = ((y - padding) / cellHeight).toInt().coerceIn(0, rows - 1)
        return indexAtCell(row, column)
    }
}
