import CoreGraphics

/// The touch-zone tuning, the only numbers to change when adjusting the feel of the keys
/// on a real phone. The zones are the hit areas only: what is drawn does not change.
/// The same constants (and the same names) are in `TouchTuning.kt` on Android.
enum TouchTuning {

    /// Most a key boundary moves away from the middle of the keyboard, as a fraction of a
    /// key width. Left of the middle the boundaries move left, right of it they move right,
    /// so the keys next to the middle reach over their outer neighbours (a thumb that falls
    /// short of T still types T). The boundary at the very middle (T/Y) stays where it is;
    /// the shift grows over `centerRamp`, then fades to zero at the screen edges.
    static let horizontalShift: CGFloat = 0.15

    /// How far the touch point is considered to lie lower than it does, as a fraction of a
    /// row height (people press below the centre of a key). In effect every zone moves down.
    static let verticalShift: CGFloat = 0.10

    /// Distance from the middle, as a fraction of the half width, over which the horizontal
    /// shift grows from zero to its maximum. 0.2 is one key of a ten-key row.
    static let centerRamp: CGFloat = 0.2

    /// Widest the keyboard may be on an iPad, in points (the keys are centred, see `LargeScreen`):
    /// `plateMedium` for 11 inch class iPads, `plateLarge` for 13 inch class ones. Phones are never narrowed.
    static let plateMedium: CGFloat = 900
    static let plateLarge: CGFloat = 1040

    /// How far outside a centred keyboard a touch still counts for the outermost key, as a fraction of a key
    /// width. Further out nothing is hit: no letter is typed, and nothing is learned.
    static let edgeSlop: CGFloat = 0.25

    /// Flick (a downward drag on a key types its upper symbol; iPads only, see IPAD_PLAN.md, section 7).
    /// `flickMinDistance`: how far down, as a fraction of the key height. `flickMinDistanceAbs`: the same as an
    /// absolute floor in points. `flickReleaseDistance`: once armed, going back up above this fraction cancels it.
    /// `flickMaxAngleDeg`: the drag may be this far off straight down; `flickMaxSidewaysRatio` is `tan` of it.
    static let flickMinDistance: CGFloat = 0.33
    static let flickMinDistanceAbs: CGFloat = 12
    static let flickReleaseDistance: CGFloat = 0.22
    static let flickMaxAngleDeg: CGFloat = 35
    static let flickMaxSidewaysRatio: CGFloat = 0.7002

    /// A drag this far down (as a fraction of `flickMinDistance`) inside the cone is a flick in the making: the key's
    /// long press (a palette on `0`, `-`, a letter with alternatives) is cancelled, so a slow drag still flicks
    /// instead of opening a palette under the finger.
    static let flickIntentFraction: CGFloat = 0.25

    /// Debug builds draw the zones over the keys. Set to `false` to hide them.
    static let showsZones = false

    /// Debug builds write the screen class and the sizes it was chosen from in a corner of the keyboard.
    static let showsScreenClass = false
}
