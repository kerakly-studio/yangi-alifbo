package uz.yangialifbo.keyboard.ime

import uz.yangialifbo.keyboard.model.KeyType
import uz.yangialifbo.keyboard.model.KeyboardLayout

/** Converts a weight based [KeyboardLayout] into absolute [PlacedKey] rectangles. */
object KeyGeometry {

    /**
     * Lays [layout] out across [width] pixels, toolbar first. Weights are normalised per row, so a
     * row of ten digits and a row of eleven letters both span the full width.
     *
     * @param sideInset horizontal space left free on each edge — the configured side
     *   padding plus any display cutout or gesture inset. The background still paints
     *   the full width; only the keys move in.
     */
    fun measure(
        layout: KeyboardLayout,
        width: Int,
        metrics: KeyboardMetrics,
        sideInset: Float = 0f,
    ): List<PlacedKey> {
        if (width <= 0) return emptyList()
        val usableWidth = (width - 2f * sideInset).coerceAtLeast(1f)
        val placed = ArrayList<PlacedKey>(layout.visualRows.sumOf { it.keys.size })
        var top = metrics.verticalPadding
        for (row in layout.visualRows) {
            val rowHeight = metrics.rowHeight * row.heightFactor
            val isToolbar = layout.toolbarRows.any { it === row }
            // Key rows get the wide row gap; the low toolbar keeps the narrow one so
            // its keys stay close to the height of the letter keys.
            val verticalGap = if (isToolbar) metrics.keyGap else metrics.rowGap
            val unit = usableWidth / row.totalWeight
            var left = sideInset
            for (key in row.keys) {
                val right = left + key.weight * unit
                // Spacers only take room; they are never placed, drawn or hit.
                if (key.type != KeyType.SPACER) {
                    placed += PlacedKey(
                        key = key,
                        left = left + metrics.keyGap / 2f,
                        top = top + verticalGap / 2f,
                        right = right - metrics.keyGap / 2f,
                        bottom = top + rowHeight - verticalGap / 2f,
                        inToolbar = isToolbar,
                    )
                }
                left = right
            }
            top += rowHeight
        }
        return placed
    }

    /** Returns the key under ([x], [y]), preferring an exact hit over a near miss. */
    fun hitTest(keys: List<PlacedKey>, x: Float, y: Float): PlacedKey? {
        keys.firstOrNull { it.contains(x, y) }?.let { return it }
        var best: PlacedKey? = null
        var bestDistance = Float.MAX_VALUE
        for (candidate in keys) {
            if (y < candidate.top - candidate.height || y > candidate.bottom + candidate.height) continue
            val dx = x - candidate.centerX
            val dy = y - candidate.centerY
            val distance = dx * dx + dy * dy
            if (distance < bestDistance) {
                bestDistance = distance
                best = candidate
            }
        }
        return best
    }
}
