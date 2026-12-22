package uz.yangialifbo.keyboard.model

import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.model.Key.Companion.WEIGHT_NORMAL

/**
 * The number pad shown instead of the letters in number, phone and date fields, laid out
 * as on Gboard: three columns of digits and a fourth column of actions.
 *
 * ```
 * Number, decimal:        Phone:                   Date / time:
 * 1  2  3  -              1  2ABC 3DEF  -          1  2  3  -
 * 4  5  6  ␣              4GHI 5JKL 6MNO ␣         4  5  6  ␣
 * 7  8  9  ⌫              7PQRS 8TUV 9WXYZ ⌫       7  8  9  ⌫
 * ,  0  .  ⏎              *#   0+    .    ⏎        /  0  :  ⏎
 * ```
 *
 * Every number field gets the same pad, as on Gboard; a field that only takes digits
 * ignores the rest by itself. There is no toolbar: the four rows share its height, so
 * the pad is exactly as tall as the letter keyboard and nothing jumps when the focus
 * moves between fields.
 */
object NumberPad {

    /** Small letters drawn in the corner of the phone digits, as on a phone dial. */
    private val DIAL_LETTERS = mapOf(
        '2' to "ABC", '3' to "DEF", '4' to "GHI", '5' to "JKL",
        '6' to "MNO", '7' to "PQRS", '8' to "TUV", '9' to "WXYZ",
    )

    fun of(kind: FieldKind, language: KeyboardLanguage, toolbarUnits: Float = ToolbarBuilder.HEIGHT_FACTOR): KeyboardLayout {
        // Four pad rows fill the room of the toolbar plus the four letter rows.
        val rowFactor = (toolbarUnits + 4f) / 4f
        fun row(keys: List<Key>) = KeyRow(keys, rowFactor)
        require(kind.isPad) { "$kind has no number pad" }
        val phone = kind == FieldKind.PHONE
        fun digitOf(c: Char) = digit(c, hint = if (phone) DIAL_LETTERS[c] else null)
        val actions = listOf(symbol("-"), space(), backspace())
        val rows = ArrayList<KeyRow>()
        for ((index, digits) in listOf("123", "456", "789").withIndex()) {
            rows += row(digits.map(::digitOf) + actions[index])
        }
        rows += when (kind) {
            FieldKind.PHONE -> row(
                listOf(
                    symbol("*", label = "* #", longPress = listOf("*", "#")),
                    digit('0', hint = "+", longPress = listOf("0", "+")),
                    symbol("."),
                    enterKey(),
                ),
            )
            FieldKind.DATETIME -> row(listOf(symbol("/"), digit('0'), symbol(":"), enterKey()))
            else -> row(listOf(symbol(","), digit('0'), symbol("."), enterKey()))
        }
        return KeyboardLayout(LayerState.LETTERS, rows)
    }

    private fun digit(c: Char, hint: String? = null, longPress: List<String> = emptyList()) =
        Key(label = c.toString(), longPress = longPress, hint = hint)

    private fun symbol(output: String, label: String = output, longPress: List<String> = emptyList()) =
        Key(label = label, output = output, longPress = longPress)

    /** A plain space: typed as text, so the double-space period never fires in a number. */
    private fun space(): Key = symbol(" ", label = "␣")

    private fun backspace(): Key = CommonKeys.backspaceKey().copy(weight = WEIGHT_NORMAL)

    private fun enterKey(): Key =
        Key(label = "", output = "", weight = WEIGHT_NORMAL, type = KeyType.ENTER, iconRes = R.drawable.ic_key_enter)
}
