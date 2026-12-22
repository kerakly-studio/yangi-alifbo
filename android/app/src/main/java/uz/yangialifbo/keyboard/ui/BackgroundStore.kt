package uz.yangialifbo.keyboard.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import uz.yangialifbo.keyboard.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

/**
 * Copies a picked photo into the app's own storage and shrinks it on the way.
 *
 * An input method cannot read a gallery URI — it has neither the activity's permission
 * grant nor a foreground process to ask for one — so the bytes have to live under
 * `filesDir`. Shrinking matters just as much: an IME is killed quickly for memory, and
 * a 12 MP photo decoded into a keyboard-sized view is pure waste.
 */
object BackgroundStore {

    private const val TAG = "BackgroundStore"
    private const val DIRECTORY = "backgrounds"
    private const val FILE_NAME = "keyboard_bg.jpg"

    /** Roughly 2 MP — far more than a keyboard strip ever shows. */
    private const val MAX_PIXELS = 2_000_000

    private const val JPEG_QUALITY = 85

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    /**
     * Decodes, downscales and stores [uri] off the main thread.
     *
     * @param onDone called on the main thread with the stored absolute path, or `null`
     *   when the photo could not be read.
     */
    fun saveAsync(context: Context, uri: Uri, onDone: (String?) -> Unit) {
        val appContext = context.applicationContext
        executor.execute {
            val path = runCatching { save(appContext, uri) }
                .onFailure { error -> if (BuildConfig.DEBUG) Log.w(TAG, "background copy failed", error) }
                .getOrNull()
            mainHandler.post { onDone(path) }
        }
    }

    /** Removes the stored photo, if any. */
    fun clear(context: Context) {
        runCatching { targetFile(context).delete() }
    }

    private fun save(context: Context, uri: Uri): String? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight)
        }
        val bitmap = context.contentResolver.openInputStream(uri)
            ?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: return null

        val target = targetFile(context)
        target.parentFile?.mkdirs()
        FileOutputStream(target).use { out -> bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out) }
        bitmap.recycle()
        return target.absolutePath
    }

    /** Smallest power of two that brings the photo under [MAX_PIXELS]. */
    private fun sampleSizeFor(width: Int, height: Int): Int {
        var sample = 1
        while (width.toLong() * height / (sample.toLong() * sample) > MAX_PIXELS) {
            sample *= 2
        }
        return sample
    }

    private fun targetFile(context: Context): File =
        File(File(context.filesDir, DIRECTORY), FILE_NAME)
}
