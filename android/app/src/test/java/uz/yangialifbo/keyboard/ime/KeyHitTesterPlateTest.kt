package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.model.Key
import uz.yangialifbo.keyboard.model.KeyType

/**
 * A tablet keeps the keyboard in a centred plate (see [LargeScreen]); a touch beside the plate
 * finds no key, so it types nothing and is never learned from (IPAD_PLAN.md, section 9.2).
 * On a phone, where the plate is the whole view, nothing changes.
 */
class KeyHitTesterPlateTest {

    private val shift = 100f
    private val viewWidth = QwertyUzFixture.VIEW_WIDTH + 2 * shift
    private val plateLeft = shift
    private val plateRight = shift + QwertyUzFixture.VIEW_WIDTH
    private val keyWidth = 30f // fixture: pitch 36, gap 6

    private val shiftedKeys: List<PlacedKey> = QwertyUzFixture.keys.map {
        it.copy(left = it.left + shift, right = it.right + shift)
    }

    private fun plateTester() = KeyHitTester(
        shiftedKeys, viewWidth,
        horizontalShift = TouchTuning.HORIZONTAL_SHIFT,
        verticalShift = TouchTuning.VERTICAL_SHIFT,
        centerRamp = TouchTuning.CENTER_RAMP,
        plateLeft = plateLeft,
        plateRight = plateRight,
    )

    private val rowY = 28f // middle of the first row

    @Test
    fun aTouchFarBesideThePlateFindsNothing() {
        val tester = plateTester()
        assertNull(tester.resolve(10f, rowY))
        assertNull(tester.resolve(plateLeft - 50f, rowY))
        assertNull(tester.resolve(plateRight + 50f, rowY))
        assertNull(tester.resolve(viewWidth, rowY))
    }

    @Test
    fun theSlopOutsideThePlateStillHitsTheOutermostKey() {
        val tester = plateTester()
        val slop = TouchTuning.EDGE_SLOP * keyWidth
        assertEquals("q", tester.resolve(plateLeft - slop + 0.5f, rowY)?.key?.label)
        assertEquals("p", tester.resolve(plateRight + slop - 0.5f, rowY)?.key?.label)
        assertNull(tester.resolve(plateLeft - slop - 0.5f, rowY))
        assertNull(tester.resolve(plateRight + slop + 0.5f, rowY))
    }

    @Test
    fun theSidePaddingInsideThePlateBelongsToTheOutermostKey() {
        val tester = plateTester()
        assertEquals("q", tester.resolve(plateLeft + 0.5f, rowY)?.key?.label)
        assertEquals("p", tester.resolve(plateRight - 0.5f, rowY)?.key?.label)
    }

    @Test
    fun theSlopAppliesInEveryRowAndAtAnyHeight() {
        val tester = plateTester()
        for (y in listOf(rowY, 68f + 28f, 136f + 28f, -20f, 400f)) {
            assertNull("y=$y", tester.resolve(10f, y))
            assertNull("y=$y", tester.resolve(viewWidth - 10f, y))
        }
    }

    @Test
    fun theZonesAreTheSameAsOnAViewTheSizeOfThePlate() {
        val plain = QwertyUzFixture.tester()
        val centred = plateTester()
        var x = 0.5f
        while (x < QwertyUzFixture.VIEW_WIDTH) {
            for (y in listOf(10f, 28f, 66f, 90f, 150f, 190f)) {
                val a = plain.resolve(x, y)?.key?.label
                val b = centred.resolve(x + shift, y)?.key?.label
                assertEquals("x=$x y=$y", a, b)
            }
            x += 1.7f
        }
    }

    @Test
    fun aBiasShiftsTheBoundariesTheSameWayInACentredPlate() {
        val bias = object : BoundaryBias {
            override fun shift(left: PlacedKey, right: PlacedKey): Float = 6f
        }
        val plain = QwertyUzFixture.tester()
        val centred = plateTester()
        var x = 0.5f
        while (x < QwertyUzFixture.VIEW_WIDTH) {
            val a = plain.resolve(x, rowY, bias)?.key?.label
            val b = centred.resolve(x + shift, rowY, bias)?.key?.label
            assertEquals("x=$x", a, b)
            x += 0.9f
        }
    }

    @Test
    fun aTouchBesideThePlateIsNotCountedAsAnAmbiguousOrChangedPress() {
        val tester = plateTester()
        val bias = object : BoundaryBias {
            override fun shift(left: PlacedKey, right: PlacedKey): Float = 6f
        }
        assertNotNull(tester.resolve(plateLeft + 40f, rowY, bias))
        assertNull(tester.resolve(10f, rowY, bias))
        assertFalse(tester.lastBiasInfo.ambiguous)
        assertFalse(tester.lastBiasInfo.changed)
    }

    @Test
    fun aViewTheSizeOfThePlateBehavesAsBefore() {
        // Phone: the plate is the whole view, so even a touch past the edge reaches the outermost key.
        val phone = QwertyUzFixture.tester()
        assertEquals("q", phone.resolve(-3f, rowY)?.key?.label)
        assertEquals("p", phone.resolve(QwertyUzFixture.VIEW_WIDTH + 3f, rowY)?.key?.label)
    }

    @Test
    fun theToolbarOnlyReachesInsideThePlate() {
        val toolbar = listOf(
            PlacedKey(Key(label = "e", type = KeyType.EMOJI_PICKER), plateLeft + 2f, 0f, plateLeft + 40f, 30f, inToolbar = true),
            PlacedKey(Key(label = "c", type = KeyType.CLIPBOARD), plateRight - 40f, 0f, plateRight - 2f, 30f, inToolbar = true),
        )
        val keys = toolbar + shiftedKeys.map { it.copy(top = it.top + 40f, bottom = it.bottom + 40f) }
        val tester = KeyHitTester(
            keys, viewWidth,
            plateLeft = plateLeft,
            plateRight = plateRight,
        )
        assertEquals(KeyType.EMOJI_PICKER, tester.resolve(plateLeft + 10f, 10f)?.key?.type)
        assertNull(tester.resolve(10f, 10f))
        assertNull(tester.resolve(viewWidth - 10f, 10f))
    }

    @Test
    fun boundariesAreMeasuredAgainstThePlateMiddle() {
        val plain = KeyHitTester.boundaries(QwertyUzFixture.keyRows[0], QwertyUzFixture.VIEW_WIDTH, 0.15f, 0.2f)
        val centred = KeyHitTester.boundaries(
            QwertyUzFixture.keyRows[0].map { it.copy(left = it.left + shift, right = it.right + shift) },
            QwertyUzFixture.VIEW_WIDTH, 0.15f, 0.2f, originX = shift,
        )
        assertEquals(plain.size, centred.size)
        for (i in plain.indices) assertEquals(plain[i] + shift, centred[i], 0.001f)
        assertTrue(plain.any { it != plain[0] })
    }
}
