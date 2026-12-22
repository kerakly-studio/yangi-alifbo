import FirebaseCore
import FirebaseCrashlytics

/// Crash reports for the keyboard extension. Only the automatic crash report is
/// collected: nothing the user typed or copied is ever passed to Crashlytics (no
/// `log`, custom keys or user id anywhere in this target).
enum ExtensionCrashReporting {

    /// Safe to call on every `viewDidLoad`; configures once per process.
    static func start() {
        guard FirebaseFile.exists, FirebaseApp.app() == nil else { return }
        #if DEBUG
        MemoryProbe.log("before Firebase")
        #endif
        FirebaseApp.configure()
        // Release only; a debug run never reports.
        #if DEBUG
        Crashlytics.crashlytics().setCrashlyticsCollectionEnabled(false)
        MemoryProbe.log("after Firebase")
        #else
        Crashlytics.crashlytics().setCrashlyticsCollectionEnabled(true)
        #endif
    }
}
