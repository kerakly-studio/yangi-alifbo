import Foundation

/// When our own "turn on notifications" screen may appear on the home screen.
///
/// Never on the first opens: only once the keyboard setup was seen finished on an
/// earlier open. After "Later" it waits at least a week, and it is shown twice at most.
enum PromptPolicy {

    static let maxShows = 2
    static let minGap: TimeInterval = 7 * 24 * 60 * 60

    static func shouldShow(setupDoneSeenBefore: Bool,
                           systemDialogAsked: Bool,
                           alreadyEnabled: Bool,
                           shownCount: Int,
                           lastShown: Date?,
                           now: Date) -> Bool {
        guard setupDoneSeenBefore, !systemDialogAsked, !alreadyEnabled else { return false }
        guard shownCount < maxShows else { return false }
        guard shownCount > 0, let lastShown else { return true }
        return now.timeIntervalSince(lastShown) >= minGap
    }
}
