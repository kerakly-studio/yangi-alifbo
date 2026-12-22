import Foundation

/// Carries "open the notifications page" from a tapped push to the SwiftUI tree.
/// A cold start sets it before the views exist, so the request is kept until shown.
@MainActor
final class NotificationRouter: ObservableObject {

    static let shared = NotificationRouter()

    @Published var isShowing = false
    /// The entry to bring into view, from the push's `notification_id`.
    @Published private(set) var targetId: String?

    /// Called when the page closes, so a plain visit later does not jump to an old target.
    func clearTarget() { targetId = nil }

    func open(id: String?) {
        targetId = id
        isShowing = true
    }
}
