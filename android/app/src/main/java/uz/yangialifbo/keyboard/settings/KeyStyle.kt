package uz.yangialifbo.keyboard.settings

import androidx.annotation.StringRes
import uz.yangialifbo.keyboard.R

/** Key and label contrast over a custom background — `key_style`. */
enum class KeyStyle(val id: String, @param:StringRes val titleRes: Int) {
    /** Light keys with dark labels. */
    LIGHT("light", R.string.key_style_light),

    /** Dark keys with light labels. */
    DARK("dark", R.string.key_style_dark),

    /** Chosen from the background's own brightness so labels stay readable. */
    AUTO("auto", R.string.key_style_auto),
    ;

    companion object {
        val DEFAULT: KeyStyle = AUTO

        fun fromId(id: String?): KeyStyle = entries.firstOrNull { it.id == id } ?: DEFAULT

        /**
         * Resolves [AUTO] against a background brightness in `0f..1f`; [LIGHT] and
         * [DARK] are returned unchanged.
         */
        fun resolve(style: KeyStyle, luminance: Float): KeyStyle = when (style) {
            AUTO -> if (luminance >= MID_LUMINANCE) LIGHT else DARK
            else -> style
        }

        /** Brightness above which a background counts as light. */
        const val MID_LUMINANCE = 0.5f
    }
}
