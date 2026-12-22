package uz.yangialifbo.keyboard.settings

import androidx.annotation.StringRes
import uz.yangialifbo.keyboard.R

/** What fills the keyboard behind the keys — `bg_mode`. */
enum class BackgroundMode(val id: String, @param:StringRes val titleRes: Int) {
    /** The light / dark palette of section 4. */
    THEME("theme", R.string.bg_mode_theme),

    /** A flat colour picked by the user. */
    COLOR("color", R.string.bg_mode_color),

    /** A photo copied into the app's own storage. */
    IMAGE("image", R.string.bg_mode_image),
    ;

    companion object {
        val DEFAULT: BackgroundMode = THEME

        fun fromId(id: String?): BackgroundMode = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}
