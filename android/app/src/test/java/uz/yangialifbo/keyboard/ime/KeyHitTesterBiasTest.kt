package uz.yangialifbo.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.model.Key
import uz.yangialifbo.keyboard.model.KeyType
import java.util.Random

/** The guarantees of [BoundaryBias] in [KeyHitTester] (ADAPTIVE_TOUCH_PLAN.md, section 3). */
class KeyHitTesterBiasTest {

    private val fixture = QwertyUzFixture
    private val rows = fixture.keyRows

    private fun bias(f: (PlacedKey, PlacedKey) -> Float) = object : BoundaryBias {
        override fun shift(left: PlacedKey, right: PlacedKey): Float = f(left, right)
    }

    private val towardsLeft = bias { _, _ -> 1e6f }   // the left key is certain: boundary moves right
    private val towardsRight = bias { _, _ -> -1e6f }

    private fun isLetter(k: PlacedKey) = k.key.type == KeyType.LETTER

    /** Neighbouring letter pairs with their gap middle `m` and centre distance `D`. */
    private fun pairs(): List<Triple<PlacedKey, PlacedKey, Pair<Float, Float>>> =
        rows.flatMap { row ->
            row.zipWithNext().filter { (a, b) -> isLetter(a) && isLetter(b) }.map { (a, b) ->
                Triple(a, b, ((a.right + b.left) / 2f) to (b.centerX - a.centerX))
            }
        }

    // region 1: no bias, or a bias that says 0, changes nothing

    @Test
    fun noBiasAndAZeroBiasGiveExactlyThePlainResult() {
        val tester = fixture.tester()
        val zero = object : BoundaryBias {
            var begun = 0
            override fun begin() { begun++ }
            override fun shift(left: PlacedKey, right: PlacedKey) = 0f
        }
        val nan = bias { _, _ -> Float.NaN }
        val rnd = Random(1)
        repeat(20000) {
            val x = rnd.nextFloat() * 360f
            val y = rnd.nextFloat() * 200f
            val plain = tester.resolve(x, y)
            assertSame(plain, tester.resolve(x, y, null))
            assertSame(plain, tester.resolve(x, y, zero))
            assertSame(plain, tester.resolve(x, y, nan))
        }
        assertTrue(zero.begun > 0)
    }

    // endregion

    // region 2: the four guarantees

    @Test
    fun aTouchNearTheMiddleOfAKeyAlwaysStaysOnThatKey() {
        val tester = fixture.tester()
        for ((left, right, md) in pairs()) {
            val d = md.second
            for (bias in listOf(towardsLeft, towardsRight)) {
                var x = left.centerX - 0.20f * d
                while (x <= left.centerX + 0.20f * d) {
                    assertSame("x=$x in ${left.key.label}", left, tester.resolve(x, left.centerY, bias))
                    x += 0.25f
                }
                x = right.centerX - 0.20f * d
                while (x <= right.centerX + 0.20f * d) {
                    assertSame("x=$x in ${right.key.label}", right, tester.resolve(x, right.centerY, bias))
                    x += 0.25f
                }
            }
        }
    }

    @Test
    fun theBiasOnlyActsWithin30PercentOfTheMiddleOfTheGap() {
        val tester = fixture.tester()
        for ((left, right, md) in pairs()) {
            val (m, d) = md
            val y = left.centerY
            for (bias in listOf(towardsLeft, towardsRight)) {
                var x = left.centerX
                while (x <= right.centerX) {
                    val outside = x < m - 0.30f * d - 0.01f || x > m + 0.30f * d + 0.01f
                    if (outside) assertSame("x=$x", tester.resolve(x, y), tester.resolve(x, y, bias))
                    x += 0.25f
                }
            }
        }
    }

    @Test
    fun theBoundaryNeverLeavesThe30PercentWindowEvenWhenTheShiftWouldBeBigger() {
        // Allow shifts of 50% of the key width: the 30% limit around the middle is what stops it.
        val tester = fixture.tester(horizontalShift = 0f, maxShift = 0.50f, hard = 0.30f)
        for ((left, right, md) in pairs()) {
            val (m, d) = md
            val y = left.centerY
            assertSame(left, tester.resolve(m + 0.30f * d - 0.05f, y, towardsLeft))
            assertSame(right, tester.resolve(m + 0.30f * d + 0.05f, y, towardsLeft))
            assertSame(right, tester.resolve(m - 0.30f * d + 0.05f, y, towardsRight))
            assertSame(left, tester.resolve(m - 0.30f * d - 0.05f, y, towardsRight))
        }
    }

    @Test
    fun theLanguageMovesABoundaryByAtMost25PercentOfTheKeyWidth() {
        // No static shift, so the plain boundary is the middle of the gap, and the 30% limit is looser than 25% of w.
        val tester = fixture.tester(horizontalShift = 0f)
        val t = fixture.key("t")
        val y = fixture.key("y")
        val m = (t.right + y.left) / 2f
        val w = minOf(t.width, y.width)
        val big = 0.25f * w
        assertTrue(big < 0.30f * (y.centerX - t.centerX))
        assertSame(t, tester.resolve(m + big - 0.05f, t.centerY, towardsLeft))
        assertSame(y, tester.resolve(m + big + 0.05f, t.centerY, towardsLeft))
        assertSame(y, tester.resolve(m - big + 0.05f, t.centerY, towardsRight))
        assertSame(t, tester.resolve(m - big - 0.05f, t.centerY, towardsRight))
        // A small opinion moves it by exactly that much.
        val small = bias { _, _ -> 3f }
        assertSame(t, tester.resolve(m + 2.9f, t.centerY, small))
        assertSame(y, tester.resolve(m + 3.1f, t.centerY, small))
        // Infinity is clamped like any big number.
        assertSame(y, tester.resolve(m + big + 0.05f, t.centerY, bias { _, _ -> Float.POSITIVE_INFINITY }))
        assertSame(t, tester.resolve(m + big - 0.05f, t.centerY, bias { _, _ -> Float.POSITIVE_INFINITY }))
    }

    @Test
    fun theConfiguredLimitsAreUsed() {
        val tester = fixture.tester(horizontalShift = 0f, maxShift = 0.10f, hard = 0.30f)
        val t = fixture.key("t")
        val y = fixture.key("y")
        val m = (t.right + y.left) / 2f
        val limit = 0.10f * minOf(t.width, y.width)
        assertSame(t, tester.resolve(m + limit - 0.05f, t.centerY, towardsLeft))
        assertSame(y, tester.resolve(m + limit + 0.05f, t.centerY, towardsLeft))
        val tight = fixture.tester(horizontalShift = 0f, maxShift = 0.50f, hard = 0.10f)
        val hardLimit = 0.10f * (y.centerX - t.centerX)
        assertSame(t, tight.resolve(m + hardLimit - 0.05f, t.centerY, towardsLeft))
        assertSame(y, tight.resolve(m + hardLimit + 0.05f, t.centerY, towardsLeft))
    }

    @Test
    fun theStaticShiftAndTheLanguageShiftTogetherStayInsideTheHardLimit() {
        val tester = fixture.tester()
        // Q|Ş sits left of the middle: the static shift already moved its boundary left.
        for ((left, right, md) in pairs()) {
            val (m, d) = md
            var x = m - 0.45f * d
            while (x <= m + 0.45f * d) {
                for (bias in listOf(towardsLeft, towardsRight)) {
                    val got = tester.resolve(x, left.centerY, bias)
                    if (x < m - 0.30f * d - 0.01f) assertSame(left, got)
                    if (x > m + 0.30f * d + 0.01f) assertSame(right, got)
                }
                x += 0.5f
            }
        }
    }

    @Test
    fun boundariesNeverCrossAndEveryKeyKeepsItsCore() {
        val rnd = Random(9)
        val tester = fixture.tester()
        for (round in 0 until 200) {
            val signs = HashMap<Pair<String, String>, Float>()
            val random = bias { l, r -> signs.getOrPut(l.key.label to r.key.label) { (rnd.nextFloat() - 0.5f) * 1e6f } }
            for (row in rows) {
                var previousIndex = -1
                var x = 0f
                while (x <= 360f) {
                    val key = tester.resolve(x, row[0].centerY, random)!!
                    val index = row.indexOf(key)
                    assertTrue("row ${row[0].top} x=$x went from $previousIndex to $index", index >= previousIndex)
                    previousIndex = index
                    x += 0.5f
                }
                for (k in row) {
                    if (!isLetter(k)) continue
                    // The core of the key, 20% of the pitch either side of its centre.
                    for (dx in listOf(-7f, 0f, 7f)) assertSame(k, tester.resolve(k.centerX + dx, k.centerY, random))
                }
            }
        }
    }

    // endregion

    // region 3: only letter keys of the chosen row

    @Test
    fun functionalKeysAreNeverAskedAboutOrMoved() {
        val tester = fixture.tester()
        val asked = ArrayList<Pair<PlacedKey, PlacedKey>>()
        val recording = bias { l, r -> asked += l to r; 1e6f }
        val shift = fixture.keys.first { it.key.type == KeyType.SHIFT }
        val backspace = fixture.keys.first { it.key.type == KeyType.BACKSPACE }
        val z = fixture.key("z")
        val m = fixture.key("m")
        for (bias in listOf(recording, towardsLeft, towardsRight)) {
            var x = shift.right - 15f
            while (x <= z.left + 15f) {
                assertSame("x=$x", tester.resolve(x, shift.centerY), tester.resolve(x, shift.centerY, bias))
                x += 0.25f
            }
            x = m.right - 15f
            while (x <= backspace.left + 15f) {
                assertSame("x=$x", tester.resolve(x, m.centerY), tester.resolve(x, m.centerY, bias))
                x += 0.25f
            }
        }
        assertTrue(asked.isNotEmpty())
        assertTrue(asked.all { (l, r) -> isLetter(l) && isLetter(r) })
    }

    @Test
    fun otherTypesOfKeyNeverMove() {
        for (type in KeyType.values().filter { it != KeyType.LETTER && it != KeyType.SPACER }) {
            val keys = listOf(
                PlacedKey(Key(label = "a"), 0f, 0f, 90f, 56f),
                PlacedKey(Key(label = "b", type = type), 100f, 0f, 190f, 56f),
                PlacedKey(Key(label = "c"), 200f, 0f, 290f, 56f),
            )
            val tester = KeyHitTester(keys, 300f)
            for (bias in listOf(towardsLeft, towardsRight)) {
                var x = 0f
                while (x <= 300f) {
                    assertSame("$type x=$x", tester.resolve(x, 28f), tester.resolve(x, 28f, bias))
                    x += 0.5f
                }
            }
        }
    }

    @Test
    fun theRowIsNeverChangedByABias() {
        val tester = fixture.tester()
        val rnd = Random(3)
        repeat(20000) {
            val x = rnd.nextFloat() * 360f
            val y = -10f + rnd.nextFloat() * 220f
            val plain = tester.resolve(x, y)!!
            for (bias in listOf(towardsLeft, towardsRight)) {
                assertEquals(plain.top, tester.resolve(x, y, bias)!!.top, 0f)
            }
        }
    }

    @Test
    fun theToolbarIsNeverAffected() {
        val toolbar = listOf(
            PlacedKey(Key(label = "ö"), 100f, -50f, 140f, -10f, inToolbar = true),
            PlacedKey(Key(label = "ğ"), 146f, -50f, 186f, -10f, inToolbar = true),
        )
        val tester = KeyHitTester(toolbar + fixture.keys, 360f, horizontalShift = 0.15f, verticalShift = 0.10f)
        val asked = ArrayList<PlacedKey>()
        val recording = bias { l, r -> asked += l; asked += r; 1e6f }
        var x = 90f
        while (x <= 200f) {
            val plain = tester.resolve(x, -30f)
            assertSame(plain, tester.resolve(x, -30f, recording))
            assertSame(plain, tester.resolve(x, -30f, towardsRight))
            x += 0.25f
        }
        assertTrue(asked.isEmpty())
    }

    @Test
    fun aRowWithASingleKeyIsFine() {
        val only = listOf(PlacedKey(Key(label = "a"), 0f, 0f, 100f, 56f))
        assertSame(only[0], KeyHitTester(only, 100f).resolve(50f, 28f, towardsLeft))
    }

    @Test
    fun theBiasDoesChangeTheResultInsideTheWindow() {
        val tester = fixture.tester()
        var differs = 0
        for ((left, right, md) in pairs()) {
            val x = md.first + 0.2f * md.second
            if (tester.resolve(x, left.centerY) !== tester.resolve(x, left.centerY, towardsLeft)) differs++
            val x2 = md.first - 0.2f * md.second
            if (tester.resolve(x2, left.centerY) !== tester.resolve(x2, left.centerY, towardsRight)) differs++
            assertNotSame(null, right)
        }
        assertTrue("only $differs", differs > 20)
    }

    // endregion

    // region debug information

    @Test
    fun theInfoSaysWhetherTheTouchWasUnclearAndWhetherTheLanguageChangedTheKey() {
        val tester = fixture.tester(horizontalShift = 0f)
        val t = fixture.key("t")
        val y = fixture.key("y")
        val m = (t.right + y.left) / 2f
        // In the middle of T: clear, nothing changes.
        tester.resolve(t.centerX, t.centerY, towardsLeft)
        assertEquals(false, tester.lastBiasInfo.ambiguous)
        assertEquals(false, tester.lastBiasInfo.changed)
        // Next to the boundary and the language moves it: unclear and changed.
        val x = m + 2f
        assertSame(t, tester.resolve(x, t.centerY, towardsLeft))
        assertEquals(true, tester.lastBiasInfo.ambiguous)
        assertEquals(true, tester.lastBiasInfo.changed)
        // Unclear, but the language has no opinion: not changed.
        tester.resolve(x, t.centerY, bias { _, _ -> 0f })
        assertEquals(true, tester.lastBiasInfo.ambiguous)
        assertEquals(false, tester.lastBiasInfo.changed)
        // Unclear, and the language agrees with the plain key: not changed.
        tester.resolve(m - 2f, t.centerY, towardsLeft)
        assertEquals(true, tester.lastBiasInfo.ambiguous)
        assertEquals(false, tester.lastBiasInfo.changed)
    }

    @Test
    fun noInfoIsTouchedWithoutABias() {
        val tester = fixture.tester(horizontalShift = 0f)
        val t = fixture.key("t")
        val m = (t.right + fixture.key("y").left) / 2f
        tester.resolve(m + 2f, t.centerY, towardsLeft)
        tester.resolve(t.centerX, t.centerY)
        assertEquals(true, tester.lastBiasInfo.ambiguous)
    }

    @Test
    fun theZonesShowWhereTheBoundariesLieWithTheBias() {
        val tester = fixture.tester(horizontalShift = 0f)
        val plain = tester.zones()
        assertEquals(plain[0].boundaries, plain[0].adjusted)
        val moved = tester.zones(bias { _, _ -> 4f })
        for (row in moved) {
            for (k in row.boundaries.indices) {
                val letters = row.keys[k].key.type == KeyType.LETTER && row.keys[k + 1].key.type == KeyType.LETTER
                assertEquals(row.boundaries[k] + if (letters) 4f else 0f, row.adjusted[k], 1e-4f)
            }
        }
    }

    // endregion
}
