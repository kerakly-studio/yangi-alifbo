package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Test

class PopupCellWidthTest {

    private val row = 50f
    private val unlimited = 1000f

    @Test
    fun aCellIsAsWideAsItsKey() {
        assertEquals(80, PopupCellWidth.of(80f, 1f, 1f, row, unlimited))
    }

    @Test
    fun aNarrowKeyGetsTheMinimumCell() {
        assertEquals(40, PopupCellWidth.of(20f, 1f, 1f, row, unlimited)) // 0.8 of a row
    }

    @Test
    fun aKeyWithItsOwnScaleUsesAShareOfAOneUnitKey() {
        // A 1.25 unit key of 100 px: a one-unit key is 80 px, a half-scale cell 40 px.
        assertEquals(40, PopupCellWidth.of(100f, 1.25f, 0.5f, row, unlimited))
    }

    @Test
    fun aWideKeyIsCappedOnATablet() {
        assertEquals(72, PopupCellWidth.of(116f, 1f, 1f, row, 72f))
        assertEquals(72, PopupCellWidth.of(150f, 1f, 1.5f, row, 72f)) // the scale branch is capped too
    }

    @Test
    fun aKeyBelowTheCapIsNotChanged() {
        assertEquals(60, PopupCellWidth.of(60f, 1f, 1f, row, 72f))
    }

    @Test
    fun aPhoneKeyIsNeverTouchedByTheDefaultCap() {
        // The base cap (120 dp) is wider than any phone key; 82 dp is a landscape phone's.
        val density = 2.625f
        assertEquals((82f * density).toInt(), PopupCellWidth.of(82f * density, 1f, 1f, 44f * density, 120f * density))
    }
}
