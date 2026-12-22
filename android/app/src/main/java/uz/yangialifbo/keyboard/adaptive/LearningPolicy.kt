package uz.yangialifbo.keyboard.adaptive

import android.text.InputType

/**
 * Where the keyboard must not learn words (ADAPTIVE_TOUCH_PLAN.md, section 1): passwords, e-mail
 * addresses, URLs, numbers, fields that ask for no personalised learning or no suggestions.
 */
object LearningPolicy {

    /** `EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING` (API 26), a constant so the rule has no API check. */
    const val IME_FLAG_NO_PERSONALIZED_LEARNING = 0x1000000

    /**
     * Whether the keyboard follows the typed word at all, i.e. tracks it and moves the key
     * boundaries by it. Off in passwords, e-mail addresses, URLs, filters and every field that is
     * not plain text (numbers, phones, dates). Fields that ask for no personalised learning or no
     * suggestions are still on: the bias reads the list but nothing is learned there.
     */
    fun allowsBias(inputType: Int): Boolean {
        if (inputType and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT) return false
        return when (inputType and InputType.TYPE_MASK_VARIATION) {
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_URI,
            InputType.TYPE_TEXT_VARIATION_FILTER,
            -> false
            else -> true
        }
    }

    /** Whether words may be suggested and rewritten here: [allowsBias] and no request against suggestions. */
    fun allowsSuggestions(inputType: Int): Boolean =
        allowsBias(inputType) && inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS == 0

    /** Whether words typed here are added to the list: [allowsBias] and no request against learning. */
    fun allowsLearning(inputType: Int, imeOptions: Int): Boolean {
        if (!allowsBias(inputType)) return false
        if (imeOptions and IME_FLAG_NO_PERSONALIZED_LEARNING != 0) return false
        return inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS == 0
    }
}
