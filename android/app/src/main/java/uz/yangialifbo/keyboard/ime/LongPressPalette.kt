package uz.yangialifbo.keyboard.ime

import uz.yangialifbo.keyboard.model.Key
import uz.yangialifbo.keyboard.model.KeyType

/**
 * What a long press on a key offers, and which entry is under the finger when it opens. The rule of the
 * system keyboards (LAYOUT_SPEC.md, long press): the letter that was pressed is part of the palette, right
 * above the finger and already selected, so lifting without moving types that letter; sliding left or right
 * picks another entry. A key that is not a letter (a symbol, the comma, the toolbar) keeps its own list and
 * anchor.
 */
object LongPressPalette {

    /** The entries in reading order and the index of the one above the key (and selected for a still finger). */
    data class Result(val entries: List<String>, val anchor: Int)

    /** True for a plain letter key: it gets its own letter in the palette. */
    fun isLetterKey(key: Key): Boolean =
        key.type == KeyType.LETTER && key.top == null && key.label.length == 1 && key.label[0].isLetter()

    /**
     * @param options the key's long-press entries, already in the casing the keyboard is in.
     * @param base the key's own letter in the same casing.
     */
    fun of(key: Key, options: List<String>, base: String): Result {
        if (options.isEmpty() || !isLetterKey(key)) return Result(options, key.longPressAnchor)
        val others = options.filter { it != base }
        // A pinned palette names the entry that was above the key (`9` on `o`): the letter takes that place.
        val at = key.longPressAnchor.coerceIn(0, others.size)
        return Result(others.take(at) + base + others.drop(at), at)
    }
}
