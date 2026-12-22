package uz.yangialifbo.keyboard.ui

import android.content.Context
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.model.LayoutVariant
import uz.yangialifbo.keyboard.model.UzAlphabet
import uz.yangialifbo.keyboard.settings.BackgroundMode
import uz.yangialifbo.keyboard.settings.KeyboardPrefs

/**
 * The one-line descriptions shown on the home screen. Plain language only — the person
 * reading them should never meet an id, a key name or a dimension.
 */
object HomeSummaries {

    /** "QWERTY · Uzbek only — 28 letters". */
    fun layout(context: Context, variant: LayoutVariant): String {
        // Includes the letters a variant moves up to the toolbar (qwerty_uz: ö, ğ).
        val letters = UzAlphabet.layoutFor(variant).letters.count { it != UzAlphabet.TUTUQ && it != UzAlphabet.APOSTROPHE }
        return context.getString(variant.titleRes) +
            SEPARATOR + context.getString(R.string.summary_letters, letters)
    }

    /** "Uzbek (new alphabet) · Russian +2 more". */
    fun languages(context: Context, prefs: KeyboardPrefs): String {
        val enabled = prefs.enabledLanguages
        val shown = enabled.take(MAX_SHOWN).joinToString(SEPARATOR) { context.getString(it.titleRes) }
        val extra = enabled.size - MAX_SHOWN
        return if (extra > 0) shown + SEPARATOR + context.getString(R.string.summary_more, extra) else shown
    }

    /** "Theme · Normal" — what the keyboard looks like and how tall it is. */
    fun appearance(context: Context, prefs: KeyboardPrefs): String {
        // A photo mode with no readable photo falls back to the palette, so say so.
        val hasPhoto = prefs.backgroundImagePath?.let { java.io.File(it).isFile } == true
        val background = when (prefs.backgroundMode) {
            BackgroundMode.COLOR -> R.string.bg_mode_color
            BackgroundMode.IMAGE -> if (hasPhoto) R.string.bg_mode_image else R.string.bg_mode_theme
            BackgroundMode.THEME -> R.string.bg_mode_theme
        }
        return context.getString(
            R.string.appearance_summary,
            context.getString(background),
            context.getString(prefs.keyboardHeight.titleRes),
        )
    }

    private const val SEPARATOR = " · "
    private const val MAX_SHOWN = 2
}
