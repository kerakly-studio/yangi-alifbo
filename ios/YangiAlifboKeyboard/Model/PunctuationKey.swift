import CoreGraphics
import Foundation

/// What the bottom row's punctuation key types and offers on a long press
/// (mirrors `PunctuationKey.kt` and `CommonKeys.punctuationKey`).
struct PunctuationKey: Equatable {
    let label: String
    let output: String
    /// Palette entries in reading order, top row first.
    let variants: [String]
    /// The entry that sits right above the key (and is typed by a still finger).
    let anchor: Int
    /// Palette columns, `0` for one plain row.
    let columns: Int
    let cellScale: CGFloat

    // The comma key's palette: the top row, three marks, right-aligned...
    private static let topMarks = [":", ";", "-"]
    // ...above the bottom row, the one nearest the key, with the period above it.
    private static let bottomMarks = ["!", "?", ".", UzAlphabet.tutuq]
    private static let paletteColumns = 4
    private static let cellScale: CGFloat = 0.78
    private static let urlVariants = [",", "/", "-", "_", ":"]
    private static let emailVariants = [",", "@", "-", "_"]

    /// Long-press entries of the comma key in the default case.
    static let commaVariants = topMarks + bottomMarks
    static let commaAnchor = topMarks.count + bottomMarks.firstIndex(of: ".")!

    /// The punctuation key for a field and a language.
    ///
    /// - Text: a comma. The palette is two rows of narrow cells, `: ; -` over
    ///   `! ? . ʼ`, with the period right above the key.
    /// - URL and e-mail: a period; the entry above the key is `/` in a URL and `@`
    ///   in an e-mail address.
    /// - A language with its own marks (Arabic, Persian) keeps both lists: tashkil
    ///   above, the comma marks mirrored so the primary one sits above the key.
    static func make(field: FieldKind,
                     commaOverride: [String] = [],
                     periodOverride: [String] = []) -> PunctuationKey {
        switch field {
        case .url:
            return PunctuationKey(label: ".", output: ".", variants: urlVariants,
                                  anchor: urlVariants.firstIndex(of: "/")!,
                                  columns: urlVariants.count, cellScale: cellScale)
        case .email:
            return PunctuationKey(label: ".", output: ".", variants: emailVariants,
                                  anchor: emailVariants.firstIndex(of: "@")!,
                                  columns: emailVariants.count, cellScale: cellScale)
        case .text, .number, .decimal, .phone:
            break
        }
        if commaOverride.isEmpty && periodOverride.isEmpty {
            return PunctuationKey(label: ",", output: ",", variants: commaVariants,
                                  anchor: commaAnchor, columns: paletteColumns,
                                  cellScale: cellScale)
        }
        let top = periodOverride.isEmpty ? topMarks : periodOverride
        let bottom = commaOverride.isEmpty ? bottomMarks : commaOverride.reversed() + ["."]
        let anchorInBottom = commaOverride.isEmpty
            ? bottomMarks.firstIndex(of: ".")!
            : commaOverride.count - 1
        return PunctuationKey(label: ",", output: ",", variants: top + bottom,
                              anchor: top.count + anchorInBottom, columns: bottom.count,
                              cellScale: cellScale)
    }
}
