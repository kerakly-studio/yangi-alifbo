package uz.yangialifbo.keyboard.voice

import android.content.Context

/** User-facing voice dictation switch (off by default). Debug-only knobs live in VoiceSettings. */
object VoicePrefs {
    private const val FILE = "voice_user"
    private const val KEY_ENABLED = "enabled"

    fun enabled(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, value: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, value).apply()
    }

    /**
     * The keyboard's mic key shows only when the user switched voice on, the model is on disk and the
     * native library is in this build (an ABI without it has no voice).
     */
    fun micKeyAvailable(context: Context): Boolean =
        try {
            enabled(context) && VoiceModelStore.isReady(context.filesDir) && NativeTinyAsr.available
        } catch (_: Throwable) {
            false
        }

    /** False when the native library does not load on this device: no voice typing here. */
    fun supported(): Boolean = try { NativeTinyAsr.available } catch (_: Throwable) { false }
}
