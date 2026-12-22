import XCTest

final class PromptPolicyTests: XCTestCase {

    private let day: TimeInterval = 24 * 60 * 60
    private let now = Date(timeIntervalSince1970: 100 * 24 * 60 * 60)

    private func show(seen: Bool = true, asked: Bool = false, enabled: Bool = false,
                      count: Int = 0, daysAgo: Double? = nil) -> Bool {
        PromptPolicy.shouldShow(setupDoneSeenBefore: seen, systemDialogAsked: asked,
                                alreadyEnabled: enabled, shownCount: count,
                                lastShown: daysAgo.map { now.addingTimeInterval(-$0 * day) }, now: now)
    }

    func testNotBeforeSetupWasSeenFinished() { XCTAssertFalse(show(seen: false)) }
    func testFirstTimeAfterSetup() { XCTAssertTrue(show()) }
    func testNeverWhenAlreadyEnabled() { XCTAssertFalse(show(enabled: true)) }
    func testNeverAfterTheSystemDialog() { XCTAssertFalse(show(asked: true)) }
    func testNotWithinAWeekOfLater() { XCTAssertFalse(show(count: 1, daysAgo: 6)) }
    func testAgainAfterAWeek() { XCTAssertTrue(show(count: 1, daysAgo: 7)) }
    func testNeverMoreThanTwice() { XCTAssertFalse(show(count: 2, daysAgo: 30)) }
    func testClockMovedBackwardsWaits() { XCTAssertFalse(show(count: 1, daysAgo: -100)) }
}
