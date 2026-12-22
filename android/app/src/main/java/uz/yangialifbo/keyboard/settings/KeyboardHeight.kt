package uz.yangialifbo.keyboard.settings

import androidx.annotation.DimenRes
import androidx.annotation.StringRes
import uz.yangialifbo.keyboard.R

/**
 * Row-height presets behind the `keyboard_height` preference. The dimension resources
 * carry `-land` and `-sw600dp` qualifiers, so every preset shrinks on short screens.
 */
enum class KeyboardHeight(
    val id: String,
    @param:DimenRes val dimenRes: Int,
    @param:StringRes val titleRes: Int,
) {
    COMPACT("compact", R.dimen.kb_row_height_compact, R.string.height_compact),
    NORMAL("normal", R.dimen.kb_row_height_normal, R.string.height_normal),
    TALL("tall", R.dimen.kb_row_height_tall, R.string.height_tall),
    XTALL("xtall", R.dimen.kb_row_height_xtall, R.string.height_xtall),
    ;

    companion object {
        /** 56dp rows — comfortably above the 48dp accessibility minimum. */
        val DEFAULT: KeyboardHeight = NORMAL

        fun fromId(id: String?): KeyboardHeight = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}
