package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.adaptive.LanguageBias
import java.io.File

/**
 * The simulator and this code use one formula. `tools/adaptive_touch_sim/golden_cases.tsv` is
 * written by `python3 sim.py golden` (the simulator's own hit test) and every row is replayed
 * here through [KeyHitTester] and [LanguageBias]: same touch, same counts, same keys.
 */
class KeyHitTesterGoldenTest {

    @Test
    fun theKotlinHitTesterAgreesWithTheSimulatorOnEveryCase() {
        val file = File("../../tools/adaptive_touch_sim/golden_cases.tsv")
        assertTrue("missing ${file.absolutePath}", file.exists())
        var cases = 0
        var languageDecided = 0
        for (line in file.readLines()) {
            if (line.isBlank() || line.startsWith("#")) continue
            val f = line.split('\t')
            assertEquals(line, 11, f.size)
            val params = LanguageBias.Params(sigma = f[1].toDouble(), lambda = f[0].toDouble(), nMin = f[4].toDouble(), k = f[5].toDouble())
            val tester = QwertyUzFixture.tester(maxShift = f[2].toFloat(), hard = f[3].toFloat())
            val x = f[6].toFloat()
            val y = f[7].toFloat()
            val node = if (f[8] == "-") emptyMap() else f[8].split(',').associate { it.substringBefore(':')[0] to it.substringAfter(':').toDouble() }
            val bias = LanguageBias(
                prefix = { "x" },
                counts = { _, a, b, out ->
                    out[0] = node[a] ?: 0.0
                    out[1] = node[b] ?: 0.0
                    true
                },
                params = params,
            )
            assertEquals("A: $line", f[9], label(tester.resolve(x, y)))
            assertEquals("B: $line", f[10], label(tester.resolve(x, y, bias)))
            if (f[9] != f[10]) languageDecided++
            cases++
        }
        assertTrue("only $cases cases", cases >= 700)
        assertTrue("only $languageDecided cases where the language decides", languageDecided >= 200)
    }

    private fun label(key: PlacedKey?): String = when (key?.key?.type) {
        uz.yangialifbo.keyboard.model.KeyType.SHIFT -> "<shift>"
        uz.yangialifbo.keyboard.model.KeyType.BACKSPACE -> "<bs>"
        else -> key?.key?.label ?: "null"
    }
}
