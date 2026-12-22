package uz.yangialifbo.keyboard.ime

import android.text.InputType

/**
 * The rules of "double space types a period" (the iPhone habit): a second space within
 * [WINDOW_MS] of the first turns the space after a word into `. `.
 *
 * Pure rules, so they are unit tested; [InputLogic] applies them to the editor.
 */
object DoubleSpacePeriod {

    /** The second space must come this soon after the first. */
    const val WINDOW_MS = 500L

    /** Characters that may end a sentence besides a letter or a digit. */
    private const val CLOSERS = ")]}\"'\u00BB\u201D\u2019\u203A"

    /**
     * Off where a period after a space would be wrong or harmful: passwords, URLs and
     * e-mail addresses, and every field that is not plain text (numbers, phones, dates).
     */
    fun isFieldAllowed(inputType: Int): Boolean {
        if (inputType and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT) return false
        return when (inputType and InputType.TYPE_MASK_VARIATION) {
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_URI,
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
            -> false
            else -> true
        }
    }

    /** True when [before], the character in front of the space, can end a sentence. */
    fun canEndSentence(before: Char): Boolean = before.isLetterOrDigit() || before in CLOSERS
}
