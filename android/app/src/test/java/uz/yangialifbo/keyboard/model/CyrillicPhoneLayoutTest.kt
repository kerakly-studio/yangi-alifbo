package uz.yangialifbo.keyboard.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import uz.yangialifbo.keyboard.ime.KeyHitTester
import uz.yangialifbo.keyboard.ime.PlacedKey
import uz.yangialifbo.keyboard.ime.TouchTuning

/** The phone's `uz_cyrl`: the Russian rows, the Uzbek letters in the toolbar. */
class CyrillicPhoneLayoutTest {

    private val cyrillic = Languages.byId("uz_cyrl")

    private fun layout(layer: LayerState = LayerState.LETTERS) =
        KeyboardLayouts.of(layer, cyrillic, suggestionsEnabled = true)

    private fun KeyRow.letters() = keys.filter { it.type == KeyType.LETTER }

    private fun key(label: String) = layout().visualRows.flatMap { it.keys }.first { it.label == label }

    @Test
    fun rowsAreRussianAndTheUzbekLettersAreInTheToolbar() {
        val rows = layout().visualRows
        assertEquals("ўқғҳъ", rows[0].letters().joinToString("") { it.label })
        assertEquals(
            listOf("йцукенгшщзх", "фывапролджэ", "ячсмитьбю"),
            rows.subList(1, 4).map { row -> row.letters().joinToString("") { it.label } },
        )
        assertEquals(listOf("Ў", "Қ", "Ғ", "Ҳ", "Ъ"), rows[0].letters().map { it.displayLabel(ShiftState.SHIFTED) })
    }

    @Test
    fun thereIsOneToolbarRowEvenWithSuggestionsOn() {
        for (layer in LayerState.entries) assertEquals(layer.name, 1, layout(layer).toolbarRows.size)
    }

    @Test
    fun longPressAndDigits() {
        assertEquals(listOf("5", "ё"), key("е").longPress)
        assertEquals(listOf("ъ"), key("ь").longPress)
        assertEquals("0", key("з").hint)
        assertNull(key("х").hint)
    }

    @Test
    fun everyKeyCenterAndNearCenterHitsItsOwnKey() {
        val width = 360f
        val keys = layout().visualRows.flatMapIndexed { rowIndex, row ->
            val unit = width / row.totalWeight
            var x = 0f
            row.keys.mapNotNull { key ->
                val left = x
                x += key.weight * unit
                if (key.type == KeyType.SPACER) return@mapNotNull null
                PlacedKey(key, left + 3f, rowIndex * 68f, x - 3f, rowIndex * 68f + 56f, inToolbar = rowIndex == 0)
            }
        }
        val tester = KeyHitTester(
            keys, width,
            horizontalShift = TouchTuning.HORIZONTAL_SHIFT,
            verticalShift = TouchTuning.VERTICAL_SHIFT,
            centerRamp = TouchTuning.CENTER_RAMP,
        )
        for (key in keys) {
            for (dx in listOf(-0.2f, 0f, 0.2f)) {
                assertSame(key.key.label, key, tester.resolve(key.centerX + dx * key.width, (key.top + key.bottom) / 2f))
            }
        }
    }
}
