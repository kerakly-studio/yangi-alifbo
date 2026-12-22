package uz.yangialifbo.keyboard.ime

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.util.Log
import uz.yangialifbo.keyboard.BuildConfig
import uz.yangialifbo.keyboard.settings.BackgroundMode
import java.io.File
import kotlin.math.max

/**
 * Paints whatever sits behind the keys: the palette colour, a flat colour or a photo.
 *
 * The photo is decoded once and cached; `draw` only blits, so no frame allocates. The
 * bitmap's mean brightness is measured at load time and drives `key_style = auto`.
 */
class KeyboardBackground {

    /** Which of the three fills to paint. */
    var mode: BackgroundMode = BackgroundMode.THEME

    /** Flat colour for [BackgroundMode.COLOR]. */
    var color: Int = Color.TRANSPARENT

    /** Colour of the active palette, painted in [BackgroundMode.THEME]. */
    var themeColor: Int = Color.TRANSPARENT

    /** Scrim strength over the photo, `0..80`. */
    var dim: Int = 0

    private var bitmap: Bitmap? = null
    private var loadedPath: String? = null
    private val source = Rect()
    private val destination = Rect()
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val scrimPaint = Paint()

    /** Mean brightness of the loaded photo in `0f..1f`, or `null` when there is none. */
    var imageLuminance: Float? = null
        private set

    /**
     * Brightness the keys must contrast against: the photo darkened by the scrim, the
     * flat colour, or `null` when the palette decides on its own.
     */
    fun effectiveLuminance(): Float? = when (mode) {
        BackgroundMode.IMAGE -> imageLuminance?.let { it * (1f - dim / SCRIM_RANGE) }
        BackgroundMode.COLOR -> luminanceOf(color)
        BackgroundMode.THEME -> null
    }

    /**
     * Loads [path] if it is not already in memory. Returns true when the cached bitmap
     * changed, so the caller can re-resolve the palette.
     */
    fun load(path: String?): Boolean {
        if (path == loadedPath && (path == null || bitmap != null)) return false
        recycle()
        loadedPath = path
        if (path.isNullOrEmpty() || !File(path).isFile) return true
        bitmap = runCatching { BitmapFactory.decodeFile(path) }
            .onFailure { error -> if (BuildConfig.DEBUG) Log.w(TAG, "background decode failed", error) }
            .getOrNull()
        imageLuminance = bitmap?.let(::meanLuminance)
        return true
    }

    /** Paints the background across the whole input view. */
    fun draw(canvas: Canvas, width: Int, height: Int) {
        val photo = bitmap
        if (mode != BackgroundMode.IMAGE || photo == null) {
            canvas.drawColor(if (mode == BackgroundMode.COLOR) color else themeColor)
            return
        }
        centerCrop(photo, width, height)
        canvas.drawBitmap(photo, source, destination, bitmapPaint)
        if (dim > 0) {
            scrimPaint.color = Color.argb((dim / SCRIM_RANGE * MAX_ALPHA).toInt(), 0, 0, 0)
            canvas.drawRect(destination, scrimPaint)
        }
    }

    /** Frees the cached bitmap; called when the input view goes away. */
    fun recycle() {
        bitmap = null
        imageLuminance = null
    }

    /** Fills [source] so the photo covers the view without distortion. */
    private fun centerCrop(photo: Bitmap, width: Int, height: Int) {
        destination.set(0, 0, width, height)
        if (width <= 0 || height <= 0) return
        val scale = max(width.toFloat() / photo.width, height.toFloat() / photo.height)
        val visibleWidth = (width / scale).toInt().coerceAtMost(photo.width)
        val visibleHeight = (height / scale).toInt().coerceAtMost(photo.height)
        val left = (photo.width - visibleWidth) / 2
        val top = (photo.height - visibleHeight) / 2
        source.set(left, top, left + visibleWidth, top + visibleHeight)
    }

    private companion object {
        const val TAG = "KbBackground"
        const val SCRIM_RANGE = 100f
        const val MAX_ALPHA = 255f

        /** Side of the thumbnail the mean brightness is measured on. */
        const val SAMPLE_SIDE = 16

        fun meanLuminance(bitmap: Bitmap): Float {
            val thumb = runCatching {
                Bitmap.createScaledBitmap(bitmap, SAMPLE_SIDE, SAMPLE_SIDE, true)
            }.getOrNull() ?: return KeyStyleMidpoint
            var total = 0f
            for (x in 0 until thumb.width) {
                for (y in 0 until thumb.height) {
                    total += luminanceOf(thumb.getPixel(x, y))
                }
            }
            if (thumb !== bitmap) thumb.recycle()
            return total / (thumb.width * thumb.height)
        }

        const val KeyStyleMidpoint = 0.5f

        /** Perceived brightness, ITU-R BT.601 weights. */
        fun luminanceOf(argb: Int): Float =
            (RED_WEIGHT * Color.red(argb) + GREEN_WEIGHT * Color.green(argb) + BLUE_WEIGHT * Color.blue(argb)) / 255f

        const val RED_WEIGHT = 0.299f
        const val GREEN_WEIGHT = 0.587f
        const val BLUE_WEIGHT = 0.114f
    }
}
