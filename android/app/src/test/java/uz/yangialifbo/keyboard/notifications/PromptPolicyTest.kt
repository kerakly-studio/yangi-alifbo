package uz.yangialifbo.keyboard.notifications

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptPolicyTest {

    private val day = 24L * 60 * 60 * 1000
    private fun show(
        seen: Boolean = true, asked: Boolean = false, enabled: Boolean = false,
        count: Int = 0, last: Long = 0, now: Long = 100 * day,
    ) = PromptPolicy.shouldShow(seen, asked, enabled, count, last, now)

    @Test fun notBeforeSetupWasSeenFinished() = assertFalse(show(seen = false))
    @Test fun firstTimeAfterSetup() = assertTrue(show())
    @Test fun neverWhenAlreadyEnabled() = assertFalse(show(enabled = true))
    @Test fun neverAfterTheSystemDialog() = assertFalse(show(asked = true))
    @Test fun notWithinAWeekOfLater() = assertFalse(show(count = 1, last = 100 * day - 6 * day))
    @Test fun againAfterAWeek() = assertTrue(show(count = 1, last = 100 * day - 7 * day))
    @Test fun neverMoreThanTwice() = assertFalse(show(count = 2, last = 0))
    @Test fun clockMovedBackwardsWaits() = assertFalse(show(count = 1, last = 200 * day))
}
