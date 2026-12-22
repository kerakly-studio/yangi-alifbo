package uz.yangialifbo.keyboard.model

/**
 * What the bottom row's two punctuation keys type: the period key right of the space
 * bar ([label], [output]) and the [comma] key on the left. Both keys offer the same
 * long-press palette.
 *
 * @param variants the palette entries in reading order, top row first.
 * @param anchor index of the entry that sits right above the key (and is selected for a
 *   still finger).
 * @param columns palette columns (see [Key.longPressColumns]); 0 for one plain row.
 * @param cellScale palette cell width, see [Key.longPressCellScale].
 * @param comma what the comma key left of the globe types.
 */
data class PunctuationKey(
    val label: String,
    val output: String,
    val variants: List<String>,
    val anchor: Int = 0,
    val columns: Int = 0,
    val cellScale: Float = 1f,
    val comma: String = ",",
)
