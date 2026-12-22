import SwiftUI
import UIKit
#if DEBUG
import FirebaseCrashlytics
#endif

/// "Biz haqimizda va yordam": site, support, channels, share, rate, privacy.
struct AboutScreen: View {

    @State private var shareItems: [Any]?
    @State private var pushAllowed: Bool?
    @State private var pushRefresh = 0

    var body: some View {
        List {
            Section {
                LinkRow(icon: "globe", title: "about.website", detail: "kerakly.uz") {
                    AppLinks.open(AppLinks.website)
                }
                LinkRow(icon: "square.grid.2x2", title: "about.other.apps", detail: nil) {
                    AppLinks.open(AppLinks.otherApps)
                }
            }

            Section {
                LinkRow(icon: "paperplane", title: "about.support", detail: "@\(AppLinks.supportBot)") {
                    AppLinks.openTelegram(AppLinks.supportBot)
                }
                LinkRow(icon: "exclamationmark.bubble", title: "about.report", detail: nil) {
                    shareItems = [AppLinks.diagnosticsText]
                }
            }

            Section {
                LinkRow(icon: "megaphone", title: "about.channel", detail: "@\(AppLinks.channel)") {
                    AppLinks.openTelegram(AppLinks.channel)
                }
                LinkRow(icon: "camera", title: "about.instagram", detail: "@kerakly_studio") {
                    AppLinks.open(AppLinks.instagram)
                }
            }

            Section {
                LinkRow(icon: "square.and.arrow.up", title: "about.share", detail: nil) {
                    shareItems = [String(localized: "about.share.text") + "\n" + AppLinks.shareLink]
                }
                if let review = AppLinks.reviewURL {
                    LinkRow(icon: "star", title: "about.rate", detail: nil) {
                        AppLinks.open(review)
                    }
                }
            }

            Section {
                NavigationLink {
                    ChangelogScreen()
                } label: {
                    RowLabel(icon: "sparkles", title: "about.changelog", detail: nil)
                }
                .appRow()
                NavigationLink {
                    DictionarySourcesScreen()
                } label: {
                    RowLabel(icon: "books.vertical", title: "sources.title", detail: nil)
                }
                .appRow()
                LinkRow(icon: "lock.shield", title: "about.privacy", detail: nil) {
                    AppLinks.open(AppLinks.privacy)
                }
            }

            #if DEBUG
            Section {
                LinkRow(icon: "ladybug", title: "debug.test.crash", detail: nil) {
                    // Switches collection on for this run, then crashes with a fixed
                    // message. Collection is off again at the next debug start.
                    Crashlytics.crashlytics().setCrashlyticsCollectionEnabled(true)
                    fatalError("Crashlytics test crash")
                }
            }
            #endif

            if TypingLog.isTestBuild {
                TypingLogSection(shareItems: $shareItems)
            }

            PushStatusSection(allowed: pushAllowed, refresh: pushRefresh)

            Section(footer: footer) { EmptyView() }
        }
        .listStyle(.insetGrouped)
        .navigationTitle("about.title")
        .navigationBarTitleDisplayMode(.inline)
        .task {
            pushAllowed = PushPermission.isEnabled(await PushPermission.status())
            pushRefresh += 1
        }
        .sheet(isPresented: Binding(get: { shareItems != nil },
                                    set: { if !$0 { shareItems = nil } })) {
            ShareSheet(items: shareItems ?? [])
        }
    }

    private var footer: some View {
        VStack(spacing: 2) {
            Text("about.signature")
            Text(AppLinks.versionText)
        }
        .font(.footnote)
        .foregroundColor(.secondary)
        .frame(maxWidth: .infinity)
        .padding(.top, 8)
    }
}

struct LinkRow: View {
    let icon: String
    let title: LocalizedStringKey
    let detail: String?
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            RowLabel(icon: icon, title: title, detail: detail)
        }
        .foregroundColor(.primary)
        .appRow()
    }
}

struct RowLabel: View {
    let icon: String
    let title: LocalizedStringKey
    let detail: String?

    var body: some View {
        HStack(spacing: 14) {
            Image(systemName: icon)
                .font(.system(size: 17))
                .foregroundColor(.accentColor)
                .frame(width: 26)
            Text(title)
                .lineLimit(1)
                .minimumScaleFactor(0.8)
            Spacer(minLength: 8)
            if let detail {
                Text(detail)
                    .font(.subheadline)
                    .foregroundColor(.secondary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
            }
        }
    }
}

/// Small diagnostics block: only states, never a token.
/// TestFlight and debug builds only: the typing log for our own tests (`TypingLog`). Not translated, never
/// in a store build.
private struct TypingLogSection: View {
    @Binding var shareItems: [Any]?
    @State private var enabled = KeyboardPrefs.shared.typingLogEnabled
    @State private var empty = false

    var body: some View {
        Section(header: Text(verbatim: "Sinov logi (faqat TestFlight)"),
                footer: Text(verbatim: "Klaviatura har bosishni va so'z almashtirish qarorlarini shu telefonda faylga yozadi. "
                                + "Ishlashi uchun klaviaturaga \"Full Access\" berilgan bo'lishi kerak. "
                                + "Logda yozilgan so'zlar ham bor: sinov paytida shaxsiy narsa yozmang.")) {
            Toggle(isOn: $enabled) {
                Label { Text(verbatim: "Logni yozish") } icon: { Image(systemName: "doc.text.magnifyingglass") }
            }
            .onChange(of: enabled) { KeyboardPrefs.shared.typingLogEnabled = $0 }
            Button {
                if let file = TypingLog.exportFile() {
                    shareItems = [file]
                } else {
                    empty = true
                }
            } label: {
                Label { Text(verbatim: "Loglarni ulashish") } icon: { Image(systemName: "square.and.arrow.up") }
            }
            Button(role: .destructive) {
                TypingLog.clear()
            } label: {
                Label { Text(verbatim: "Logni tozalash") } icon: { Image(systemName: "trash") }
            }
        }
        .alert(Text(verbatim: "Log bo'sh"), isPresented: $empty) {
            Button("OK", role: .cancel) {}
        } message: {
            Text(verbatim: "Klaviaturada biroz yozing. Full Access yoqilganini tekshiring.")
        }
    }
}

private struct PushStatusSection: View {
    let allowed: Bool?
    let refresh: Int

    var body: some View {
        let apns = PushStatus.step(.apns)
        let fcm = PushStatus.step(.fcmToken)
        let topics = PushStatus.step(.topics)
        Section(header: Text("push.status.title")) {
            row("push.status.permission", allowed.map { $0 ? "push.yes.granted" : "push.no.granted" }, ok: allowed, detail: "")
            row("push.status.apns", apns.map { $0.ok ? "push.yes" : "push.error" }, ok: apns?.ok, detail: apns?.detail ?? "")
            row("push.status.fcm", fcm.map { $0.ok ? "push.have" : "push.missing" }, ok: fcm?.ok, detail: "")
            row("push.status.topics", topics.map { $0.ok ? "push.done" : "push.error" }, ok: topics?.ok, detail: topics?.detail ?? "")
        }
        .id(refresh)
    }

    private func row(_ title: LocalizedStringKey, _ value: String?, ok: Bool?, detail: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            HStack {
                Text(title)
                Spacer()
                if let value {
                    Text(LocalizedStringKey(value)).foregroundColor(ok == true ? .green : .red)
                } else {
                    Text("push.unknown").foregroundColor(.secondary)
                }
            }
            if !detail.isEmpty {
                Text(detail).font(.caption2).foregroundColor(.secondary)
            }
        }
        .font(.footnote)
        .appRow()
    }
}
