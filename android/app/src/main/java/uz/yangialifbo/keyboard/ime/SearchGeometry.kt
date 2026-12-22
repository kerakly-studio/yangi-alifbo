package uz.yangialifbo.keyboard.ime

/** Where the keys go while the emoji search sits above them; the keyboard keeps its height. */
object SearchGeometry {

    /**
     * The key rows of [keys] (the strips above them are dropped) placed between [top] and
     * [height]. [stripsBottom] is where the rows start now; they only shrink when [top] is
     * below that.
     */
    fun below(keys: List<PlacedKey>, stripsBottom: Float, height: Float, top: Float): List<PlacedKey> {
        val rows = keys.filterNot { it.inToolbar }
        if (top <= stripsBottom || height <= stripsBottom) return rows
        val scale = (height - top) / (height - stripsBottom)
        return rows.map {
            it.copy(top = top + (it.top - stripsBottom) * scale, bottom = top + (it.bottom - stripsBottom) * scale)
        }
    }
}
