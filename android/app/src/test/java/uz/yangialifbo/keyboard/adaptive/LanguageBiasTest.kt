package uz.yangialifbo.keyboard.adaptive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.ime.PlacedKey
import uz.yangialifbo.keyboard.ime.QwertyUzFixture
import uz.yangialifbo.keyboard.model.Key
import uz.yangialifbo.keyboard.model.KeyType
import kotlin.math.ln

class LanguageBiasTest {

    private val x = QwertyUzFixture.key("x")
    private val z = QwertyUzFixture.key("z")

    private fun bias(prefix: String?, ni: Double, nj: Double, known: Boolean = true, params: LanguageBias.Params = LanguageBias.Params()) =
        LanguageBias(
            prefix = { prefix },
            counts = { _, _, _, out -> out[0] = ni; out[1] = nj; known },
            params = params,
        ).also { it.begin() }

    @Test
    fun theShiftIsTheBayesFormula() {
        val w = minOf(z.width, x.width).toDouble()
        val d = (x.centerX - z.centerX).toDouble()
        val expected = (0.2 * w) * (0.2 * w) / d * 2.0 * (25.0 / 29.0) * ln(20.5 / 5.5)
        assertEquals(expected, bias("ya", 20.0, 5.0).shift(z, x).toDouble(), 1e-4)
    }

    @Test
    fun theLikelierKeyGrowsAndTheShiftIsAntisymmetric() {
        val toLeft = bias("ya", 30.0, 3.0).shift(z, x)
        val toRight = bias("ya", 3.0, 30.0).shift(z, x)
        assertTrue(toLeft > 0f)
        assertEquals(-toLeft, toRight, 1e-5f)
        assertEquals(0f, bias("ya", 10.0, 10.0).shift(z, x), 1e-6f)
    }

    @Test
    fun noEvidenceMeansNoOpinion() {
        assertEquals(0f, bias("ya", 1.0, 1.5).shift(z, x), 0f)        // N = 2.5 < N_MIN
        assertEquals(0f, bias("ya", 0.0, 0.0).shift(z, x), 0f)
        assertTrue(bias("ya", 2.0, 1.0).shift(z, x) != 0f)            // N = 3
        assertEquals(0f, bias("ya", 20.0, 5.0, known = false).shift(z, x), 0f)
    }

    @Test
    fun anUnknownOrTooShortPrefixMeansNoOpinion() {
        assertEquals(0f, bias(null, 20.0, 5.0).shift(z, x), 0f)
        assertEquals(0f, bias("", 20.0, 5.0).shift(z, x), 0f)
        assertEquals(0f, bias("a", 20.0, 5.0, params = LanguageBias.Params(minPrefix = 2)).shift(z, x), 0f)
    }

    @Test
    fun onlyPlainLetterKeysHaveAnOpinion() {
        val bias = bias("ya", 20.0, 5.0)
        val shift = QwertyUzFixture.keys.first { it.key.type == KeyType.SHIFT }
        val comma = PlacedKey(Key(label = ",", type = KeyType.COMMA), 0f, 0f, 30f, 56f)
        val digit = PlacedKey(Key(label = "1"), 40f, 0f, 70f, 56f)
        val two = PlacedKey(Key(label = "ab"), 80f, 0f, 110f, 56f)
        assertEquals(0f, bias.shift(shift, z), 0f)
        assertEquals(0f, bias.shift(z, comma), 0f)
        assertEquals(0f, bias.shift(z, digit), 0f)
        assertEquals(0f, bias.shift(z, two), 0f)
    }

    @Test
    fun thePrefixIsReadOncePerTouch() {
        var reads = 0
        val bias = LanguageBias({ reads++; "ya" }, { _, _, _, out -> out[0] = 9.0; out[1] = 1.0; true })
        bias.begin()
        bias.shift(z, x)
        bias.shift(z, x)
        assertEquals(1, reads)
    }

    // region Scale (IPAD_PLAN.md, section 9.1)

    private fun pair(width: Float, gap: Float): Pair<PlacedKey, PlacedKey> {
        val left = PlacedKey(Key(label = "z"), 0f, 0f, width, 56f)
        val right = PlacedKey(Key(label = "x"), width + gap, 0f, 2 * width + gap, 56f)
        return left to right
    }

    private fun shiftOver(width: Float, gap: Float): Float {
        val (l, r) = pair(width, gap)
        return bias("ya", 20.0, 5.0).shift(l, r)
    }

    @Test
    fun theShiftIsProportionalToTheKeyWidth() {
        // Keys of 70, 86 and 116 dp, the gap in proportion: shift / width is the same.
        val ratios = listOf(70f, 86f, 116f).map { w -> shiftOver(w, w * 0.12f) / w }
        for (r in ratios) assertEquals(ratios[0], r, ratios[0] * 0.001f)
    }

    @Test
    fun withAFixedGapTheRatioStaysWithinAFewPercent() {
        val ratios = listOf(70f, 86f, 116f).map { w -> shiftOver(w, 8f) / w }
        for (r in ratios) assertEquals(ratios[0], r, ratios[0] * 0.08f)
    }

    @Test
    fun threeTimesTheWidthGivesThreeTimesTheShift() {
        assertEquals(shiftOver(30f, 6f) * 3f, shiftOver(90f, 18f), 0.001f)
    }

    // endregion
}
