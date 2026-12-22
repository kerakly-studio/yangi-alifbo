package uz.yangialifbo.keyboard.model

/**
 * One horizontal row of [Key]s. Weights are normalised inside the row when measured.
 *
 * @param heightFactor share of the preset row height this row takes; the toolbar is a
 *   lower row than the letter rows.
 */
data class KeyRow(val keys: List<Key>, val heightFactor: Float = 1f) {

    /** Sum of the row's key weights; used to convert a weight into pixels. */
    val totalWeight: Float = keys.fold(0f) { acc, key -> acc + key.weight }

    constructor(vararg keys: Key) : this(keys.toList())
}
