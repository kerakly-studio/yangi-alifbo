package uz.yangialifbo.keyboard.model

/** Which page of the keyboard is currently mounted. */
enum class LayerState(val id: String) {
    /** The new Uzbek Latin alphabet. */
    LETTERS("letters"),

    /** Digits and the most common punctuation. */
    SYMBOLS1("symbols1"),

    /** Secondary symbols (currencies, maths, brackets). */
    SYMBOLS2("symbols2"),
    ;

    companion object {
        /** Resolves a layer carried in `Key.output`; falls back to [LETTERS]. */
        fun fromId(id: String): LayerState = entries.firstOrNull { it.id == id } ?: LETTERS
    }
}
