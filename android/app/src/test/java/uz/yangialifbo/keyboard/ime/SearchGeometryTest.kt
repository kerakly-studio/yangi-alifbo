package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Test
import uz.yangialifbo.keyboard.model.Key

class SearchGeometryTest {

    private val toolbar = PlacedKey(Key("t"), 0f, 0f, 10f, 40f, inToolbar = true)
    private val first = PlacedKey(Key("a"), 0f, 40f, 10f, 90f)
    private val last = PlacedKey(Key("b"), 0f, 90f, 10f, 140f)

    @Test
    fun rowsShrinkToFitAndKeepTheHeight() {
        val keys = SearchGeometry.below(listOf(toolbar, first, last), stripsBottom = 40f, height = 140f, top = 60f)
        assertEquals(listOf("a", "b"), keys.map { it.key.label })
        assertEquals(60f, keys[0].top, 0.01f)
        assertEquals(100f, keys[0].bottom, 0.01f)
        assertEquals(140f, keys[1].bottom, 0.01f)
    }

    @Test
    fun tallStripsLeaveTheRowsWhereTheyAre() {
        assertEquals(listOf(first, last), SearchGeometry.below(listOf(toolbar, first, last), 40f, 140f, 30f))
    }
}
