package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.model.Key
import uz.yangialifbo.keyboard.model.LargeLayouts
import uz.yangialifbo.keyboard.model.ScreenClass

/** The tablet sizes are the system keyboard's, measured on the 13 and 11 inch iPad simulators. */
class TabletSizingTest {

    @Test
    fun aPhoneHasNoTabletSizes() {
        assertNull(TabletSizing.of(ScreenClass.PHONE))
    }

    @Test
    fun theLargeClassMatchesTheThirteenInchSystemKeyboard() {
        val s = TabletSizing.of(ScreenClass.LARGE)!!
        assertEquals(61f, s.keyHeight, 0f)
        assertEquals(7f, s.keyGap, 0f)
        assertEquals(7f, s.rowGap, 0f)
        // The geometry adds half a gap around every key: the first key is 3.5 from the edge.
        assertEquals(3.5f, s.sidePadding + s.keyGap / 2f, 0f)
        assertEquals(5.5f, s.verticalPadding + s.rowGap / 2f, 0f)
        assertEquals(22f, s.letterFont, 0f)
    }

    @Test
    fun theMediumClassMatchesTheElevenInchSystemKeyboard() {
        val s = TabletSizing.of(ScreenClass.MEDIUM)!!
        assertEquals(55.5f, s.keyHeight, 0f)
        assertEquals(10f, s.keyGap, 0f)
        assertEquals(9f, s.rowGap, 0f)
        assertEquals(9f, s.sidePadding + s.keyGap / 2f, 0f)
        assertEquals(5.5f, s.verticalPadding + s.rowGap / 2f, 0f)
    }

    @Test
    fun theNumberRowIsFortyFiveAndAHalfPointsTall() {
        // pitch 68 times the factor, minus the 7 gap: the key
        assertEquals(45.5f, 68f * TabletSizing.NUMBER_ROW_FACTOR - 7f, 0.01f)
    }

    @Test
    fun numberRowKeysAreRecognised() {
        assertTrue(LargeLayouts.isNumberRowKey(Key(label = "5", top = "%")))
        assertTrue(LargeLayouts.isNumberRowKey(Key(label = "-", top = "_")))
        assertFalse(LargeLayouts.isNumberRowKey(Key(label = "/", top = "?")))
    }
}
