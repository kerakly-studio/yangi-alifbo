import SwiftUI
import UIKit

/// A miniature of one layout: the three letter rows drawn as tiny caps.
///
/// Reads `LanguageCatalog.rows(for:variant:)`, the same table the real keyboard
/// uses, so a preview can never drift from what the user will actually get.
/// It is reused for the layout picker, the language list and the background
/// preview (spec §5, §5a, §5b).
struct LayoutPreview: View {

    let rows: [[String]]
    var isSelected = false
    /// Cap colour for the background preview; `nil` uses the list look.
    var capColor: Color?
    /// Glyph colour for the background preview; `nil` uses the list look.
    var textColor: Color?
    /// The rounded plate behind the caps — off when the preview sits on a
    /// custom background.
    var showsPlate = true

    init(rows: [[String]],
         isSelected: Bool = false,
         capColor: Color? = nil,
         textColor: Color? = nil,
         showsPlate: Bool = true) {
        self.rows = rows
        self.isSelected = isSelected
        self.capColor = capColor
        self.textColor = textColor
        self.showsPlate = showsPlate
    }

    /// One of the seven `uz_new` layouts (spec §2).
    init(variant: LayoutVariant, isSelected: Bool = false) {
        self.init(rows: LanguageCatalog.previewRows(for: .uzNew, variant: variant),
                  isSelected: isSelected)
    }

    /// Any language's layout (spec §5a).
    init(language: KeyboardLanguage, variant: LayoutVariant) {
        self.init(rows: LanguageCatalog.previewRows(for: language, variant: variant))
    }

    private enum Mini {
        static let keyWidth: CGFloat = 15
        static let keyHeight: CGFloat = 18
        static let spacing: CGFloat = 2
        static let fontSize: CGFloat = 9
        static let cornerRadius: CGFloat = 3
    }

    var body: some View {
        VStack(spacing: Mini.spacing) {
            ForEach(rows.indices, id: \.self) { rowIndex in
                HStack(spacing: Mini.spacing) {
                    ForEach(rows[rowIndex], id: \.self) { letter in
                        Text(letter.uppercased())
                            .font(.system(size: Mini.fontSize, weight: .medium))
                            .foregroundColor(glyphColor)
                            .frame(width: Mini.keyWidth, height: Mini.keyHeight)
                            .background(
                                RoundedRectangle(cornerRadius: Mini.cornerRadius,
                                                 style: .continuous)
                                    .fill(capFill(for: letter))
                            )
                    }
                }
            }
        }
        .padding(6)
        .background(
            RoundedRectangle(cornerRadius: 8, style: .continuous)
                .fill(showsPlate ? Color.secondary.opacity(0.10) : Color.clear)
        )
    }

    /// W and C are tinted so the difference between the variants is visible at
    /// a glance.
    private func capFill(for letter: String) -> Color {
        if let capColor {
            return capColor
        }
        let isLatinOnly = letter == "w" || letter == "c"
        if isLatinOnly {
            return Color.accentColor.opacity(isSelected ? 0.45 : 0.30)
        }
        return Color(.secondarySystemGroupedBackground)
    }

    private var glyphColor: Color {
        textColor ?? .primary
    }
}

#if DEBUG
struct LayoutPreview_Previews: PreviewProvider {
    static var previews: some View {
        VStack(spacing: 12) {
            ForEach(LayoutVariant.allCases) { variant in
                LayoutPreview(variant: variant)
            }
        }
        .padding()
    }
}
#endif
