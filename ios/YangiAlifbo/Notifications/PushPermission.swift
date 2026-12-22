import UIKit
import UserNotifications

/// The notification permission and the state of our own explanation screen.
/// All of it stays on the device.
enum PushPermission {

    private static let shownKey = "notifications.prompt.shown"
    private static let lastShownKey = "notifications.prompt.last"
    private static let setupSeenKey = "notifications.setup.seen"

    static func status() async -> UNAuthorizationStatus {
        await UNUserNotificationCenter.current().notificationSettings().authorizationStatus
    }

    static func isEnabled(_ status: UNAuthorizationStatus) -> Bool {
        status == .authorized || status == .provisional || status == .ephemeral
    }

    /// Shows the system dialog (once, ever) or, when it was already answered, the
    /// app's page in Settings.
    @MainActor
    static func enable() async {
        switch await status() {
        case .notDetermined:
            _ = try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .badge, .sound])
        default:
            if let url = URL(string: UIApplication.openSettingsURLString) {
                await UIApplication.shared.open(url)
            }
        }
    }

    // MARK: Explanation screen bookkeeping

    /// "The keyboard is set up", as well as iOS lets us tell: the input-mode check, or
    /// (more reliable) the keyboard itself reporting that it has appeared.
    static func setupLooksDone() -> Bool {
        KeyboardStatus.looksEnabled() || KeyboardPrefs.shared.keyboardUsed
    }

    /// Reads the flag for "setup was seen finished earlier", then records it for next time.
    static func takeSetupDoneSeen(finishedNow: Bool, defaults: UserDefaults = .standard) -> Bool {
        let before = defaults.bool(forKey: setupSeenKey)
        if finishedNow { defaults.set(true, forKey: setupSeenKey) }
        return before
    }

    static func shouldShowPrompt(setupDoneSeenBefore: Bool, status: UNAuthorizationStatus,
                                 defaults: UserDefaults = .standard, now: Date = Date()) -> Bool {
        PromptPolicy.shouldShow(
            setupDoneSeenBefore: setupDoneSeenBefore,
            systemDialogAsked: status != .notDetermined,
            alreadyEnabled: isEnabled(status),
            shownCount: defaults.integer(forKey: shownKey),
            lastShown: defaults.object(forKey: lastShownKey) as? Date,
            now: now
        )
    }

    static func recordPromptShown(defaults: UserDefaults = .standard, now: Date = Date()) {
        defaults.set(defaults.integer(forKey: shownKey) + 1, forKey: shownKey)
        defaults.set(now, forKey: lastShownKey)
    }
}
