package uz.yangialifbo.keyboard.model

import android.text.InputType

/**
 * What the focused editor expects: a URL or an e-mail address needs a period (not a
 * comma) under the thumb, and number, phone and date fields get a number pad instead of
 * the letters.
 */
enum class FieldKind {
    TEXT,
    URL,
    EMAIL,
    NUMBER,
    NUMBER_SIGNED,
    DECIMAL,
    DECIMAL_SIGNED,
    PHONE,
    DATETIME,
    ;

    /** True when the keyboard is replaced by the number pad. */
    val isPad: Boolean get() = this != TEXT && this != URL && this != EMAIL

    companion object {
        /** The kind of field described by an `EditorInfo.inputType`. */
        fun of(inputType: Int): FieldKind {
            val variation = inputType and InputType.TYPE_MASK_VARIATION
            when (inputType and InputType.TYPE_MASK_CLASS) {
                InputType.TYPE_CLASS_NUMBER -> {
                    val signed = inputType and InputType.TYPE_NUMBER_FLAG_SIGNED != 0
                    return if (inputType and InputType.TYPE_NUMBER_FLAG_DECIMAL != 0) {
                        if (signed) DECIMAL_SIGNED else DECIMAL
                    } else {
                        if (signed) NUMBER_SIGNED else NUMBER
                    }
                }
                InputType.TYPE_CLASS_PHONE -> return PHONE
                InputType.TYPE_CLASS_DATETIME -> return DATETIME
                InputType.TYPE_CLASS_TEXT -> Unit
                else -> return TEXT
            }
            return when (variation) {
                InputType.TYPE_TEXT_VARIATION_URI -> URL
                InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
                -> EMAIL
                else -> TEXT
            }
        }
    }
}
