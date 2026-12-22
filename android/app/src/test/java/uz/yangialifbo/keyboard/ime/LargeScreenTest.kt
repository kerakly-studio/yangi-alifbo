package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.model.ScreenClass
import kotlin.math.tan

/** The screen classes and the plate width, with the real devices of IPAD_PLAN.md, section 3. */
class LargeScreenTest {

    private fun classify(width: Float, shortest: Float) = LargeScreen.classify(width, shortest)

    @Test
    fun phonesStayPhonesInBothOrientations() {
        assertEquals(ScreenClass.PHONE, classify(411f, 411f)) // portrait
        assertEquals(ScreenClass.PHONE, classify(914f, 411f)) // landscape: wide, but short
        assertEquals(ScreenClass.PHONE, classify(640f, 360f)) // small phone, landscape
    }

    @Test
    fun aFloatingOrNarrowKeyboardIsAPhoneOnAnyDevice() {
        assertEquals(ScreenClass.PHONE, classify(360f, 1032f)) // floating keyboard on a 13 inch iPad
        assertEquals(ScreenClass.PHONE, classify(599f, 834f))
    }

    @Test
    fun elevenInchClassTabletsAreMedium() {
        assertEquals(ScreenClass.MEDIUM, classify(800f, 800f)) // Pixel Tablet, portrait
        assertEquals(ScreenClass.MEDIUM, classify(1280f, 800f)) // Pixel Tablet, landscape
        assertEquals(ScreenClass.MEDIUM, classify(834f, 834f)) // iPad Pro 11, portrait
        assertEquals(ScreenClass.MEDIUM, classify(1194f, 834f)) // iPad Pro 11, landscape: wider than a 13 inch in portrait
        assertEquals(ScreenClass.MEDIUM, classify(744f, 744f)) // iPad mini
        assertEquals(ScreenClass.MEDIUM, classify(600f, 600f)) // the lower edge
    }

    @Test
    fun thirteenInchClassTabletsAreLarge() {
        assertEquals(ScreenClass.LARGE, classify(1032f, 1032f)) // iPad Pro 13, portrait
        assertEquals(ScreenClass.LARGE, classify(1376f, 1032f)) // iPad Pro 13, landscape
        assertEquals(ScreenClass.LARGE, classify(900f, 900f)) // the lower edge
    }

    @Test
    fun aNarrowWindowOnALargeTabletStepsDown() {
        assertEquals(ScreenClass.MEDIUM, classify(899f, 1032f)) // Stage Manager window
        assertEquals(ScreenClass.MEDIUM, classify(700f, 1032f))
        assertEquals(ScreenClass.PHONE, classify(500f, 1032f))
    }

    @Test
    fun aPhoneIsNeverNarrowed() {
        assertEquals(1000f, LargeScreen.plateWidthPx(1000f, 2f, 360f), 0f)
        assertEquals(1828f, LargeScreen.plateWidthPx(1828f, 2.625f, 411f), 0f) // 914 dp landscape phone
    }

    @Test
    fun thePlateIsNarrowedToTheClassMaximum() {
        val density = 2f
        // Pixel Tablet landscape: 1280 dp wide, medium: 900 dp.
        assertEquals(900f * density, LargeScreen.plateWidthPx(1280f * density, density, 800f), 0.01f)
        // iPad Pro 13 landscape: 1376 pt wide, large: 1040.
        assertEquals(1040f * density, LargeScreen.plateWidthPx(1376f * density, density, 1032f), 0.01f)
    }

    @Test
    fun aViewNarrowerThanTheMaximumIsUsedWhole() {
        val density = 2f
        assertEquals(800f * density, LargeScreen.plateWidthPx(800f * density, density, 800f), 0.01f) // medium, portrait
        assertEquals(1032f * density, LargeScreen.plateWidthPx(1032f * density, density, 1032f), 0.01f) // large, portrait
    }

    @Test
    fun anUnmeasuredViewStaysAsItIs() {
        assertEquals(0f, LargeScreen.plateWidthPx(0f, 2f, 800f), 0f)
        assertEquals(500f, LargeScreen.plateWidthPx(500f, 0f, 800f), 0f)
    }

    @Test
    fun theFlickRatioIsTheTangentOfTheFlickAngle() {
        val expected = tan(Math.toRadians(TouchTuning.FLICK_MAX_ANGLE_DEG.toDouble())).toFloat()
        assertEquals(expected, TouchTuning.FLICK_MAX_SIDEWAYS_RATIO, 0.001f)
    }

    @Test
    fun theFlickTuningIsInOrder() {
        assertTrue(TouchTuning.FLICK_RELEASE_DISTANCE < TouchTuning.FLICK_MIN_DISTANCE)
        assertTrue(TouchTuning.PLATE_MEDIUM_DP < TouchTuning.PLATE_LARGE_DP)
        assertTrue(TouchTuning.PLATE_MEDIUM_DP >= LargeScreen.MIN_TABLET_WIDTH_DP)
    }
}
