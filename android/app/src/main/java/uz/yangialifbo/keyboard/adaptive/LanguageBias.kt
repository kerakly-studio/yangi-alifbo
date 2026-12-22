package uz.yangialifbo.keyboard.adaptive

import uz.yangialifbo.keyboard.ime.BoundaryBias
import uz.yangialifbo.keyboard.ime.PlacedKey
import uz.yangialifbo.keyboard.ime.TouchTuning
import uz.yangialifbo.keyboard.model.KeyType
import kotlin.math.ln

/**
 * The language's opinion on the boundary between two letter keys (ADAPTIVE_TOUCH_PLAN.md,
 * section 3): the boundary moves towards the key whose letter is the likelier next one after
 * the word typed so far.
 *
 * ```
 * r = ln((n_i + 0.5) / (n_j + 0.5))     n_i, n_j: weight of words continuing with the left / right letter
 * g = N / (N + K),  N = n_i + n_j,  N < N_MIN  =>  no opinion
 * shift = (SIGMA * w)^2 / D * LAMBDA * g * r      w: narrower key width, D: distance of the key centres
 * ```
 *
 * The hit tester bounds the result, so this class stays a plain formula. The same formula is in
 * `tools/adaptive_touch_sim/sim.py`; `KeyHitTesterGoldenTest` holds both to the same table.
 */
class LanguageBias(
    /** The word typed so far, null when unknown (see [WordTracker.prefix]). */
    private val prefix: () -> String?,
    /** See [WordStore.childCounts]. */
    private val counts: (prefix: String, a: Char, b: Char, out: DoubleArray) -> Boolean,
    private val params: Params = Params(),
) : BoundaryBias {

    data class Params(
        val sigma: Double = TouchTuning.LANG_SIGMA.toDouble(),
        val lambda: Double = TouchTuning.LANG_LAMBDA.toDouble(),
        val nMin: Double = TouchTuning.LANG_N_MIN,
        val k: Double = TouchTuning.LANG_K,
        /** Words shorter than this (in letters) get no bias; 1 means "after the first letter". */
        val minPrefix: Int = 1,
    )

    private val out = DoubleArray(2)
    private var current: String? = null

    override fun begin() {
        current = prefix()
    }

    override fun shift(left: PlacedKey, right: PlacedKey): Float {
        val typed = current ?: return 0f
        if (typed.length < params.minPrefix) return 0f
        val a = letterOf(left) ?: return 0f
        val b = letterOf(right) ?: return 0f
        if (!counts(typed, a, b, out)) return 0f
        val ni = out[0]
        val nj = out[1]
        val n = ni + nj
        if (n < params.nMin) return 0f
        val r = ln((ni + 0.5) / (nj + 0.5))
        val g = n / (n + params.k)
        val width = minOf(left.width, right.width).toDouble()
        val distance = (right.centerX - left.centerX).toDouble()
        if (distance <= 0.0) return 0f
        val sigma = params.sigma * width
        return (sigma * sigma / distance * params.lambda * g * r).toFloat()
    }

    /** The lower-case letter a key types, or null for anything that is not a plain letter key. */
    private fun letterOf(key: PlacedKey): Char? {
        if (key.key.type != KeyType.LETTER) return null
        val output = key.key.output
        if (output.length != 1 || !output[0].isLetter()) return null
        return output[0].lowercaseChar()
    }
}
