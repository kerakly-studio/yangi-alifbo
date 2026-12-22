import CoreGraphics
import Foundation

/// Key geometry, taken from the iPhone's own keyboard.
///
/// Measured on the iOS 26 simulator, the system English keyboard (see IOS_PLAN.md,
/// "Tugma o'lchamlari"):
///
/// | | portrait (17 Pro 402pt, SE 375pt) | landscape SE | landscape 17 Pro |
/// | --- | --- | --- | --- |
/// | key height | 42 | 32 | 27 |
/// | gap between rows | 12 | 8 | 8 |
/// | gap between keys | 6.67 | 6.5 | 8 |
/// | side margin | 7 | 72 | 80 (incl. safe area) |
/// | letter font | about 22 | | |
///
/// Pure functions, so the numbers are covered by unit tests.
enum KeySizing {

    // MARK: - Portrait phone, the "normal" height

    static let keyHeight: CGFloat = 42
    static let rowGap: CGFloat = 12
    static let keyGap: CGFloat = 6.67
    static let sidePadding: CGFloat = 7

    // MARK: - Landscape phone

    /// 29 = between the SE's 32 and the 17 Pro's 27; scales with the setting.
    static let landscapeKeyFactor: CGFloat = 0.7
    static let landscapeRowGap: CGFloat = 8
    static let landscapeKeyGap: CGFloat = 8
    /// The system keyboard leaves a tenth of the width free on each side.
    static let landscapeSideFraction: CGFloat = 0.1

    // MARK: - iPad (the large and medium layouts, IPAD_PLAN.md)

    /// Measured on the system keyboard (iPad Pro 13 and iPad Pro 11 simulators, portrait, 2x screenshots), so the two
    /// iPad classes match it point for point; the Android tablet uses the same numbers (`LargeScreen.kt`).
    struct Tablet {
        /// Height of a key row at the default key height setting.
        let rowHeight: CGFloat
        let keyGap: CGFloat
        let rowGap: CGFloat
        /// From the edge of the keyboard to the first key.
        let sidePadding: CGFloat
        /// Between the system's shortcut bar and the first row.
        let topInset: CGFloat
        /// Under the last row: the keys' rounded bottoms and shadows are not clipped by the edge of the view.
        let bottomInset: CGFloat = 6
        let letterFont: CGFloat
        let functionalFont: CGFloat
        let hintFont: CGFloat
        /// The symbols of a number row key (both are drawn this size) and of a letter row's two-symbol key.
        let numberFont: CGFloat
        let symbolFont: CGFloat
    }

    static let tabletLarge = Tablet(rowHeight: 61, keyGap: 7, rowGap: 7, sidePadding: 3.5, topInset: 5.5,
                                    letterFont: 22, functionalFont: 17.5, hintFont: 12, numberFont: 14.5, symbolFont: 19)
    static let tabletMedium = Tablet(rowHeight: 55.5, keyGap: 10, rowGap: 9, sidePadding: 9, topInset: 5.5,
                                     letterFont: 22, functionalFont: 16, hintFont: 12, numberFont: 14.5, symbolFont: 19)

    /// The centre of the digit drawn over a letter of the 11 inch system keyboard, measured from the key's top.
    static let hintCenterFromTop: CGFloat = 14.5

    /// The number row of the 13 inch system keyboard is 45.5pt tall: a share of the 61pt rows.
    static let numberRowFactor: CGFloat = 45.5 / 61

    static func tablet(_ screen: ScreenClass) -> Tablet { screen == .large ? tabletLarge : tabletMedium }

    /// Where a function key of an iPad keeps its glyph, measured on the system keyboard (iPad Pro 13 and 11 inch
    /// simulators, 2x): the distance from the side edge of the cap to the glyph, and from its bottom edge to the
    /// glyph's centre.
    static func cornerInset(screen: ScreenClass) -> CGFloat { screen == .large ? 14 : 7.5 }
    static func cornerBottom(screen: ScreenClass) -> CGFloat { screen == .large ? 18.5 : 13 }

    /// The keys whose glyph the iPad keyboard draws in a bottom corner rather than in the middle.
    static func isCornerKey(_ kind: Key.Kind) -> Bool {
        switch kind {
        case .tab, .capsLock, .language, .shift, .backspace, .enter, .hideKeyboard, .globe, .symbols,
             .emojiPicker, .clipboard:
            return true
        case .letter, .space, .punctuation, .period, .spacer:
            return false
        }
    }

    // MARK: - Toolbar (it takes the place of the system keyboard's predictive bar)

    /// The predictive bar of the system keyboard, measured on the iPhone 17 Pro and the SE
    /// simulators (portrait and landscape): 45pt from the top edge of the keyboard. It does not
    /// follow the key height setting, like the system's.
    static let toolbarHeight: CGFloat = 45
    /// Gap between the toolbar and the first key row (the system's is about 7pt).
    static let toolbarGap: CGFloat = 7
    static let landscapeToolbarGap: CGFloat = 6

    // MARK: - Size classes

    static func rowHeight(base: CGFloat, landscape: Bool, screen: ScreenClass, minimum: CGFloat) -> CGFloat {
        var value = base
        if screen.isTablet {
            value *= tablet(screen).rowHeight / keyHeight
        } else if landscape {
            value *= landscapeKeyFactor
        }
        return max(value.rounded(), minimum)
    }

    static func rowGap(landscape: Bool, screen: ScreenClass = .phone) -> CGFloat {
        if screen.isTablet { return tablet(screen).rowGap }
        return landscape ? landscapeRowGap : rowGap
    }

    static func keyGap(landscape: Bool, screen: ScreenClass = .phone) -> CGFloat {
        if screen.isTablet { return tablet(screen).keyGap }
        return landscape ? landscapeKeyGap : keyGap
    }

    static func toolbarGap(landscape: Bool) -> CGFloat {
        landscape ? landscapeToolbarGap : toolbarGap
    }

    /// Distance from the view's edge to the first key.
    static func sidePadding(landscape: Bool, screen: ScreenClass = .phone, width: CGFloat, safeInset: CGFloat) -> CGFloat {
        if screen.isTablet { return tablet(screen).sidePadding + safeInset }
        if landscape { return max(width * landscapeSideFraction, safeInset + 12) }
        return sidePadding + safeInset
    }

    // MARK: - Fonts follow the key height

    /// Keys shorter than this are the landscape ones; their letters are bigger relative
    /// to the key (the system draws 19pt letters on 27 to 32pt keys, 22pt on 42pt keys).
    private static let shortKey: CGFloat = 34

    /// The letter takes about half of a portrait key (42pt gives the system's 22pt)
    /// and two thirds of a landscape one (29pt gives about 19pt).
    static func letterFont(keyHeight: CGFloat, screen: ScreenClass = .phone) -> CGFloat {
        if screen.isTablet { return tablet(screen).letterFont }
        let share: CGFloat = keyHeight < shortKey ? 0.65 : 0.52
        return min(max((keyHeight * share).rounded(), 16), 26)
    }

    /// `?123`, `ABC`, the return title.
    static func functionalFont(keyHeight: CGFloat, screen: ScreenClass = .phone) -> CGFloat {
        if screen.isTablet { return tablet(screen).functionalFont }
        let share: CGFloat = keyHeight < shortKey ? 0.5 : 0.36
        return min(max((keyHeight * share).rounded(), 12), 17)
    }

    /// The corner hint (digits, `ö`, `ğ`): small, so it never meets the letter.
    static func hintFont(keyHeight: CGFloat, screen: ScreenClass = .phone) -> CGFloat {
        if screen.isTablet { return tablet(screen).hintFont }
        return min(max((keyHeight * 0.21).rounded(), 8), 11)
    }

    // MARK: - Total height

    /// - Parameters:
    ///   - keyRowUnits: sum of the key rows' height factors (the toolbar is not in it).
    ///   - rowCount: rows including the toolbar.
    static func totalHeight(keyRowUnits: CGFloat,
                            rowCount: Int,
                            keyHeight: CGFloat,
                            rowGap: CGFloat,
                            toolbarHeight: CGFloat = KeySizing.toolbarHeight,
                            toolbarGap: CGFloat,
                            top: CGFloat,
                            bottom: CGFloat) -> CGFloat {
        // The first gap (under the toolbar) is the toolbar's; the others are row gaps.
        let gaps = rowCount > 1 ? toolbarGap + CGFloat(rowCount - 2) * rowGap : 0
        return top + toolbarHeight + keyRowUnits * keyHeight + gaps + bottom
    }
}
