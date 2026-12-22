package uz.yangialifbo.keyboard.adaptive

import android.text.InputType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LearningPolicyTest {

    private val text = InputType.TYPE_CLASS_TEXT

    @Test
    fun plainTextFieldsLearn() {
        assertTrue(LearningPolicy.allowsLearning(text, 0))
        assertTrue(LearningPolicy.allowsLearning(text or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 0))
        assertTrue(LearningPolicy.allowsLearning(text or InputType.TYPE_TEXT_FLAG_MULTI_LINE, 0))
        assertTrue(LearningPolicy.allowsLearning(text or InputType.TYPE_TEXT_VARIATION_PERSON_NAME, 0))
        assertTrue(LearningPolicy.allowsLearning(text or InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE, 0))
    }

    @Test
    fun sensitiveVariationsDoNot() {
        for (v in listOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_URI,
            InputType.TYPE_TEXT_VARIATION_FILTER,
        )) assertFalse("$v", LearningPolicy.allowsLearning(text or v, 0))
    }

    @Test
    fun nonTextClassesDoNot() {
        for (c in listOf(InputType.TYPE_NULL, InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_DATETIME)) {
            assertFalse("$c", LearningPolicy.allowsLearning(c, 0))
        }
    }

    @Test
    fun noPersonalizedLearningAndNoSuggestionsDoNot() {
        assertFalse(LearningPolicy.allowsLearning(text, LearningPolicy.IME_FLAG_NO_PERSONALIZED_LEARNING))
        assertFalse(LearningPolicy.allowsLearning(text or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, 0))
    }

    @Test
    fun biasIsOffInTheSensitiveAndNonTextFieldsEvenWithoutAnyFlag() {
        for (v in listOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD, InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_URI,
            InputType.TYPE_TEXT_VARIATION_FILTER,
        )) assertFalse("$v", LearningPolicy.allowsBias(text or v))
        for (c in listOf(InputType.TYPE_NULL, InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_DATETIME)) {
            assertFalse("$c", LearningPolicy.allowsBias(c))
        }
        assertTrue(LearningPolicy.allowsBias(text))
    }

    @Test
    fun incognitoAndNoSuggestionsFieldsKeepTheBiasButNeverLearn() {
        val noSuggestions = text or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        assertTrue(LearningPolicy.allowsBias(noSuggestions))
        assertFalse(LearningPolicy.allowsLearning(noSuggestions, 0))
        assertTrue(LearningPolicy.allowsBias(text))
        assertFalse(LearningPolicy.allowsLearning(text, LearningPolicy.IME_FLAG_NO_PERSONALIZED_LEARNING))
        // Where there is no bias there is no learning either.
        assertFalse(LearningPolicy.allowsLearning(text or InputType.TYPE_TEXT_VARIATION_PASSWORD, 0))
    }

    @Test
    fun noSuggestionsFieldsShowNoBarAndIncognitoFieldsDo() {
        val text = android.text.InputType.TYPE_CLASS_TEXT
        assertEquals(true, LearningPolicy.allowsSuggestions(text))
        assertEquals(false, LearningPolicy.allowsSuggestions(text or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS))
        assertEquals(false, LearningPolicy.allowsSuggestions(text or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD))
        assertEquals(false, LearningPolicy.allowsSuggestions(text or android.text.InputType.TYPE_TEXT_VARIATION_URI))
        assertEquals(false, LearningPolicy.allowsSuggestions(android.text.InputType.TYPE_CLASS_NUMBER))
        // Incognito only forbids learning.
        assertEquals(true, LearningPolicy.allowsSuggestions(text))
        assertEquals(false, LearningPolicy.allowsLearning(text, LearningPolicy.IME_FLAG_NO_PERSONALIZED_LEARNING))
    }
}
