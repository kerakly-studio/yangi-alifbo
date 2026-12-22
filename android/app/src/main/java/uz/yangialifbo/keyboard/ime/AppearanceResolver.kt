package uz.yangialifbo.keyboard.ime

import android.content.Context
import uz.yangialifbo.keyboard.settings.BackgroundMode
import uz.yangialifbo.keyboard.settings.KeyStyle
import uz.yangialifbo.keyboard.settings.KeyboardPrefs

/**
 * Combines the palette, the background settings and — for `key_style = auto` — the
 * measured brightness of the chosen background into the one [KeyboardTheme] the
 * renderer uses.
 *
 * Readability is the invariant: if a photo cannot be loaded the keyboard silently
 * falls back to the plain palette rather than drawing labels onto nothing.
 */
object AppearanceResolver {

    /**
     * Configures [background] from [prefs] and returns the matching palette.
     * Call whenever a preference or the configuration changes.
     */
    fun resolve(context: Context, prefs: KeyboardPrefs, background: KeyboardBackground): KeyboardTheme {
        val paletteTheme = KeyboardTheme.resolve(context, prefs.themeMode)
        val requested = prefs.backgroundMode
        background.themeColor = paletteTheme.background
        background.color = prefs.backgroundColor
        background.dim = prefs.backgroundDim
        background.load(if (requested == BackgroundMode.IMAGE) prefs.backgroundImagePath else null)

        val luminance = if (requested == BackgroundMode.IMAGE) {
            background.imageLuminance?.let { it * (1f - prefs.backgroundDim / DIM_RANGE) }
        } else {
            background.mode = requested
            background.effectiveLuminance()
        }

        if (requested == BackgroundMode.THEME || luminance == null) {
            // No custom background, or the photo is gone: paint the palette as usual.
            background.mode = BackgroundMode.THEME
            return paletteTheme
        }
        background.mode = requested
        val style = KeyStyle.resolve(prefs.keyStyle, luminance)
        return KeyboardTheme.forStyle(context, style).withKeyOpacity(prefs.keyOpacity)
    }

    private const val DIM_RANGE = 100f
}
