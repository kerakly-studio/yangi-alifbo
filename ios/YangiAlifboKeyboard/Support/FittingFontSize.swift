import UIKit

/// Shrinks a label's font until a given text fits one line inside a width.
///
/// Built for the Enter key (v1.3 fix): its localised title varies wildly in
/// length ("Next" vs "Подключиться" vs "Qoʻngʻiroq"), and `UILabel`'s own
/// `adjustsFontSizeToFitWidth` + a fixed `minimumScaleFactor` was not trusted
/// to always avoid truncation or spilling into the neighbouring key — a
/// magic scale factor that works for one language can fail for another. This
/// measures the actual text instead of guessing a ratio.
enum FittingFontSize {

    /// The largest size (system font, `weight`) at or below `baseSize` that
    /// still measures `text` as narrower than `maxWidth`; falls back to
    /// `minimumSize` when nothing larger fits.
    static func fit(_ text: String,
                    maxWidth: CGFloat,
                    baseSize: CGFloat,
                    minimumSize: CGFloat,
                    weight: UIFont.Weight = .semibold,
                    step: CGFloat = 0.5) -> CGFloat {
        guard maxWidth > 0, !text.isEmpty, baseSize > minimumSize else {
            return max(minimumSize, min(baseSize, minimumSize))
        }
        var size = baseSize
        while size > minimumSize {
            if width(of: text, fontSize: size, weight: weight) <= maxWidth {
                return size
            }
            size -= step
        }
        return minimumSize
    }

    private static func width(of text: String, fontSize: CGFloat, weight: UIFont.Weight) -> CGFloat {
        let font = UIFont.systemFont(ofSize: fontSize, weight: weight)
        return (text as NSString).size(withAttributes: [.font: font]).width
    }
}
