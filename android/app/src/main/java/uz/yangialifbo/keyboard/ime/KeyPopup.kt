package uz.yangialifbo.keyboard.ime

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import kotlin.math.max
import kotlin.math.min

/**
 * Owns the two floating surfaces of the keyboard: the small preview bubble raised on
 * every letter press, and the Gboard style long-press palette whose entry is chosen by
 * sliding the finger before lifting it.
 *
 * The palette also has a **pinned** mode for the toolbar's emoji key: it stays open
 * after the tap, takes its own touches (it floats outside the keyboard window, so the
 * keyboard view never sees them) and closes when an entry is picked or the user taps
 * anywhere else.
 *
 * Both windows are created lazily and reused; nothing is inflated per key press.
 */
class KeyPopup(private val context: Context, var metrics: KeyboardMetrics) {

    /** Palette in use; applied on the next show call. */
    var theme: KeyboardTheme = KeyboardTheme.resolve(context, uz.yangialifbo.keyboard.settings.ThemeMode.SYSTEM)

    private val previewText = TextView(context).apply {
        gravity = Gravity.CENTER
        textSize = PREVIEW_TEXT_SP
    }
    private val previewWindow = PopupWindow(previewText, 0, 0, false).apply {
        isClippingEnabled = false
        isTouchable = false
        isOutsideTouchable = false
    }

    private val variantsRoot = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val variantsWindow = PopupWindow(variantsRoot, 0, 0, false).apply {
        isClippingEnabled = false
        isTouchable = false
        isOutsideTouchable = false
    }

    private var pinned = false
    private var pinnedAnchor: View? = null
    private var onPinnedPick: ((String) -> Unit)? = null

    init {
        variantsRoot.setOnTouchListener { _, event -> pinned && onPinnedTouch(event) }
        variantsWindow.setTouchInterceptor { _, event ->
            if (pinned && event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                // A touch on the keyboard itself arrives there as an ordinary press, which
                // closes the palette; only a touch elsewhere is handled here.
                if (!isOnKeyboard(event.rawX, event.rawY)) dismissVariants(commit = false)
                true
            } else {
                false
            }
        }
    }

    private val cells = ArrayList<TextView>()
    private var options: List<String> = emptyList()
    private var columns = 0
    private var bottomAligned = false
    private var cellWidth = 0
    private var cellHeight = 0
    private var popupX = 0
    private var popupY = 0
    private var selected = -1

    /** True while the long-press palette is on screen. */
    val isVariantsVisible: Boolean get() = variantsWindow.isShowing

    /** True while a pinned palette is open (see [showPinned]). */
    val isPinned: Boolean get() = pinned && variantsWindow.isShowing

    /** A tablet draws no preview bubble on a plain press, like the system keyboard: the key only darkens. */
    var previewEnabled: Boolean = true

    /** Raises the preview bubble above [placed]. */
    fun showPreview(anchor: View, placed: PlacedKey, label: String) {
        if (label.isEmpty() || !previewEnabled) return
        previewText.text = label
        previewText.setTextColor(theme.text)
        previewText.background = surface(theme.popupSurface)
        val width = max(placed.width.toInt(), (metrics.rowHeight * PREVIEW_MIN_WIDTH).toInt())
        val height = (metrics.rowHeight * PREVIEW_HEIGHT).toInt()
        val x = anchorX(anchor) + (placed.centerX - width / 2f).toInt()
        val y = anchorY(anchor) + (placed.top - height - metrics.keyGap).toInt()
        if (previewWindow.isShowing) {
            previewWindow.update(x, y, width, height)
        } else {
            previewWindow.width = width
            previewWindow.height = height
            previewWindow.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y)
        }
    }

    fun hidePreview() {
        if (previewWindow.isShowing) previewWindow.dismiss()
    }

    /**
     * Shows the long-press palette for [placed].
     *
     * The palette is anchored so its **first** cell sits directly above the key, Gboard
     * style, so lifting a still finger commits the most likely variant (`c` for `Ç`, `w`
     * for `V`). Near the screen edge the palette is pushed inwards and the first cell is
     * no longer above the finger: the entry that is above the finger at [fingerX] is
     * selected instead, and sliding changes the selection from there.
     *
     * @param anchorIndex the entry that sits directly above the key (0, the first, unless
     *   the key's [uz.yangialifbo.keyboard.model.Key.longPressAnchor] says otherwise).
     * @param fingerX where the finger went down, in [anchor] coordinates; the key's
     *   centre when unknown.
     */
    fun showVariants(
        anchor: View,
        placed: PlacedKey,
        variants: List<String>,
        fingerX: Float = placed.centerX,
        anchorIndex: Int = 0,
    ) = show(anchor, placed, variants, pinnedMode = false, fingerX = fingerX, anchorIndex = anchorIndex)

    /**
     * Opens the palette and leaves it open: no entry is selected yet, a touch on an
     * entry picks it ([onPick]) and closes the palette, and a touch anywhere else
     * closes it without picking.
     */
    fun showPinned(anchor: View, placed: PlacedKey, variants: List<String>, onPick: (String) -> Unit) {
        if (variants.isEmpty()) return
        pinnedAnchor = anchor
        onPinnedPick = onPick
        show(anchor, placed, variants, pinnedMode = true)
        selected = -1
        paintSelection()
    }

    /**
     * Turns the palette that is on screen into a pinned one, for a press-and-hold on the
     * emoji key that never moved: the palette stays, with nothing selected.
     */
    fun pinVariants(anchor: View, onPick: (String) -> Unit) {
        if (!variantsWindow.isShowing) return
        pinned = true
        pinnedAnchor = anchor
        onPinnedPick = onPick
        variantsWindow.isTouchable = true
        variantsWindow.isOutsideTouchable = true
        selected = -1
        paintSelection()
        variantsWindow.update(popupX, popupY, variantsWindow.width, variantsWindow.height)
    }

    /** Closes a pinned palette without picking anything. */
    fun dismissPinned() {
        if (pinned) dismissVariants(commit = false)
    }

    private fun show(
        anchor: View,
        placed: PlacedKey,
        variants: List<String>,
        pinnedMode: Boolean,
        fingerX: Float = placed.centerX,
        anchorIndex: Int = 0,
    ) {
        if (variants.isEmpty()) return
        hidePreview()
        pinned = pinnedMode
        variantsWindow.isTouchable = pinnedMode
        variantsWindow.isOutsideTouchable = pinnedMode
        options = variants
        val key = placed.key
        // A key with its own column count gets a bottom-aligned grid of narrower cells.
        bottomAligned = key.longPressColumns > 0
        columns = if (bottomAligned) key.longPressColumns else min(variants.size, MAX_COLUMNS)
        val rows = (variants.size + columns - 1) / columns
        cellWidth = PopupCellWidth.of(
            keyWidth = placed.width,
            weight = key.weight,
            scale = key.longPressCellScale,
            rowHeight = metrics.rowHeight,
            maxWidth = metrics.popupCellMax,
        )
        cellHeight = (metrics.rowHeight * CELL_HEIGHT).toInt()
        buildCells(rows)

        val width = cellWidth * columns + PADDING * 2
        val height = cellHeight * rows + PADDING * 2
        val screenWidth = anchor.resources.displayMetrics.widthPixels
        // The anchor cell (the first one unless the key says otherwise) sits above the key.
        popupX = grid().originX(anchorX(anchor) + placed.centerX, anchorIndex, screenWidth)
        popupY = (anchorY(anchor) + placed.top - height - metrics.keyGap).toInt()
        // The entry above the finger, not blindly the first one: a palette pushed away
        // from the screen edge has other entries over the finger.
        selected = if (pinnedMode) -1 else grid().initialIndexAt(anchorX(anchor) + fingerX - popupX)
        paintSelection()
        variantsRoot.background = surface(theme.popupSurface)
        variantsRoot.setPadding(PADDING, PADDING, PADDING, PADDING)
        variantsWindow.width = width
        variantsWindow.height = height
        if (variantsWindow.isShowing) {
            variantsWindow.update(popupX, popupY, width, height)
        } else {
            variantsWindow.showAtLocation(anchor, Gravity.NO_GRAVITY, popupX, popupY)
        }
    }

    /** Re-selects a palette entry from a touch expressed in [anchor]'s coordinates. */
    fun updateVariantSelection(anchor: View, x: Float, y: Float) {
        if (!isVariantsVisible || cells.isEmpty()) return
        val index = grid().nearestIndex(anchorX(anchor) + x - popupX, anchorY(anchor) + y - popupY)
        if (index in options.indices && index != selected) {
            selected = index
            paintSelection()
        }
    }

    /**
     * Closes the palette.
     *
     * @return the chosen variant when [commit] is true, otherwise `null`.
     */
    fun dismissVariants(commit: Boolean): String? {
        val result = if (commit) options.getOrNull(selected) else null
        if (variantsWindow.isShowing) variantsWindow.dismiss()
        options = emptyList()
        selected = -1
        pinned = false
        pinnedAnchor = null
        onPinnedPick = null
        return result
    }

    private fun grid() = PaletteGrid(options.size, columns, cellWidth, cellHeight, PADDING, bottomAligned)

    /** Touches of a pinned palette: highlight under the finger, pick on lift. */
    private fun onPinnedTouch(event: MotionEvent): Boolean {
        val index = grid().indexAt(event.x, event.y)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                if (index != selected) {
                    selected = index
                    paintSelection()
                }
            }
            MotionEvent.ACTION_UP -> {
                val pick = options.getOrNull(index)
                val callback = onPinnedPick
                // A lift on the padding between cells keeps the palette open.
                if (pick == null) {
                    selected = -1
                    paintSelection()
                } else {
                    dismissVariants(commit = false)
                    callback?.invoke(pick)
                }
            }
            MotionEvent.ACTION_CANCEL -> dismissVariants(commit = false)
        }
        return true
    }

    private fun isOnKeyboard(rawX: Float, rawY: Float): Boolean {
        val anchor = pinnedAnchor ?: return false
        anchor.getLocationOnScreen(location)
        return rawX >= location[0] && rawX <= location[0] + anchor.width &&
            rawY >= location[1] && rawY <= location[1] + anchor.height
    }

    /** Tears both windows down; called when the input view is detached. */
    fun dismissAll() {
        hidePreview()
        dismissVariants(commit = false)
    }

    private fun buildCells(rows: Int) {
        variantsRoot.removeAllViews()
        cells.clear()
        val grid = grid()
        repeat(rows) { row ->
            val rowView = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            repeat(columns) { column ->
                val index = grid.indexAtCell(row, column)
                if (index < 0) {
                    // A cell with no entry keeps the others in their columns.
                    rowView.addView(View(context), LinearLayout.LayoutParams(cellWidth, cellHeight))
                } else {
                    val cell = TextView(context).apply {
                        gravity = Gravity.CENTER
                        textSize = CELL_TEXT_SP
                        text = options[index]
                        contentDescription = text
                    }
                    rowView.addView(cell, LinearLayout.LayoutParams(cellWidth, cellHeight))
                    // Row-major order of the filled cells is the order of the entries.
                    cells += cell
                }
            }
            variantsRoot.addView(rowView)
        }
    }

    private fun paintSelection() {
        cells.forEachIndexed { index, cell ->
            val isSelected = index == selected
            cell.setTextColor(if (isSelected) theme.onAccent else theme.text)
            cell.background = if (isSelected) surface(theme.accent) else null
        }
    }

    private fun surface(color: Int): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = metrics.keyRadius
        setColor(color)
        setStroke(1, Color.argb(STROKE_ALPHA, 0, 0, 0))
    }

    private fun anchorX(anchor: View): Int {
        anchor.getLocationInWindow(location)
        return location[0]
    }

    private fun anchorY(anchor: View): Int {
        anchor.getLocationInWindow(location)
        return location[1]
    }

    private val location = IntArray(2)

    private companion object {
        const val MAX_COLUMNS = 6
        const val PADDING = 6
        const val STROKE_ALPHA = 24
        const val PREVIEW_TEXT_SP = 26f
        const val CELL_TEXT_SP = 22f
        const val PREVIEW_MIN_WIDTH = 0.8f
        const val PREVIEW_HEIGHT = 0.9f
        const val CELL_HEIGHT = 0.9f
    }
}
