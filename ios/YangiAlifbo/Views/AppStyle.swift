import SwiftUI

/// Visual tokens of the host app (v1.3 — "maksimal minimalistik").
///
/// One accent, generous white space, 24pt corners and nothing smaller than a
/// comfortable tap target.
enum AppStyle {
    static let cardCornerRadius: CGFloat = 24
    static let tileCornerRadius: CGFloat = 12
    /// Minimum height of every interactive row.
    static let rowMinHeight: CGFloat = 44
    static let cardPadding: CGFloat = 20
    static let sectionSpacing: CGFloat = 16
    static let thumbnailSize: CGFloat = 56
}

extension View {
    /// Gives a row the app's minimum tap height.
    func appRow() -> some View {
        frame(minHeight: AppStyle.rowMinHeight)
    }
}
