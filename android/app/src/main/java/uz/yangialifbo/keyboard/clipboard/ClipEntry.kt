package uz.yangialifbo.keyboard.clipboard

/**
 * One remembered clipping.
 *
 * @param text the copied text; only text is ever kept, never images or files.
 * @param copiedAt wall-clock time of the copy, used for the one-hour expiry.
 * @param pinned pinned clippings stay at the top and never expire.
 */
data class ClipEntry(
    val text: String,
    val copiedAt: Long,
    val pinned: Boolean = false,
)
