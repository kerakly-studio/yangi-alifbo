import SwiftUI
import UserNotifications

/// The notifications list: newest first, important ones set apart, unread ones
/// marked. A push tap passes the id of the entry to bring into view.
struct NotificationsScreen: View {

    @EnvironmentObject private var router: NotificationRouter
    @StateObject private var store = NotificationsStore()
    @State private var status: UNAuthorizationStatus = .authorized
    /// Entries that were unread when the screen opened keep their dot until it closes.
    @State private var unreadAtOpen: Set<String> = []
    @Environment(\.scenePhase) private var scenePhase
    /// A pushed entry with a link opens that link once, not every time the list reloads.
    @State private var linkOpened = false

    var body: some View {
        ScrollViewReader { proxy in
            List {
                if !PushPermission.isEnabled(status) {
                    permissionSection
                }
                if store.items.isEmpty {
                    Section {
                        Text("notif.empty")
                            .foregroundColor(.secondary)
                            .frame(maxWidth: .infinity, minHeight: 200)
                            .listRowBackground(Color.clear)
                    }
                } else {
                    Section {
                        ForEach(store.items) { item in
                            NotificationRow(item: item,
                                            unread: unreadAtOpen.contains(item.id),
                                            highlighted: item.id == router.targetId) {
                                store.markRead(item.id)
                                if let url = item.url { AppLinks.open(url) }
                            }
                            .id(item.id)
                        }
                    }
                }
            }
            .listStyle(.insetGrouped)
            .navigationTitle("notif.title")
            .navigationBarTitleDisplayMode(.inline)
            .task {
                unreadAtOpen = Set(store.items.map(\.id)).subtracting(store.readIds)
                openTargetLink()
                status = await PushPermission.status()
                await store.refresh()
                unreadAtOpen.formUnion(Set(store.items.map(\.id)).subtracting(store.readIds))
                openTargetLink()
                scrollToTarget(proxy)
            }
            .onChange(of: scenePhase) { phase in
                if phase == .active { Task { status = await PushPermission.status() } }
            }
            .onDisappear { store.markAllRead() }
        }
    }

    private var permissionSection: some View {
        Section {
            VStack(alignment: .leading, spacing: 12) {
                Text("notif.off.body")
                    .font(.subheadline)
                    .foregroundColor(.secondary)
                Button {
                    Task {
                        await PushPermission.enable()
                        status = await PushPermission.status()
                    }
                } label: {
                    Text("notif.enable")
                        .frame(maxWidth: .infinity, minHeight: 44)
                }
                .buttonStyle(.borderedProminent)
            }
            .padding(.vertical, 4)
        }
    }

    /// Tapped push whose entry has a link: go straight to the link; the list stays behind it.
    private func openTargetLink() {
        guard !linkOpened, let id = router.targetId,
              let item = store.items.first(where: { $0.id == id }), let url = item.url else { return }
        linkOpened = true
        store.markRead(id)
        AppLinks.open(url)
    }

    private func scrollToTarget(_ proxy: ScrollViewProxy) {
        guard let id = router.targetId, store.items.contains(where: { $0.id == id }) else { return }
        withAnimation { proxy.scrollTo(id, anchor: .center) }
    }
}

private struct NotificationRow: View {
    let item: NotificationItem
    let unread: Bool
    let highlighted: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 6) {
                HStack(spacing: 8) {
                    Circle()
                        .fill(Color.accentColor)
                        .frame(width: 10, height: 10)
                        .opacity(unread ? 1 : 0)
                    Text(item.title)
                        .font(.headline)
                        .foregroundColor(.primary)
                    Spacer(minLength: 4)
                    if item.important {
                        Text("notif.important")
                            .font(.caption.weight(.semibold))
                            .foregroundColor(.white)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 3)
                            .background(Capsule().fill(Color.accentColor))
                    }
                }
                Text(item.body)
                    .font(.subheadline)
                    .foregroundColor(.primary)
                    .fixedSize(horizontal: false, vertical: true)
                HStack {
                    Text(item.createdAt.formatted(date: .abbreviated, time: .shortened))
                        .font(.caption)
                        .foregroundColor(.secondary)
                    Spacer()
                    if item.url != nil {
                        Image(systemName: "arrow.up.right.square")
                            .font(.caption)
                            .foregroundColor(.secondary)
                    }
                }
            }
            .padding(.vertical, 6)
        }
        .listRowBackground(rowBackground)
    }

    /// Plain: the list's own background. Important: tinted. Opened from a push: stronger tint.
    @ViewBuilder private var rowBackground: some View {
        if highlighted {
            Color.accentColor.opacity(0.22)
        } else if item.important {
            Color.accentColor.opacity(0.10)
        } else {
            Color(UIColor.secondarySystemGroupedBackground)
        }
    }
}
