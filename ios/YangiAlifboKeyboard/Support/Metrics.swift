import CoreGraphics
import Foundation

/// Every magic number of the keyboard lives here (spec 4).
///
/// Values are in points, which on iOS are already density independent, so the
/// `dp` figures of the spec translate one to one.
enum Metrics {

    enum Layout {
        /// Spec 4 — key corner radius 8dp.
        static let keyCornerRadius: CGFloat = 8
        /// Gap between neighbouring keys of a row (the iPhone keyboard's 6.67pt).
        /// The gap between rows is `KeySizing.rowGap`: it is larger.
        static let keySpacing: CGFloat = KeySizing.keyGap
        /// Side padding of the key area (v1.3). Rounded screens cut the
        /// outermost pixels, so the caps keep their distance from the edge —
        /// while their *touch* area still reaches it (`HitTester`).
        static let sidePaddingPhonePortrait: CGFloat = KeySizing.sidePadding
        static let sidePaddingPhoneLandscape: CGFloat = 12
        static let sidePaddingPad: CGFloat = 16
        /// Extra breathing room above the first row.
        static let topInset: CGFloat = 0
        /// Horizontal breathing room the Enter title keeps from the cap's
        /// rounded corners while being measured and shrunk.
        static let enterLabelInset: CGFloat = 6
        /// Space reserved under the last row (home-indicator devices add their
        /// own safe-area inset on top of this).
        static let bottomInset: CGFloat = 0

        /// Row height comes from the `keyboard_height` preference
        /// (`KeyboardHeight.baseRowHeight`, spec §4); these factors adapt it to
        /// the device.
        ///
        /// Landscape phones get shorter rows so the keyboard does not eat the
        /// whole screen; an iPad has room for more: 50pt keys, the Android tablet's "normal" height.
        static let landscapeHeightFactor: CGFloat = KeySizing.landscapeKeyFactor
        static let padHeightFactor: CGFloat = 50.0 / 42.0
        /// Never shrink below this, whatever the factors say.
        static let minimumRowHeight: CGFloat = 26

        /// Height of the (currently empty) suggestion strip.
        static let suggestionStripHeight: CGFloat = 38

        /// A phone page without a toolbar of ours (`qwerty_en`) copies the system keyboard: its predictive bar
        /// stands this far above the first key row (measured against the iPhone's own English keyboard)...
        static let systemStripGap: CGFloat = 8
        /// ...and its keys sit this much higher above the bottom edge.
        static let systemBottomLift: CGFloat = 4
    }

    enum Typography {
        /// Spec 4 — 22sp letter caps.
        static let letter: CGFloat = 22
        static let letterLandscape: CGFloat = 19
        /// Functional caps ("?123", "ABC", return title).
        static let functional: CGFloat = 15
        /// Enter's localised title can be much longer than "?123" — this is
        /// the floor `FittingFontSize` will shrink down to before giving up
        /// (v1.3 fix for long action titles like "Подключиться").
        static let enterMinimum: CGFloat = 9
        /// Row-1 number hint.
        static let hint: CGFloat = 9
        static let popupLetter: CGFloat = 24
        static let previewLetter: CGFloat = 28
    }

    enum Timing {
        /// Spec 3.2 — repeat starts after 500 ms …
        static let backspaceInitialDelay: TimeInterval = 0.5
        /// … then fires every 50 ms.
        static let backspaceRepeatInterval: TimeInterval = 0.05
        /// How long a finger must rest on a key before the variants popup.
        static let longPressDelay: TimeInterval = 0.3
        /// Spec 3.1 — two taps inside this window mean caps lock.
        static let doubleTapWindow: TimeInterval = 0.3
        /// Globe held for this long opens the system keyboard list.
        static let globeLongPressDelay: TimeInterval = 0.45
    }

    enum Gesture {
        /// Horizontal travel that moves the caret by one character (spec 3.3).
        static let spaceCursorStep: CGFloat = 10
        /// Leftward travel on backspace that deletes a whole word (spec 3.2).
        static let deleteWordThreshold: CGFloat = 40
        /// Movement above this cancels a pending long press.
        static let longPressSlop: CGFloat = 12
        /// A finger slides onto the next letter only after this much travel, and only once it is inside that key's
        /// drawn shape: a tap rolls a few points as the finger lifts, and must not type the neighbour (the
        /// typing log showed `i` → `j`, `x` → `c`).
        static let slideSwitchDistance: CGFloat = 14
        /// Safety cap for word deletion.
        static let maxWordDeleteLength = 64
    }

    enum Popup {
        static let itemWidth: CGFloat = 42
        static let itemHeight: CGFloat = 44
        static let padding: CGFloat = 4
        /// Entries per row of a plain palette (the emoji palette wraps).
        static let maxColumns = 6
        static let cornerRadius: CGFloat = 10
        static let verticalGap: CGFloat = 2
    }

    enum Preview {
        static let extraWidth: CGFloat = 12
        static let extraHeight: CGFloat = 8
        static let verticalGap: CGFloat = 6
    }
}
