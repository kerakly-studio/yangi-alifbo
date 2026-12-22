import SwiftUI
import FirebaseCore
import FirebaseCrashlytics
import FirebaseMessaging
import UserNotifications

/// Host application. Its only jobs are enabling the keyboard, letting the user
/// try it out and editing the shared preferences (spec 5).
@main
struct YangiAlifboApp: App {

    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate
    @StateObject private var store = PreferencesStore()

    /// What earlier versions of this app left in its own defaults.
    private static let oldInstallKeys = [
        "notifications.setup.seen", "notifications.prompt.shown", "notifications.prompt.last",
        "notifications.read", "notifications.cache",
        "push.status.apns", "push.status.fcm", "push.status.topics"
    ]

    init() {
        // Before anything of this launch is written: it tells a new install from an update.
        KeyboardPrefs.shared.settleSuggestionsDefault(oldInstallKeys: Self.oldInstallKeys)
        KeyboardPrefs.shared.dropRetiredKeys()
        KeyboardPrefs.shared.settleTypingLogDefault()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environmentObject(store)
                .environmentObject(NotificationRouter.shared)
                #if VOICE
                // The keyboard's microphone key: yangialifbo://dictate?lang=...
                .onOpenURL { url in
                    VoiceRouter.shared.open(from: url)
                }
                #endif
                .preferredColorScheme(store.themeMode.colorScheme)
        }
    }
}

/// Firebase start-up, the push registration and the tap on a notification.
final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate, MessagingDelegate {

    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        guard FirebaseFile.exists else { return true }
        FirebaseApp.configure()
        // Crash reports only from Release builds. A debug "test crash" may switch
        // collection on for one run; it is switched off again at every debug start.
        #if DEBUG
        Crashlytics.crashlytics().setCrashlyticsCollectionEnabled(false)
        #else
        Crashlytics.crashlytics().setCrashlyticsCollectionEnabled(true)
        #endif

        // The topics are joined once the registration token arrives (see below).
        Messaging.messaging().delegate = self
        // Registering for remote notifications needs no permission; the permission
        // only decides whether a push is shown. This lets the topics be joined
        // right away, so a later "Yoqish" works without another launch.
        application.registerForRemoteNotifications()
        return true
    }

    /// Called at every start once FCM has a token (and whenever it changes). Joining a
    /// topic again is harmless, so there is no "already subscribed" bookkeeping.
    func messaging(_ messaging: Messaging, didReceiveRegistrationToken fcmToken: String?) {
        PushStatus.record(.fcmToken, ok: fcmToken?.isEmpty == false)
        var results = [Error?](repeating: nil, count: PushTopic.all.count)
        let group = DispatchGroup()
        let lock = NSLock()
        for (index, topic) in PushTopic.all.enumerated() {
            group.enter()
            messaging.subscribe(toTopic: topic) { error in
                lock.lock(); results[index] = error; lock.unlock()
                #if DEBUG
                // Only the outcome is logged, never the token.
                if let error {
                    Log.error("Topic \(topic) subscription failed: \(error.localizedDescription)")
                } else {
                    Log.debug("Subscribed to topic \(topic)")
                }
                #endif
                group.leave()
            }
        }
        group.notify(queue: .main) { PushStatus.recordTopics(errors: results) }
    }

    /// Hands the APNs token to FCM explicitly: with SwiftUI's delegate adaptor the
    /// automatic swizzling is not always reliable. Swizzling stays on as well.
    func application(_ application: UIApplication,
                     didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
        guard FirebaseFile.exists else { return }
        Messaging.messaging().apnsToken = deviceToken
        PushStatus.record(.apns, ok: true)
    }

    func application(_ application: UIApplication,
                     didFailToRegisterForRemoteNotificationsWithError error: Error) {
        PushStatus.record(.apns, ok: false, detail: error.localizedDescription)
        #if DEBUG
        Log.error("Remote notification registration failed: \(error.localizedDescription)")
        #endif
    }

    /// A notification shown while the app is open still appears as a banner.
    func userNotificationCenter(_ center: UNUserNotificationCenter,
                                willPresent notification: UNNotification) async -> UNNotificationPresentationOptions {
        [.banner, .list, .sound]
    }

    /// A tap on a notification opens the notifications page at its `notification_id`.
    func userNotificationCenter(_ center: UNUserNotificationCenter,
                                didReceive response: UNNotificationResponse) async {
        let id = response.notification.request.content.userInfo[PushTopic.idKey] as? String
        await MainActor.run { NotificationRouter.shared.open(id: id) }
    }
}

/// Names shared with the server contract.
enum PushTopic {
    /// Everyone, and this platform only.
    static let all = ["yangi_alifbo_news", "yangi_alifbo_news_ios"]
    /// Key of the id carried by every push.
    static let idKey = "notification_id"
}

extension ThemeMode {
    /// `system` keeps SwiftUI's own resolution by returning `nil`.
    var colorScheme: ColorScheme? {
        switch self {
        case .system: return nil
        case .light: return .light
        case .dark: return .dark
        }
    }
}
