package uz.yangialifbo.keyboard.model

/** Capitalisation state of the letter layer. */
enum class ShiftState {
    /** Lowercase. */
    OFF,

    /** Next letter only is uppercase. */
    SHIFTED,

    /** Every letter is uppercase until shift is pressed again. */
    CAPS_LOCKED,
    ;

    /** True when letters must be rendered and committed in uppercase. */
    val isUpper: Boolean
        get() = this != OFF
}
