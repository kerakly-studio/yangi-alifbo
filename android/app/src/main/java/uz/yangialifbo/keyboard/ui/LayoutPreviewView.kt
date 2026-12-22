package uz.yangialifbo.keyboard.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.ime.KeyboardBackground
import uz.yangialifbo.keyboard.ime.KeyboardTheme
import uz.yangialifbo.keyboard.model.Key
import uz.yangialifbo.keyboard.model.LayoutVariant
import uz.yangialifbo.keyboard.model.UzAlphabet
import uz.yangialifbo.keyboard.settings.ThemeMode

/**
 * A miniature, non-interactive rendering of a [LayoutVariant]'s three letter rows,
 * drawn with the keyboard's own palette so the host app shows exactly what the user
 * will get. Allocation-free in `onDraw`.
 */
class LayoutPreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    private val rowHeight = resources.getDimension(R.dimen.preview_row_height)
    private val keyGap = resources.getDimension(R.dimen.preview_key_gap)
    private val keyRadius = resources.getDimension(R.dimen.preview_key_radius)
    private val verticalPadding = resources.getDimension(R.dimen.preview_vertical_padding)

    private var rows: List<List<String>> = UzAlphabet.rowsOf(LayoutVariant.DEFAULT)
    private var layout = UzAlphabet.layoutFor(LayoutVariant.DEFAULT)

    /** The arrangement to draw. */
    var variant: LayoutVariant = LayoutVariant.DEFAULT
        set(value) {
            if (field == value) return
            field = value
            rows = UzAlphabet.rowsOf(value)
            layout = UzAlphabet.layoutFor(value)
            invalidate()
        }

    /**
     * Optional background painter. Set by the background settings card so the user sees
     * their colour or photo behind real keys before committing to it.
     */
    var background: KeyboardBackground? = null
        set(value) {
            field = value
            invalidate()
        }

    /** Palette to draw with; defaults to the system one. */
    var theme: KeyboardTheme = KeyboardTheme.resolve(context, ThemeMode.SYSTEM)
        set(value) {
            field = value
            invalidate()
        }

    init {
        labelPaint.textSize = rowHeight * LABEL_RATIO
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val toolbarRows = if (layout.toolbarLetters.isEmpty()) 0 else 1
        setMeasuredDimension(width, ((rows.size + toolbarRows) * rowHeight + verticalPadding * 2).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        background?.draw(canvas, width, height)
        var top = verticalPadding
        if (layout.toolbarLetters.isNotEmpty()) {
            // The letters a variant moves up to the toolbar, centred like the real one.
            drawRow(canvas, layout.toolbarLetters, top, framed = false, indent = (TEN_UNITS - layout.toolbarLetters.size) / 2f)
            top += rowHeight
        }
        rows.forEachIndexed { index, letters ->
            drawRow(canvas, letters, top, framed = index == FRAMED_ROW, indent = layout.indents.getOrElse(index) { 0f })
            top += rowHeight
        }
    }

    /**
     * Draws one row. The bottom letter row is [framed] by two wide blanks standing in
     * for the shift and backspace keys, mirroring the real layout's proportions.
     */
    private fun drawRow(canvas: Canvas, letters: List<String>, top: Float, framed: Boolean, indent: Float = 0f) {
        val totalWeight = letters.size + if (framed) 2 * Key.WEIGHT_WIDE else 0f
        val unit = width / (totalWeight + 2 * indent)
        var left = indent * unit
        if (framed) left = drawKey(canvas, null, left, unit * Key.WEIGHT_WIDE, top)
        for (letter in letters) {
            left = drawKey(canvas, letter, left, unit, top)
        }
        if (framed) drawKey(canvas, null, left, unit * Key.WEIGHT_WIDE, top)
    }

    /** Draws a single mini key and returns the left edge of the next one. */
    private fun drawKey(canvas: Canvas, letter: String?, left: Float, width: Float, top: Float): Float {
        val right = left + width
        keyPaint.color = if (letter == null) theme.functionalSurface else theme.keySurface
        canvas.drawRoundRect(
            left + keyGap,
            top + keyGap,
            right - keyGap,
            top + rowHeight - keyGap,
            keyRadius,
            keyRadius,
            keyPaint,
        )
        if (letter != null) {
            labelPaint.color = theme.text
            val baseline = top + rowHeight / 2f - (labelPaint.descent() + labelPaint.ascent()) / 2f
            canvas.drawText(letter.uppercase(Key.UZ_LOCALE), (left + right) / 2f, baseline, labelPaint)
        }
        return right
    }

    private companion object {
        /** Index of the row framed by the shift and backspace blanks. */
        const val FRAMED_ROW = 2

        /** Width, in key units, of a full 10-letter row. */
        const val TEN_UNITS = 10

        /** Label size as a fraction of the mini row height. */
        const val LABEL_RATIO = 0.46f
    }
}
