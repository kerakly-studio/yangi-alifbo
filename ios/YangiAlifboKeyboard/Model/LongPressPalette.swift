import Foundation

/// What a long press on a key offers, and which entry is under the finger when it opens (the same rule as
/// `LongPressPalette.kt`, LAYOUT_SPEC.md, long press): the letter that was pressed is part of the palette, right
/// above the finger and already selected, so lifting without moving types that letter; sliding left or right
/// picks another entry. A key that is not a letter (a symbol, the comma, the toolbar) keeps its own list and anchor.
enum LongPressPalette {

    /// The entries in reading order and the index of the one above the key (selected for a still finger).
    struct Result: Equatable {
        let entries: [String]
        let anchor: Int
    }

    /// True for a plain letter key: it gets its own letter in the palette.
    static func isLetterKey(_ key: Key) -> Bool {
        key.kind == .letter && key.top == nil && key.label.count == 1 && key.label.first?.isLetter == true
    }

    static func of(_ key: Key) -> Result {
        let options = key.longPress
        guard !options.isEmpty, isLetterKey(key) else {
            return Result(entries: options, anchor: key.longPressAnchor)
        }
        let base = key.label
        let others = options.filter { $0 != base }
        // A pinned palette names the entry that was above the key (`9` on `o`): the letter takes that place.
        let at = min(max(key.longPressAnchor, 0), others.count)
        return Result(entries: Array(others.prefix(at)) + [base] + Array(others.dropFirst(at)), anchor: at)
    }
}
