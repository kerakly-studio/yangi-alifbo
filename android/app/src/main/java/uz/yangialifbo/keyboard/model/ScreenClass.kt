package uz.yangialifbo.keyboard.model

/** Which layout family the keyboard view gets, decided from its real size. */
enum class ScreenClass {
    /** Phones (portrait and landscape), a floating keyboard, a narrow window. The layout never changes here. */
    PHONE,

    /** Tablets up to about 11 inches (iPad mini / Air / Pro 11, Pixel Tablet): "B" in IPAD_PLAN.md. */
    MEDIUM,

    /** Wide tablets of about 13 inches and more: "A" in IPAD_PLAN.md. */
    LARGE,
}
