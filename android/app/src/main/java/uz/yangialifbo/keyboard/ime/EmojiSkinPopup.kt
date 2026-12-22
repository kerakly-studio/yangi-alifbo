package uz.yangialifbo.keyboard.ime

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView

/**
 * The row of six forms (plain, then five skin tones) offered on a long press.
 *
 * One window is reused. The finger that opened it slides to pick, lifting a finger that
 * never slid leaves the row open so a tap can pick; a touch elsewhere closes it.
 */
class EmojiSkinPopup(private val context: Context) {

    private val density = context.resources.displayMetrics.density
    private val cellWidth = (CELL_DP * density).toInt()
    private val cellHeight = (CELL_HEIGHT_DP * density).toInt()
    private val pad = (PAD_DP * density).toInt()
    private val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
    private val cells = ArrayList<TextView>()
    private val window = PopupWindow(row, 0, 0, false).apply {
        isTouchable = true
        isOutsideTouchable = true
        elevation = ELEVATION_DP * density
    }
    private var originX = 0
    private var selected = -1

    /** Called with the picked form's index (0 plain, 1..5 tones) when a tap picks. */
    var onTap: ((Int) -> Unit)? = null

    val isShowing: Boolean get() = window.isShowing

    fun applyTheme(theme: KeyboardTheme) {
        row.background = GradientDrawable().apply {
            cornerRadius = RADIUS_DP * density
            setColor(theme.popupSurface)
        }
        highlight = theme.accent
    }

    private var highlight = 0

    /** Opens above [anchor] (the touched cell) with [forms] and [initial] highlighted. */
    fun show(anchor: View, forms: List<String>, initial: Int) {
        row.removeAllViews()
        cells.clear()
        forms.forEachIndexed { i, form ->
            val cell = TextView(context).apply {
                text = form
                textSize = TEXT_SP
                gravity = Gravity.CENTER
                setOnClickListener { onTap?.invoke(i) }
            }
            cells.add(cell)
            row.addView(cell, LinearLayout.LayoutParams(cellWidth, cellHeight))
        }
        row.setPadding(pad, pad, pad, pad)
        val width = cellWidth * forms.size + pad * 2
        val height = cellHeight + pad * 2
        val at = IntArray(2)
        anchor.getLocationInWindow(at)
        val screen = context.resources.displayMetrics.widthPixels
        originX = (at[0] + anchor.width / 2 - width / 2).coerceIn(0, (screen - width).coerceAtLeast(0))
        val y = (at[1] - height - (GAP_DP * density).toInt()).coerceAtLeast(0)
        window.width = width
        window.height = height
        select(initial)
        if (window.isShowing) window.update(originX, y, width, height) else {
            window.showAtLocation(anchor, Gravity.NO_GRAVITY, originX, y)
        }
    }

    /** Highlights the form under screen x [rawX]; returns its index. */
    fun track(rawX: Float): Int {
        val index = ((rawX - originX - pad) / cellWidth).toInt().coerceIn(0, cells.size - 1)
        select(index)
        return index
    }

    val current: Int get() = selected

    private fun select(index: Int) {
        selected = index
        cells.forEachIndexed { i, cell ->
            cell.background = if (i == index) {
                GradientDrawable().apply {
                    cornerRadius = (RADIUS_DP - 2) * density
                    setColor(highlight and 0x00FFFFFF or HIGHLIGHT_ALPHA)
                }
            } else {
                null
            }
        }
    }

    fun dismiss() {
        if (window.isShowing) window.dismiss()
        selected = -1
    }

    private companion object {
        const val CELL_DP = 44
        const val CELL_HEIGHT_DP = 48
        const val PAD_DP = 4
        const val GAP_DP = 4
        const val RADIUS_DP = 12f
        const val ELEVATION_DP = 6f
        const val TEXT_SP = 26f
        const val HIGHLIGHT_ALPHA = 0x59000000
    }
}
