package uz.yangialifbo.keyboard.ime

import kotlin.math.abs
import kotlin.math.max

/**
 * Decides whether a finger that went down on a key has flicked it: a drag mostly straight down, far
 * enough, which types the key's upper symbol (tablets only, IPAD_PLAN.md section 7). It looks at the
 * distance and the direction, never at time, and allocates nothing: it is fed every move event.
 *
 * Once armed it disarms again when the finger comes back up past [TouchTuning.FLICK_RELEASE_DISTANCE]
 * or leaves the cone, so a drag that overshoots and returns is a plain tap.
 */
class FlickDetector {

    var armed: Boolean = false
        private set

    fun reset() {
        armed = false
    }

    /**
     * @param dx, dy the finger's travel since it went down (dy grows downwards), in pixels.
     * @param keyHeight height of the pressed key, in pixels.
     * @param minAbsPx the smallest distance that counts, whatever the key height.
     * @return whether the flick is armed after this move.
     */
    /** The distance at which the flick arms. */
    fun distance(keyHeight: Float, minAbsPx: Float): Float = max(TouchTuning.FLICK_MIN_DISTANCE * keyHeight, minAbsPx)

    /**
     * How far along the flick is, 0 to 1: the drag's distance over [distance], or 0 when the finger is not inside the
     * cone (sideways, upwards). Drives the animation of the symbols, so it follows the finger both ways.
     */
    fun progress(dx: Float, dy: Float, keyHeight: Float, minAbsPx: Float): Float {
        if (dy <= 0f || abs(dx) > TouchTuning.FLICK_MAX_SIDEWAYS_RATIO * dy) return 0f
        return (dy / distance(keyHeight, minAbsPx)).coerceIn(0f, 1f)
    }

    fun update(dx: Float, dy: Float, keyHeight: Float, minAbsPx: Float): Boolean {
        val inCone = dy > 0f && abs(dx) <= TouchTuning.FLICK_MAX_SIDEWAYS_RATIO * dy
        if (!armed) {
            val min = distance(keyHeight, minAbsPx)
            if (inCone && dy >= min) armed = true
        } else if (!inCone || dy < TouchTuning.FLICK_RELEASE_DISTANCE * keyHeight) {
            armed = false
        }
        return armed
    }
}
