package uz.yangialifbo.keyboard.ime

/**
 * The touch-zone tuning, the only numbers to change when adjusting the feel of the keys on a
 * real phone. The zones are the hit areas only: what is drawn does not change. The same
 * constants (and the same names) are in `TouchTuning.swift` on iOS.
 */
object TouchTuning {

    /**
     * Most a key boundary moves away from the middle of the keyboard, as a fraction of a key
     * width. Left of the middle the boundaries move left, right of it they move right, so the
     * keys next to the middle reach over their outer neighbours (a thumb that falls short of
     * T still types T). The boundary at the very middle (T/Y) stays where it is; the shift
     * grows over [CENTER_RAMP], then fades to zero at the screen edges.
     */
    const val HORIZONTAL_SHIFT = 0.15f

    /**
     * How far the touch point is considered to lie lower than it does, as a fraction of a row
     * height (people press below the centre of a key). In effect every zone moves down.
     */
    const val VERTICAL_SHIFT = 0.10f

    /**
     * Distance from the middle, as a fraction of the half width, over which the horizontal
     * shift grows from zero to its maximum. 0.2 is one key of a ten-key row.
     */
    const val CENTER_RAMP = 0.2f

    /**
     * The language bias (`adaptive/LanguageBias`, ADAPTIVE_TOUCH_PLAN.md section 3). The first
     * four are chosen by the simulation in `tools/adaptive_touch_sim`.
     *
     * [LANG_SIGMA]: assumed touch noise as a fraction of a key width. [LANG_LAMBDA]: weight of
     * the language (the Bayes value is 1; the model's sigma is smaller than the real noise, so 2
     * works better). [LANG_MAX_SHIFT]: most the language moves a boundary, as a fraction of the
     * narrower key's width. [LANG_HARD_LIMIT]: a boundary stays within this fraction of the key
     * centre distance around the middle of the gap, so touches near the middle of a key never
     * change key. [LANG_N_MIN]: minimum evidence (words seen) before the language has any say.
     * [LANG_K]: how fast confidence grows with evidence, `N / (N + K)`.
     */
    const val LANG_SIGMA = 0.20f
    const val LANG_LAMBDA = 2.0f
    const val LANG_MAX_SHIFT = 0.25f
    const val LANG_HARD_LIMIT = 0.30f
    const val LANG_N_MIN = 3.0
    const val LANG_K = 4.0

    /**
     * Widest the keyboard may be on a tablet, in dp (the keys are centred, see [LargeScreen]):
     * [PLATE_MEDIUM_DP] for 11 inch class tablets, [PLATE_LARGE_DP] for 13 inch class ones. Phones
     * are never narrowed.
     */
    const val PLATE_MEDIUM_DP = 900f
    const val PLATE_LARGE_DP = 1040f

    /**
     * How far outside a centred keyboard a touch still counts for the outermost key, as a fraction of
     * a key width (a thumb lands a little beside the edge). Further out nothing is hit: no letter is
     * typed, and nothing is learned. Not used when the keyboard fills the whole view.
     */
    const val EDGE_SLOP = 0.25f

    /**
     * Flick (a downward drag on a key types its upper symbol; tablets only, see IPAD_PLAN.md, section 7).
     * [FLICK_MIN_DISTANCE]: how far down, as a fraction of the key height. [FLICK_MIN_DISTANCE_ABS_DP]:
     * the same as an absolute floor, so a small key does not flick by accident. [FLICK_RELEASE_DISTANCE]:
     * once armed, going back up above this fraction cancels it. [FLICK_MAX_ANGLE_DEG]: the drag may
     * be this far off straight down; [FLICK_MAX_SIDEWAYS_RATIO] is `tan` of it, so the test needs
     * no trigonometry on every move event (a test keeps the two in step).
     */
    const val FLICK_MIN_DISTANCE = 0.33f
    const val FLICK_MIN_DISTANCE_ABS_DP = 12f
    const val FLICK_RELEASE_DISTANCE = 0.22f
    const val FLICK_MAX_ANGLE_DEG = 35f
    const val FLICK_MAX_SIDEWAYS_RATIO = 0.7002f

    /**
     * A drag this far down (as a fraction of [FLICK_MIN_DISTANCE]) inside the cone is a flick in the making: the long
     * press of the key (a palette on `0`, `-`, a letter with alternatives) is cancelled, so a slow drag still flicks
     * instead of opening a palette under the finger.
     */
    const val FLICK_INTENT_FRACTION = 0.25f

    /** Debug builds draw the zones over the keys. Set to `false` to hide them. */
    const val SHOW_ZONES = false
}
