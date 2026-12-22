package uz.yangialifbo.keyboard.settings

/** Value set of the `theme_mode` preference, shared verbatim with iOS. */
enum class ThemeMode(val id: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark"),
    ;

    companion object {
        /** Parses a stored id, falling back to [SYSTEM] for unknown values. */
        fun fromId(id: String?): ThemeMode = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}
