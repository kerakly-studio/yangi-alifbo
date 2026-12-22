import Foundation

/// Which symbols are drawn larger and bold because their glyph is tiny and sits high in its box
/// (the same rule as `GlyphKinds.kt`).
enum GlyphKinds {
    /// The tutuq belgisi (U+02BC) and the straight single and double quote; not the backtick, a tall glyph.
    static let marks: Set<String> = ["\u{02BC}", "'", "\""]

    /// How much larger than the letters a mark is drawn.
    static let markScale: CGFloat = 2.0

    static func isMark(_ glyph: String) -> Bool { marks.contains(glyph) }
}
