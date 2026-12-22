package uz.yangialifbo.keyboard.model

/**
 * Functional category of a key. Mirrors the `type` enum of the shared layout
 * specification so the Android and iOS layouts stay describable with one vocabulary:
 * `letter | shift | backspace | space | enter | symbols | globe | emoji | period`.
 */
enum class KeyType {
    /** Emits [Key.output] verbatim (letters, digits, punctuation of the symbol layers). */
    LETTER,

    /** Cycles [ShiftState]. */
    SHIFT,

    /** Deletes backwards; auto-repeats, swipe-left deletes a whole word. */
    BACKSPACE,

    /** Emits a space; horizontal swipe moves the caret. */
    SPACE,

    /** Performs the editor action named by `EditorInfo.imeOptions`. */
    ENTER,

    /** Switches between [LayerState] pages; the target page is carried in [Key.output]. */
    SYMBOLS,

    /** Switches to the next system IME; long press opens the IME picker. */
    GLOBE,

    /**
     * The bottom row's period key, right of the space bar (Gboard layout); long press
     * offers the other marks.
     */
    PUNCTUATION,

    /**
     * The bottom row's comma key, left of the globe (Gboard layout): `,` in text, `/`
     * in a URL field, `@` in an e-mail field, the language's own comma for Arabic. Its
     * long press offers the same palette as the period key.
     */
    COMMA,

    /** Opens the clipboard history panel. */
    CLIPBOARD,

    /** Toolbar key that opens the emoji palette. */
    EMOJI_PICKER,

    /** Tablet layouts: types a Tab (moves to the next field). */
    TAB,

    /** Tablet layouts, a single language enabled: engages and releases Caps Lock. */
    CAPS_LOCK,

    /**
     * Tablet layouts, several languages enabled: shows the active language's code; a tap goes to
     * the next language, a long press opens the language list. Takes the place of Caps Lock.
     */
    LANGUAGE,

    /** Tablet layouts: hides the keyboard. */
    HIDE_KEYBOARD,

    /**
     * Empty space inside a row. It takes its [Key.weight] of the row's width but is
     * never drawn and never touchable, so a press on it types the nearest real key.
     */
    SPACER,

    /** A word in the middle of the toolbar; [Key.output] is its slot, counted from the left. */
    SUGGESTION,

    /** A toolbar key a build variant adds (see [uz.yangialifbo.keyboard.ime.VariantTools]); release builds have none. */
    VARIANT,
}
