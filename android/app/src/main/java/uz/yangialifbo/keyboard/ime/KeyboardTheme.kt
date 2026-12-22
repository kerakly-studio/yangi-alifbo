package uz.yangialifbo.keyboard.ime

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.settings.KeyStyle
import uz.yangialifbo.keyboard.settings.ThemeMode

/**
 * Flat colour bundle used by the renderer and the popups.
 *
 * The palette is resolved explicitly rather than through `-night` qualifiers because
 * the `theme_mode` preference can pin a palette independently of the system setting.
 */
data class KeyboardTheme(
    @param:ColorInt val background: Int,
    @param:ColorInt val keySurface: Int,
    @param:ColorInt val functionalSurface: Int,
    @param:ColorInt val pressedSurface: Int,
    @param:ColorInt val accent: Int,
    @param:ColorInt val onAccent: Int,
    @param:ColorInt val text: Int,
    @param:ColorInt val hint: Int,
    @param:ColorInt val popupSurface: Int,
) {

    /**
     * Returns a copy whose key surfaces are [percent] opaque, so a background photo
     * shows through. Labels, the accent and the popups stay solid — they must never
     * lose contrast.
     */
    fun withKeyOpacity(percent: Int): KeyboardTheme {
        if (percent >= FULL_PERCENT) return this
        val alpha = (percent.coerceIn(0, FULL_PERCENT) * MAX_ALPHA / FULL_PERCENT)
        return copy(
            keySurface = withAlpha(keySurface, alpha),
            functionalSurface = withAlpha(functionalSurface, alpha),
            pressedSurface = withAlpha(pressedSurface, alpha),
        )
    }

    companion object {

        private const val FULL_PERCENT = 100
        private const val MAX_ALPHA = 255

        /** Popups are 10% darker than a key so they stand out from the keyboard; always opaque. */
        fun darken(@ColorInt color: Int): Int {
            fun part(shift: Int) = (((color shr shift) and 0xFF) * POPUP_SHADE).toInt()
            return (0xFF shl 24) or (part(16) shl 16) or (part(8) shl 8) or part(0)
        }

        private const val POPUP_SHADE = 0.9f

        private fun withAlpha(@ColorInt color: Int, alpha: Int): Int =
            android.graphics.Color.argb(
                alpha,
                android.graphics.Color.red(color),
                android.graphics.Color.green(color),
                android.graphics.Color.blue(color),
            )

        /** Palette for an explicitly resolved [KeyStyle]; [KeyStyle.AUTO] maps to light. */
        fun forStyle(context: Context, style: KeyStyle): KeyboardTheme =
            if (style == KeyStyle.DARK) dark(context) else light(context)


        /** Resolves the palette for [mode], consulting the system configuration for SYSTEM. */
        fun resolve(context: Context, mode: ThemeMode): KeyboardTheme =
            if (isDark(context, mode)) dark(context) else light(context)

        /** True when the dark palette must be used. */
        fun isDark(context: Context, mode: ThemeMode): Boolean = when (mode) {
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
            ThemeMode.SYSTEM -> {
                val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                uiMode == Configuration.UI_MODE_NIGHT_YES
            }
        }

        private fun light(context: Context) = KeyboardTheme(
            background = color(context, R.color.kb_light_background),
            keySurface = color(context, R.color.kb_light_key),
            functionalSurface = color(context, R.color.kb_light_key_special),
            pressedSurface = color(context, R.color.kb_light_key_pressed),
            accent = color(context, R.color.kb_light_accent),
            onAccent = color(context, R.color.kb_on_accent),
            text = color(context, R.color.kb_light_text),
            hint = color(context, R.color.kb_light_hint),
            popupSurface = darken(color(context, R.color.kb_light_key)),
        )

        private fun dark(context: Context) = KeyboardTheme(
            background = color(context, R.color.kb_dark_background),
            keySurface = color(context, R.color.kb_dark_key),
            functionalSurface = color(context, R.color.kb_dark_key_special),
            pressedSurface = color(context, R.color.kb_dark_key_pressed),
            accent = color(context, R.color.kb_dark_accent),
            onAccent = color(context, R.color.kb_on_accent),
            text = color(context, R.color.kb_dark_text),
            hint = color(context, R.color.kb_dark_hint),
            popupSurface = darken(color(context, R.color.kb_dark_key)),
        )

        @ColorInt
        private fun color(context: Context, id: Int): Int = ContextCompat.getColor(context, id)
    }
}
