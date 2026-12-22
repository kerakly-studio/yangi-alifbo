package uz.yangialifbo.keyboard.ime

import uz.yangialifbo.keyboard.model.KeyType

/**
 * Resolves a touch to a key. Same rules as the iOS `HitTester`.
 *
 * Every point of the key area belongs to a key, like an invisible key: the gaps between
 * keys, the seams between rows and the side padding all go to the nearest key. The one
 * exception is the toolbar, where empty space does nothing.
 *
 * Pure arithmetic, no Android types, so the rules are unit tested.
 *
 * 1. A touch above the middle of the gap that separates the toolbar from the key rows
 *    belongs to the toolbar: it hits the toolbar key whose reach (half its own width to
 *    each side) contains it, otherwise nothing.
 * 2. Below that line the key row nearest to the touch is chosen, so the seam between two
 *    rows is split down the middle and the space above the first and below the last row
 *    belongs to those rows.
 * 3. Inside the row the touch picks the key by the boundaries between the keys; the
 *    outermost keys own everything out to the edges of the view.
 * 4. [verticalShift] / [horizontalShift] move the touch point and the boundaries (see
 *    [TouchTuning]); both are 0 for a plain nearest-key result.
 *
 * @param keys the keys to hit, in row-major order; spacers are never in the list.
 * @param viewWidth width of the input view in pixels.
 * @param horizontalShift fraction of a key width the boundaries move away from the middle
 *   of the keyboard.
 * @param verticalShift fraction of a row height the touch point is moved up, i.e. the
 *   zones move down.
 * @param centerRamp distance from the middle (fraction of the half width) over which the
 *   shift grows from zero to its maximum, so the middle boundary stays put.
 * @param toolbarSlop how far below a toolbar that has no key rows under it a touch still
 *   counts.
 * @param stripsBottom where the strips above the keys end: with no key in them (a tablet's empty
 *   suggestion strip) a touch above this finds nothing instead of the key below. 0 without strips.
 * @param langMaxShift / langHardLimit bounds on a [BoundaryBias], see [resolve].
 * @param plateLeft / plateRight where the keyboard plate lies when it is narrower than the view (a
 *   tablet keeps it centred, see [LargeScreen]); the whole view by default. The plate is the keys
 *   and their side padding: the outermost keys own everything out to its edge.
 * @param edgeSlop how far outside the plate a touch still counts for the outermost key, as a fraction
 *   of a key width. Further out [resolve] finds nothing, so a touch beside the keyboard types
 *   nothing and is never learned from. Only applies when the plate is narrower than the view.
 */
class KeyHitTester(
    keys: List<PlacedKey>,
    private val viewWidth: Float,
    horizontalShift: Float = 0f,
    private val verticalShift: Float = 0f,
    centerRamp: Float = DEFAULT_CENTER_RAMP,
    toolbarSlop: Float = 0f,
    private val stripsBottom: Float = 0f,
    /** Most a [BoundaryBias] may move a boundary, as a fraction of the narrower key's width. */
    private val langMaxShift: Float = TouchTuning.LANG_MAX_SHIFT,
    /** A boundary never leaves the middle of the two keys by more than this fraction of their centre distance. */
    private val langHardLimit: Float = TouchTuning.LANG_HARD_LIMIT,
    private val plateLeft: Float = 0f,
    private val plateRight: Float = viewWidth,
    private val edgeSlop: Float = TouchTuning.EDGE_SLOP,
) {

    /** One zone row for the debug overlay. */
    class RowZones(
        val keys: List<PlacedKey>,
        /** x between neighbouring keys, shift applied. */
        val boundaries: List<Float>,
        val minY: Float,
        val maxY: Float,
        /** Like [boundaries] with a [BoundaryBias] applied; the same list when there is none. */
        val adjusted: List<Float> = boundaries,
    )

    /** Set by [resolve] when it is given a bias, for the debug statistics; see [lastBiasInfo]. */
    class BiasInfo {
        /** The touch fell within the bias's reach of a boundary between two letter keys. */
        var ambiguous = false
            internal set

        /** The bias changed the key. */
        var changed = false
            internal set
    }

    /** What the last [resolve] with a bias found; untouched by calls without one. */
    val lastBiasInfo = BiasInfo()

    private class LetterRow(val keys: List<PlacedKey>, val boundaries: List<Float>, val minY: Float, val maxY: Float) {
        /** Per boundary: the middle of the gap, the distance between the key centres, the narrower width. */
        val middles = FloatArray(boundaries.size) { (keys[it].right + keys[it + 1].left) / 2f }
        val distances = FloatArray(boundaries.size) { keys[it + 1].centerX - keys[it].centerX }
        val widths = FloatArray(boundaries.size) { minOf(keys[it].width, keys[it + 1].width) }

        /** A boundary a bias may move: both neighbours are letter keys. */
        val movable = BooleanArray(boundaries.size) {
            keys[it].key.type == KeyType.LETTER && keys[it + 1].key.type == KeyType.LETTER
        }
    }

    private val toolbarKeys: List<PlacedKey> = keys.filter { it.inToolbar }
    private val letterRows: List<LetterRow>
    private val toolbarLimit: Float
    private val referenceHeight: Float

    /** The plate is narrower than the view: touches beside it find nothing. */
    private val plateConstrained = plateLeft > 0f || plateRight < viewWidth

    /** Mean width of a letter key, the unit of [edgeSlop]. */
    private val referenceWidth: Float

    init {
        val rows = LinkedHashMap<Float, MutableList<PlacedKey>>()
        for (key in keys) if (!key.inToolbar) rows.getOrPut(key.top) { ArrayList() }.add(key)
        letterRows = rows.values.map { rowKeys ->
            val sorted = rowKeys.sortedBy { it.left }
            LetterRow(
                keys = sorted,
                boundaries = boundaries(sorted, plateRight - plateLeft, horizontalShift, centerRamp, plateLeft),
                minY = sorted.minOf { it.top },
                maxY = sorted.maxOf { it.bottom },
            )
        }.sortedBy { it.minY }

        val toolbarBottom = toolbarKeys.maxOfOrNull { it.bottom }
        val firstTop = letterRows.firstOrNull()?.minY
        toolbarLimit = when {
            toolbarBottom != null && firstTop != null -> (toolbarBottom + firstTop) / 2f
            toolbarBottom != null -> toolbarBottom + toolbarSlop
            else -> Float.NEGATIVE_INFINITY
        }
        referenceHeight = if (letterRows.isEmpty()) 0f else letterRows.map { it.maxY - it.minY }.average().toFloat()
        var widthSum = 0f
        var widthCount = 0
        for (row in letterRows) for (key in row.keys) {
            widthSum += key.width
            widthCount++
        }
        referenceWidth = if (widthCount == 0) 0f else widthSum / widthCount
    }

    /**
     * The key under the touch. With a [bias] the boundary between two neighbouring letter keys
     * of the chosen row may move, only by what the bias says and never beyond these limits:
     * at most `langMaxShift` of the narrower key's width, and the result stays within
     * `langHardLimit` of the centre distance around the middle of the gap, so a touch near the
     * middle of a key (about 20% of the distance either side) always stays on that key. Boundaries
     * never cross. Without a bias, or when it says `0`, the result is exactly the plain one.
     */
    fun resolve(x: Float, y: Float, bias: BoundaryBias? = null): PlacedKey? {
        if (bias != null) {
            lastBiasInfo.ambiguous = false
            lastBiasInfo.changed = false
        }
        if (plateConstrained) {
            val slop = edgeSlop * referenceWidth
            if (x < plateLeft - slop || x > plateRight + slop) return null
        }
        if (toolbarKeys.isNotEmpty() && (y < toolbarLimit || letterRows.isEmpty())) return toolbarKey(x, y)
        if (letterRows.isEmpty()) return null
        if (stripsBottom > 0f && toolbarKeys.isEmpty() && y < stripsBottom) return null

        val shifted = y - verticalShift * referenceHeight
        var best = letterRows[0]
        var bestDistance = Float.MAX_VALUE
        for (row in letterRows) {
            val distance = maxOf(row.minY - shifted, 0f, shifted - row.maxY)
            if (distance < bestDistance) {
                bestDistance = distance
                best = row
            }
        }
        var position = 0
        for (boundary in best.boundaries) if (x >= boundary) position++
        if (bias != null) {
            if (best.boundaries.isNotEmpty()) {
                position = biased(best, x, position, bias)
            } else {
                lastBiasInfo.ambiguous = false
                lastBiasInfo.changed = false
            }
        }
        return best.keys[position]
    }

    /**
     * Where the boundary [k] of [row] lies with the bias's opinion applied, or NaN when the bias
     * has none (or the boundary is not movable). The opinion is bounded by [langMaxShift], and the
     * result stays within [langHardLimit] of the centre distance around the middle of the gap.
     */
    private fun movedBoundary(row: LetterRow, k: Int, bias: BoundaryBias): Float {
        if (!row.movable[k]) return Float.NaN
        var shift = bias.shift(row.keys[k], row.keys[k + 1])
        if (shift == 0f || shift.isNaN()) return Float.NaN
        val width = row.widths[k]
        val distance = row.distances[k]
        val middle = row.middles[k]
        shift = shift.coerceIn(-langMaxShift * width, langMaxShift * width)
        return (row.boundaries[k] + shift).coerceIn(middle - langHardLimit * distance, middle + langHardLimit * distance)
    }

    /** The position in [row] with the bias's opinion on the boundaries next to [plain] applied. */
    private fun biased(row: LetterRow, x: Float, plain: Int, bias: BoundaryBias): Int {
        bias.begin()
        lastBiasInfo.ambiguous = false
        lastBiasInfo.changed = false
        var lowK = -1
        var lowB = 0f
        var highK = -1
        var highB = 0f
        for (k in plain - 1..plain) {
            if (k < 0 || k >= row.boundaries.size || !row.movable[k]) continue
            if (kotlin.math.abs(x - row.middles[k]) <= langHardLimit * row.distances[k]) lastBiasInfo.ambiguous = true
            val moved = movedBoundary(row, k, bias)
            if (moved.isNaN()) continue
            if (k == plain - 1) { lowK = k; lowB = moved } else { highK = k; highB = moved }
        }
        if (lowK < 0 && highK < 0) return plain
        var count = 0
        var previous = Float.NEGATIVE_INFINITY
        for (k in row.boundaries.indices) {
            val boundary = maxOf(
                when (k) {
                    lowK -> lowB
                    highK -> highB
                    else -> row.boundaries[k]
                },
                previous,
            )
            previous = boundary
            if (x >= boundary) count++
        }
        lastBiasInfo.changed = count != plain
        return count
    }

    /** The letter rows' zones, for the debug overlay; with a [bias] also where its boundaries lie now. */
    fun zones(bias: BoundaryBias? = null): List<RowZones> = letterRows.mapIndexed { index, row ->
        val top = if (index == 0) toolbarLimit else (letterRows[index - 1].maxY + row.minY) / 2f
        val bottom = if (index == letterRows.lastIndex) Float.POSITIVE_INFINITY else (row.maxY + letterRows[index + 1].minY) / 2f
        val offset = verticalShift * referenceHeight
        val adjusted = if (bias == null || row.boundaries.isEmpty()) {
            row.boundaries
        } else {
            bias.begin()
            var previous = Float.NEGATIVE_INFINITY
            row.boundaries.indices.map { k ->
                val moved = movedBoundary(row, k, bias)
                maxOf(if (moved.isNaN()) row.boundaries[k] else moved, previous).also { previous = it }
            }
        }
        RowZones(row.keys, row.boundaries, top + offset, bottom + offset, adjusted)
    }

    /**
     * The nearest toolbar strip, then the key in it: a toolbar key reaches at most half its own
     * width past each side; between keys there is nothing. Nor is there far above a strip: an
     * empty suggestion strip must not type the letter under it.
     */
    private fun toolbarKey(x: Float, y: Float): PlacedKey? {
        if (y > toolbarLimit) return null
        val row = toolbarKeys.minBy { maxOf(it.top - y, 0f, y - it.bottom) }.top
        var best: PlacedKey? = null
        var bestScore = Float.MAX_VALUE
        for (key in toolbarKeys) {
            if (key.top != row || y < key.top - key.height * TOOLBAR_REACH_ABOVE) continue
            val reach = key.width / 2f
            val minX = (key.left - reach).coerceAtLeast(plateLeft)
            val maxX = if (viewWidth > 0f) (key.right + reach).coerceAtMost(plateRight) else key.right + reach
            if (x < minX || x > maxX) continue
            val dx = x - key.centerX
            if (dx * dx < bestScore) {
                bestScore = dx * dx
                best = key
            }
        }
        return best
    }

    companion object {
        const val DEFAULT_CENTER_RAMP = 0.2f

        /** How far above itself a toolbar key still counts, as a share of its height. */
        private const val TOOLBAR_REACH_ABOVE = 0.25f

        /**
         * x of the boundary between each pair of neighbouring keys, shift applied.
         *
         * The shift moves a boundary away from the middle of the keyboard: left of it
         * further left, right of it further right, so a key near the middle reaches over
         * into its outer neighbour (the thumb falls short). It grows from zero at the
         * middle over [centerRamp], then fades towards the edges.
         *
         * [viewWidth] is the width of the keyboard and [originX] where it starts, so a centred
         * plate (see [LargeScreen]) is measured against its own middle and edges.
         */
        fun boundaries(
            keys: List<PlacedKey>,
            viewWidth: Float,
            horizontalShift: Float,
            centerRamp: Float,
            originX: Float = 0f,
        ): List<Float> {
            if (keys.size < 2) return emptyList()
            val center = originX + viewWidth / 2f
            val result = ArrayList<Float>(keys.size - 1)
            for (index in 0 until keys.size - 1) {
                val left = keys[index]
                val right = keys[index + 1]
                val middle = (left.right + right.left) / 2f
                var boundary = middle
                if (horizontalShift != 0f && viewWidth > 0f && middle != center) {
                    val u = minOf(kotlin.math.abs(middle - center) / (viewWidth / 2f), 1f)
                    val ramp = if (centerRamp > 0f) minOf(u / centerRamp, 1f) else 1f
                    val amount = horizontalShift * minOf(left.width, right.width) * ramp * (1f - u)
                    boundary += if (middle < center) -amount else amount
                }
                // Boundaries never cross, however large the shift.
                if (result.isNotEmpty()) boundary = maxOf(boundary, result.last())
                result += boundary
            }
            return result
        }
    }
}
