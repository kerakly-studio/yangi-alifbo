package uz.yangialifbo.keyboard.notifications

/**
 * When our own "turn on notifications" screen may appear on the home screen.
 *
 * Never on the first opens: only once the keyboard setup was seen finished on an
 * earlier open. After "Later" it waits at least a week, and it is shown twice at most.
 */
object PromptPolicy {

    const val MAX_SHOWS = 2
    const val MIN_GAP_MILLIS = 7L * 24 * 60 * 60 * 1000

    fun shouldShow(
        setupDoneSeenBefore: Boolean,
        systemDialogAsked: Boolean,
        alreadyEnabled: Boolean,
        shownCount: Int,
        lastShownMillis: Long,
        nowMillis: Long,
    ): Boolean {
        if (!setupDoneSeenBefore || systemDialogAsked || alreadyEnabled) return false
        if (shownCount >= MAX_SHOWS) return false
        if (shownCount == 0) return true
        return nowMillis - lastShownMillis >= MIN_GAP_MILLIS
    }
}
