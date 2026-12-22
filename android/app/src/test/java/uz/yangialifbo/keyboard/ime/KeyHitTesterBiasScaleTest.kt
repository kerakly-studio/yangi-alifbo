package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.adaptive.LanguageBias

/**
 * The touch zones and the language bias are relative to the key size (IPAD_PLAN.md, section 9.1): the same keyboard drawn 3 times as
 * wide must hold the same zones, so a tablet needs no tuning of its own. Scaled copies of the phone fixture are compared at
 * corresponding points.
 */
class KeyHitTesterBiasScaleTest {

    private fun scaled(sx: Float, sy: Float): Pair<KeyHitTester, List<PlacedKey>> {
        val keys = QwertyUzFixture.keys.map { it.copy(left = it.left * sx, right = it.right * sx, top = it.top * sy, bottom = it.bottom * sy) }
        val tester = KeyHitTester(
            keys, QwertyUzFixture.VIEW_WIDTH * sx,
            horizontalShift = TouchTuning.HORIZONTAL_SHIFT,
            verticalShift = TouchTuning.VERTICAL_SHIFT,
            centerRamp = TouchTuning.CENTER_RAMP,
        )
        return tester to keys
    }

    /** Every pair of neighbours moves the same way: the likelier right letter wins by a fixed count. */
    private fun bias() = LanguageBias(
        prefix = { "ya" },
        counts = { _, _, _, out -> out[0] = 3.0; out[1] = 30.0; true },
    ).also { it.begin() }

    private fun assertSameZones(sx: Float, sy: Float) {
        val (base, _) = scaled(1f, 1f)
        val (big, _) = scaled(sx, sy)
        var y = 2f
        while (y < 200f) {
            var x = 0.7f
            while (x < QwertyUzFixture.VIEW_WIDTH) {
                val a = base.resolve(x, y, bias())
                val infoA = base.lastBiasInfo.ambiguous to base.lastBiasInfo.changed
                val b = big.resolve(x * sx, y * sy, bias())
                val infoB = big.lastBiasInfo.ambiguous to big.lastBiasInfo.changed
                assertEquals("x=$x y=$y", a?.key?.label, b?.key?.label)
                assertEquals("flags x=$x y=$y", infoA, infoB)
                x += 1.3f
            }
            y += 7f
        }
    }

    @Test
    fun threeTimesAsWideHoldsTheSameZones() = assertSameZones(3f, 3f)

    @Test
    fun aWiderKeyboardWithTheSameRowHeightHoldsTheSameZones() = assertSameZones(3f, 1f)

    @Test
    fun theBoundariesScaleWithTheKeys() {
        val one = KeyHitTester.boundaries(QwertyUzFixture.keyRows[0], QwertyUzFixture.VIEW_WIDTH, TouchTuning.HORIZONTAL_SHIFT, TouchTuning.CENTER_RAMP)
        val three = KeyHitTester.boundaries(
            QwertyUzFixture.keyRows[0].map { it.copy(left = it.left * 3f, right = it.right * 3f) },
            QwertyUzFixture.VIEW_WIDTH * 3f, TouchTuning.HORIZONTAL_SHIFT, TouchTuning.CENTER_RAMP,
        )
        assertEquals(one.size, three.size)
        for (i in one.indices) assertEquals(one[i] * 3f, three[i], 0.01f)
        assertTrue(one.distinct().size > 1)
    }
}
