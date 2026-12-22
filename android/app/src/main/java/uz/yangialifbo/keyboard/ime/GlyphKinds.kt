package uz.yangialifbo.keyboard.ime

/** Which symbols the renderer draws larger and bold because their glyph is tiny and sits high in its box. */
object GlyphKinds {
    /** The tutuq belgisi (U+02BC) and the straight single and double quote; not the backtick, which is a tall glyph. */
    val MARKS: Set<String> = setOf("\u02BC", "'", "\"")
}
