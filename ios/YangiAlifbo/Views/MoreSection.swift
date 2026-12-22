import SwiftUI

/// The last group, with no header: notifications, the alphabet and About, then the signature.
struct MoreSection: View {

    @EnvironmentObject private var router: NotificationRouter
    /// Only for the unread count on the row; the page loads its own copy.
    @StateObject private var notifications = NotificationsStore()

    var body: some View {
        Section(footer: AboutSignature()) {
            NavigationLink(isActive: $router.isShowing) {
                NotificationsScreen()
                    .onDisappear {
                        router.clearTarget()
                        notifications.reload()
                    }
            } label: {
                SettingValueLabel(title: "notif.title", icon: "bell", value: notificationsValue)
            }
            .appRow()

            AlphabetRows()
            AboutRow()
        }
    }

    private var notificationsValue: Text {
        notifications.unreadCount > 0
            ? Text(String(format: String(localized: "notif.menu.unread"), notifications.unreadCount))
            : Text("notif.menu.value")
    }
}
