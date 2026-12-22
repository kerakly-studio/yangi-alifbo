package uz.yangialifbo.keyboard.model

import android.text.InputType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NumberPadTest {

    private fun labels(row: KeyRow) = row.keys.map { it.label }

    @Test
    fun inputTypesMapToPadKinds() {
        val n = InputType.TYPE_CLASS_NUMBER
        assertEquals(FieldKind.NUMBER, FieldKind.of(n))
        assertEquals(FieldKind.NUMBER_SIGNED, FieldKind.of(n or InputType.TYPE_NUMBER_FLAG_SIGNED))
        assertEquals(FieldKind.DECIMAL, FieldKind.of(n or InputType.TYPE_NUMBER_FLAG_DECIMAL))
        assertEquals(FieldKind.DECIMAL_SIGNED, FieldKind.of(n or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED))
        assertEquals(FieldKind.NUMBER, FieldKind.of(n or InputType.TYPE_NUMBER_VARIATION_PASSWORD))
        assertEquals(FieldKind.PHONE, FieldKind.of(InputType.TYPE_CLASS_PHONE))
        assertEquals(FieldKind.DATETIME, FieldKind.of(InputType.TYPE_CLASS_DATETIME or InputType.TYPE_DATETIME_VARIATION_TIME))
        assertEquals(FieldKind.TEXT, FieldKind.of(InputType.TYPE_CLASS_TEXT))
        assertEquals(FieldKind.EMAIL, FieldKind.of(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS))
        assertTrue(FieldKind.entries.filter { it.isPad }.size == 6)
    }

    @Test
    fun numberPadIsTheGboardGrid() {
        val layout = KeyboardLayouts.of(LayerState.LETTERS, Languages.UZ_NEW, fieldKind = FieldKind.NUMBER)
        assertNull(layout.toolbar)
        assertEquals(4, layout.rows.size)
        assertEquals(listOf("1", "2", "3", "-"), labels(layout.rows[0]))
        assertEquals(listOf("4", "5", "6", "␣"), labels(layout.rows[1]))
        assertEquals(listOf("7", "8", "9", ""), labels(layout.rows[2]))
        assertEquals(listOf(",", "0", ".", ""), labels(layout.rows[3]))
        assertEquals(" ", layout.rows[1].keys[3].output)
        assertEquals(KeyType.BACKSPACE, layout.rows[2].keys[3].type)
        assertEquals(KeyType.ENTER, layout.rows[3].keys[3].type)
        // Four equal columns in every row.
        for (row in layout.rows) assertEquals(listOf(1f, 1f, 1f, 1f), row.keys.map { it.weight })
    }

    @Test
    fun everyNumberKindGetsTheSamePad() {
        val plain = NumberPad.of(FieldKind.NUMBER, Languages.UZ_NEW).rows.map(::labels)
        for (kind in listOf(FieldKind.NUMBER_SIGNED, FieldKind.DECIMAL, FieldKind.DECIMAL_SIGNED)) {
            assertEquals(kind.name, plain, NumberPad.of(kind, Languages.UZ_NEW).rows.map(::labels))
        }
    }

    @Test
    fun phoneAndDatePads() {
        val phone = NumberPad.of(FieldKind.PHONE, Languages.UZ_NEW)
        assertEquals(listOf("*", "0", ".", ""), phone.rows[3].keys.map { it.output })
        assertEquals(listOf("*", "#"), phone.rows[3].keys[0].longPress)
        assertEquals(listOf("0", "+"), phone.rows[3].keys[1].longPress)
        assertEquals("+", phone.rows[3].keys[1].hint)
        assertEquals("ABC", phone.rows[0].keys[1].hint)
        assertEquals("WXYZ", phone.rows[2].keys[2].hint)
        assertNull(phone.rows[0].keys[0].hint)
        val date = NumberPad.of(FieldKind.DATETIME, Languages.UZ_NEW)
        assertTrue(date.rows.flatMap { it.keys }.map { it.output }.containsAll(listOf(":", "/", "-", " ")))
    }

    @Test
    fun heightEqualsTheLetterKeyboard() {
        val letters = KeyboardLayouts.of(LayerState.LETTERS, Languages.UZ_NEW)
        for (kind in FieldKind.entries.filter { it.isPad }) {
            val pad = NumberPad.of(kind, Languages.UZ_NEW)
            assertEquals(kind.name, letters.heightUnits, pad.heightUnits, 0.001f)
        }
    }

    @Test
    fun everyDigitIsOnThePad() {
        val outputs = NumberPad.of(FieldKind.NUMBER, Languages.UZ_NEW).rows.flatMap { it.keys }.map { it.output }
        assertTrue(outputs.containsAll("0123456789".map { it.toString() }))
    }
}
