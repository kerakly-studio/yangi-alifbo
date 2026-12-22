package uz.yangialifbo.keyboard.ime

import uz.yangialifbo.keyboard.model.Key
import uz.yangialifbo.keyboard.model.KeyType

/**
 * The three letter rows of `qwerty_uz` in a 360 px wide view, the same geometry as
 * `tools/adaptive_touch_sim/sim.py`: pitch 36, gap 6, caps 56 high on a 68 pitch.
 */
object QwertyUzFixture {
    const val VIEW_WIDTH = 360f
    private const val PITCH = 36f
    private const val GAP = 6f
    private const val CAP_H = 56f
    private const val ROW_PITCH = 68f

    private val rows: List<Pair<Float, List<Pair<String, Float>>>> = listOf(
        0f to "q ş e r t y u i o p".split(" ").map { it to 1f },
        0.5f to "a s d f g h j k l".split(" ").map { it to 1f },
        0f to listOf("<shift>" to 1.5f) + "z x ç v b n m".split(" ").map { it to 1f } + listOf("<bs>" to 1.5f),
    )

    /** Rows of keys, top to bottom. */
    val keyRows: List<List<PlacedKey>> = rows.mapIndexed { r, (offset, spec) ->
        var x = offset * PITCH
        spec.map { (label, units) ->
            val key = when (label) {
                "<shift>" -> Key(label = "⇧", output = "", type = KeyType.SHIFT)
                "<bs>" -> Key(label = "⌫", output = "", type = KeyType.BACKSPACE)
                else -> Key(label = label)
            }
            val placed = PlacedKey(key, x + GAP / 2, r * ROW_PITCH, x + units * PITCH - GAP / 2, r * ROW_PITCH + CAP_H)
            x += units * PITCH
            placed
        }
    }

    val keys: List<PlacedKey> = keyRows.flatten()

    fun tester(horizontalShift: Float = TouchTuning.HORIZONTAL_SHIFT, maxShift: Float = TouchTuning.LANG_MAX_SHIFT, hard: Float = TouchTuning.LANG_HARD_LIMIT) =
        KeyHitTester(
            keys, VIEW_WIDTH,
            horizontalShift = horizontalShift,
            verticalShift = TouchTuning.VERTICAL_SHIFT,
            centerRamp = TouchTuning.CENTER_RAMP,
            langMaxShift = maxShift,
            langHardLimit = hard,
        )

    fun key(label: String): PlacedKey = keys.first { it.key.label == label }
}
