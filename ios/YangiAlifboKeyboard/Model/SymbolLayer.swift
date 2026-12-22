import Foundation

/// The two symbol pages reached through `?123`, laid out like the iPhone's
/// (mirrors `SymbolLayers.kt`):
///
///     page 1 (?123)          page 2 (#+=)
///     1 2 3 4 5 6 7 8 9 0    [ ] { } # % ^ * + =
///     - / : ; ( ) $ & @ "    _ \ | ~ < > € £ ¥ •
///     #+=  . , ? ! ʼ  ⌫      123  . , ? ! ʼ  ⌫
///
/// The five marks of the third row are wider than a letter key. Both pages have the
/// **same row count as the letter layer**, so switching between `ABC` and `?123` never
/// resizes the keyboard.
enum SymbolLayer {

    private static let page1Row: [String] = ["-", "/", ":", ";", "(", ")", "$", "&", "@", "\""]

    private static let page2Rows: [[String]] = [
        ["[", "]", "{", "}", "#", "%", "^", "*", "+", "="],
        ["_", "\\", "|", "~", "<", ">", "€", "£", "¥", "•"]
    ]

    /// The third row's five marks, the same on both pages.
    static let marks: [String] = [".", ",", "?", "!", UzAlphabet.tutuq]

    /// Width of each mark: with two 1.5 framing keys the row adds up to 10.
    static let markWeight: CGFloat = 1.4

    /// The rows above the third one.
    ///
    /// With the permanent number row on, page one drops its own digit row and splits
    /// its punctuation over two rows of five, keeping the height of the letter layer.
    static func contentRows(page: Int, numberRow: Bool) -> [[String]] {
        if page == 0 {
            return numberRow
                ? chunked(page1Row, [5, 5])
                : [UzAlphabet.row1Hints, page1Row]
        }
        return page2Rows
    }

    /// Long press on a symbol: its own glyph first (it sits right above the key), then
    /// the extras.
    static func longPress(for symbol: String) -> [String] {
        switch symbol {
        case ".": return [".", "…"]
        case "?": return ["?", "¿"]
        case "!": return ["!", "¡"]
        case UzAlphabet.tutuq: return [UzAlphabet.tutuq, "'", "\u{2018}", "\u{2019}", "\u{201A}"]
        case "\"": return ["\"", "\u{201C}", "\u{201D}", "\u{201E}", "«", "»"]
        case "-": return ["-", "–", "—", "•"]
        case "$": return ["$", "€", "£", "¥", "₽", "₸", "₹", "¢"]
        case "0": return ["0", "°"]
        default: return []
        }
    }

    /// The apostrophe and its variants: typing one on a symbol page goes back to the letters.
    private static let apostrophes: Set<String> = [UzAlphabet.tutuq, "'", "\u{2018}", "\u{2019}", "\u{201A}"]

    static func returnsToLetters(after text: String) -> Bool {
        apostrophes.contains(text)
    }

    /// Splits `items` into consecutive rows of the given sizes; nothing is dropped.
    static func chunked(_ items: [String], _ sizes: [Int]) -> [[String]] {
        var index = 0
        return sizes.map { size in
            let end = min(index + size, items.count)
            defer { index = end }
            return Array(items[index..<end])
        }
    }
}
