import UIKit

/// Row and keyboard heights (spec §4).
///
/// Separated from `KeyboardView` so the controller can size the input view
/// before the view exists, and so the maths can be unit tested.
enum KeyboardSizing {

    /// Key height for a preference value on the current device (`KeySizing`).
    /// The iPad sizes are for the two iPad classes only: a floating keyboard on an iPad is a phone (`LargeScreen`).
    static func rowHeight(for height: KeyboardHeight,
                          traits: UITraitCollection,
                          screen: ScreenClass = .phone) -> CGFloat {
        KeySizing.rowHeight(base: height.baseRowHeight,
                            landscape: isCompact(traits: traits),
                            screen: screen,
                            minimum: Metrics.Layout.minimumRowHeight)
    }

    static func rowGap(traits: UITraitCollection, screen: ScreenClass = .phone) -> CGFloat {
        KeySizing.rowGap(landscape: isCompact(traits: traits), screen: screen)
    }

    static func keyGap(traits: UITraitCollection, screen: ScreenClass = .phone) -> CGFloat {
        KeySizing.keyGap(landscape: isCompact(traits: traits), screen: screen)
    }

    static func toolbarGap(traits: UITraitCollection) -> CGFloat {
        KeySizing.toolbarGap(landscape: isCompact(traits: traits))
    }

    /// Total height the input view has to request.
    ///
    /// - Parameter bottomInset: `view.safeAreaInsets.bottom`, the home
    ///   indicator strip. The keys stay above it, the background bleeds into it.
    static func totalHeight(layout: KeyboardLayout,
                            rowHeight: CGFloat,
                            traits: UITraitCollection,
                            showsSuggestions: Bool,
                            bottomInset: CGFloat = 0,
                            screen: ScreenClass = .phone) -> CGFloat {
        // An iPad layout has no toolbar row: the system's own shortcut bar sits above the keyboard.
        let hasToolbar = layout.rows.first?.isToolbar == true
        // A phone page without our toolbar (`qwerty_en`) is spaced like the system keyboard.
        let systemLike = !hasToolbar && !screen.isTablet
        let strip = showsSuggestions
            ? Metrics.Layout.suggestionStripHeight + (systemLike ? Metrics.Layout.systemStripGap : 0)
            : 0
        let lift = systemLike ? Metrics.Layout.systemBottomLift : 0
        return strip + lift + KeySizing.totalHeight(keyRowUnits: layout.keyRowUnits,
                                             rowCount: layout.rowCount,
                                             keyHeight: rowHeight,
                                             rowGap: rowGap(traits: traits, screen: screen),
                                             toolbarHeight: hasToolbar ? KeySizing.toolbarHeight : 0,
                                             toolbarGap: hasToolbar ? toolbarGap(traits: traits) : rowGap(traits: traits, screen: screen),
                                             top: screen.isTablet ? KeySizing.tablet(screen).topInset : Metrics.Layout.topInset,
                                             bottom: Metrics.Layout.bottomInset + bottomInset + (screen.isTablet ? KeySizing.tablet(screen).bottomInset : 0))
    }

    /// Side padding of the key area.
    static func sidePadding(traits: UITraitCollection, width: CGFloat, safeInset: CGFloat,
                            screen: ScreenClass = .phone) -> CGFloat {
        KeySizing.sidePadding(landscape: isCompact(traits: traits),
                              screen: screen,
                              width: width,
                              safeInset: safeInset)
    }

    /// Landscape phones draw smaller glyphs.
    static func isCompact(traits: UITraitCollection) -> Bool {
        traits.userInterfaceIdiom != .pad && traits.verticalSizeClass == .compact
    }
}
