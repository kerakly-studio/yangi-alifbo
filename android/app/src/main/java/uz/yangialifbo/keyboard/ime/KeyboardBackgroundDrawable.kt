package uz.yangialifbo.keyboard.ime

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable

/**
 * Paints a [KeyboardBackground] across the whole input window — including the strip
 * reserved for the navigation bar. The keys stay above that inset, but the colour or
 * photo runs edge to edge, so the keyboard reads as one surface instead of a panel
 * floating over a bar.
 */
class KeyboardBackgroundDrawable(private val background: KeyboardBackground) : Drawable() {

    override fun draw(canvas: Canvas) {
        val bounds = bounds
        if (bounds.isEmpty) return
        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        background.draw(canvas, bounds.width(), bounds.height())
        canvas.restore()
    }

    /** The painter owns its own alpha; the drawable is always fully opaque. */
    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Required by Drawable", ReplaceWith("PixelFormat.OPAQUE"))
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}
