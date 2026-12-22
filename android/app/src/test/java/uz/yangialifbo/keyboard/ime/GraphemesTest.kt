package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Test

/** One backspace must remove one whole emoji, and nothing else changes. */
class GraphemesTest {

    private fun last(text: String) = Graphemes.lastLength(text)

    @Test
    fun emptyTextHasNothingToDelete() {
        assertEquals(0, last(""))
    }

    @Test
    fun ordinaryLettersAreOneUnitEach() {
        assertEquals(1, last("salom"))
        assertEquals(1, last("so'z ö"))
        assertEquals(1, last("ğ"))
        assertEquals(1, last("ʼ"))
    }

    @Test
    fun aPlainEmojiIsOneSurrogatePair() {
        assertEquals(2, last("hi 😊"))
    }

    @Test
    fun aVariationSelectorStaysWithItsBase() {
        assertEquals(2, last("a❤️")) // U+2764 U+FE0F
    }

    @Test
    fun aSkinToneStaysWithItsBase() {
        assertEquals(4, last("a👍🏽"))
    }

    @Test
    fun aKeycapIsOneCharacter() {
        assertEquals(3, last("x1️⃣")) // 1 U+FE0F U+20E3
    }

    @Test
    fun aFlagIsTwoRegionalIndicators() {
        assertEquals(4, last("go 🇺🇿"))
    }

    @Test
    fun twoFlagsInARowDeleteOneAtATime() {
        assertEquals(4, last("🇺🇿🇷🇺"))
        assertEquals(4, last("🇺🇿"))
    }

    @Test
    fun aLoneRegionalIndicatorIsDeletedAlone() {
        assertEquals(2, last("🇺🇿🇷")) // the second flag is still half typed
    }

    @Test
    fun aFamilyJoinedWithZeroWidthJoinersIsOneCharacter() {
        assertEquals(11, last("a👨‍👩‍👧‍👦")) // 4 pictographs + 3 joiners
    }

    @Test
    fun aSkinTonedFamilyIsOneCharacter() {
        assertEquals(19, last("👩🏽‍👩🏽‍👧🏽‍👦🏽"))
    }

    @Test
    fun theRainbowFlagIsOneCharacter() {
        assertEquals(6, last("🏳️‍🌈")) // flag, selector, joiner, rainbow
    }

    @Test
    fun aSubdivisionFlagWithTagsIsOneCharacter() {
        // England: black flag + tags g b e n g + cancel tag.
        assertEquals(14, last("x🏴󠁧󠁢󠁥󠁮󠁧󠁿"))
    }

    @Test
    fun aJoinerBetweenLettersDoesNotGlueThemTogether() {
        // Persian and Arabic type a zero-width joiner between letters.
        assertEquals(1, last("ب‍ب"))
        assertEquals(1, last("ب‍"))
    }

    @Test
    fun aCombiningDiacriticIsStillDeletedOnItsOwn() {
        assertEquals(1, last("ō"))
    }

    @Test
    fun aWindowCutInsideASurrogatePairDoesNotCrash() {
        assertEquals(2, last("\uDE0A😊")) // starts with a lone low surrogate
    }
}
