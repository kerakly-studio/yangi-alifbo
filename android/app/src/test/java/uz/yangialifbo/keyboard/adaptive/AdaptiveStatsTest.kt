package uz.yangialifbo.keyboard.adaptive

import org.junit.Assert.assertEquals
import org.junit.Test

class AdaptiveStatsTest {

    private var now = 0L
    private val stats = AdaptiveStats { now }

    @Test
    fun presses_off_the_unclear_line_only_count_as_letters() {
        stats.onLetter(ambiguous = false, changed = false)
        stats.onBackspace()
        val s = stats.snapshot()
        assertEquals(1, s.letters)
        assertEquals(AdaptiveStats.Group(), s.changed)
        assertEquals(AdaptiveStats.Group(), s.kept)
    }

    @Test
    fun the_two_groups_are_counted_apart() {
        stats.onLetter(true, true)
        stats.onLetter(true, false)
        stats.onLetter(true, false)
        val s = stats.snapshot()
        assertEquals(1, s.changed.presses)
        assertEquals(2, s.kept.presses)
        assertEquals(3, s.letters)
    }

    @Test
    fun a_quick_backspace_counts_against_the_last_press_once() {
        stats.onLetter(true, true)
        now += 1_000
        stats.onBackspace()
        stats.onBackspace()
        val s = stats.snapshot()
        assertEquals(AdaptiveStats.Group(1, 1), s.changed)
        assertEquals(100.0, s.changed.undonePercent, 1e-9)
    }

    @Test
    fun a_late_backspace_does_not_count() {
        stats.onLetter(true, false)
        now += AdaptiveStats.WINDOW_MS + 1
        stats.onBackspace()
        assertEquals(AdaptiveStats.Group(1, 0), stats.snapshot().kept)
    }

    @Test
    fun anything_typed_between_ends_the_chance() {
        stats.onLetter(true, true)
        stats.onOtherInput()
        stats.onBackspace()
        assertEquals(AdaptiveStats.Group(1, 0), stats.snapshot().changed)
        stats.onLetter(true, true)
        stats.onLetter(false, false)
        stats.onBackspace()
        assertEquals(AdaptiveStats.Group(2, 0), stats.snapshot().changed)
    }

    @Test
    fun percentages_and_reset() {
        repeat(4) { stats.onLetter(true, false) }
        stats.onBackspace()
        assertEquals(25.0, stats.snapshot().kept.undonePercent, 1e-9)
        stats.onLetter(true, false)
        stats.onBackspace()
        assertEquals(40.0, stats.snapshot().kept.undonePercent, 1e-9)
        stats.reset()
        assertEquals(AdaptiveStats.Snapshot(), stats.snapshot())
        assertEquals(0.0, AdaptiveStats.Group().undonePercent, 0.0)
    }

    @Test
    fun a_snapshot_can_be_restored() {
        stats.onLetter(true, true)
        val s = stats.snapshot()
        val other = AdaptiveStats { now }
        other.restore(s)
        assertEquals(s, other.snapshot())
    }
}
