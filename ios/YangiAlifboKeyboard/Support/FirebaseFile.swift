import Foundation

/// The public source carries no `GoogleService-Info.plist`. Without one Firebase must not be
/// touched at all: `FirebaseApp.configure()` throws.
enum FirebaseFile {
    static let exists = Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist") != nil
}
