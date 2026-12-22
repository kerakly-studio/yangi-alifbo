package uz.yangialifbo.keyboard.ime

/**
 * The shrink-to-fit loop behind a key's label, pulled out of [KeyboardRenderer] so it
 * can be driven by any width-measuring function — the real `Paint.measureText` at
 * runtime, a synthetic one in tests.
 *
 * Without this, a long IME action word (`Keyingi`, `Search`) drawn at a fixed size
 * overflows a key's width and visibly collides with its neighbour.
 */
object TextFitter {

    /**
     * Shrinks from [startSize] in steps of [step] until [measure] reports the label fits
     * inside [availableWidth], or [minSize] is reached.
     *
     * @param measure width of [label] at a given text size; pure and side-effect free.
     */
    fun fit(
        label: String,
        startSize: Float,
        availableWidth: Float,
        minSize: Float,
        step: Float,
        measure: (label: String, size: Float) -> Float,
    ): Float {
        if (label.isEmpty() || availableWidth <= 0f) return startSize
        var size = startSize
        while (size > minSize && measure(label, size) > availableWidth) {
            size -= step
        }
        return size.coerceAtLeast(minSize)
    }
}
