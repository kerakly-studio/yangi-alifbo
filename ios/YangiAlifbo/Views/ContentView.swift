import SwiftUI
import UserNotifications

/// Root screen: status card (only while the keyboard is not ready), the try-it field, then the groups
/// Yozish, Klaviatura, Sezish, Ma'lumotlar and a last one without a header.
struct ContentView: View {

    @EnvironmentObject private var store: PreferencesStore
    @StateObject private var status = KeyboardStatusModel()
    @StateObject private var toaster = Toaster()
    @State private var showsNotificationPrompt = false
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        NavigationView {
            VStack(spacing: 0) {
            // Ready: the field stays on top, outside the scrolling list, so a switch changes the
            // open keyboard in view. (A safe-area inset on the List swallowed the large title.)
            if status.state == .ready {
                TryItField()
                    .padding(.horizontal, 16)
                    .padding(.vertical, 8)
                    .background(Color(.systemGroupedBackground))
            }
            List {
                if status.state != .ready {
                    Section {
                        StatusCard(status: status)
                            .listRowInsets(EdgeInsets(top: 8, leading: 8, bottom: 8, trailing: 8))
                            .listRowBackground(Color.clear)
                    } header: {
                        // Keeps the card's top edge clear of the large title.
                        Color.clear.frame(height: 16)
                    }
                    // Not ready: the field scrolls with the list.
                    Section {
                        TryItField(framed: false)
                    }
                }
                TypingSection()
                MainMenuSection()
                SettingsSection()
                DataSection()
                MoreSection()
                if !store.usesSharedContainer {
                    Section {
                        Label("warning.app.group", systemImage: "exclamationmark.triangle")
                            .foregroundColor(.orange)
                    }
                }
            }
            .listStyle(.insetGrouped)
            }
            .overlay(alignment: .bottom) { ToastOverlay(toaster: toaster) }
            .navigationTitle("app.title")
            .navigationBarTitleDisplayMode(status.state == .ready ? .inline : .large)
            .modifier(SolidNavigationBar())
        }
        .navigationViewStyle(.stack)
        .environmentObject(toaster)
        .onAppear(perform: status.refresh)
        .task { await considerNotificationPrompt() }
        // Setup is usually finished while the app sits in the background (Settings); note
        // it as soon as we are back, so the next launch can show the explanation.
        .onChange(of: scenePhase) { phase in
            if phase == .active {
                status.refresh()
                _ = PushPermission.takeSetupDoneSeen(finishedNow: PushPermission.setupLooksDone())
            }
        }
        .sheet(isPresented: $showsNotificationPrompt) {
            NotificationPromptSheet(
                onEnable: {
                    showsNotificationPrompt = false
                    Task { await PushPermission.enable() }
                },
                onLater: { showsNotificationPrompt = false }
            )
            .modifier(PromptSheetSize())
        }
    }

    /// Our own explanation first; the system dialog only follows "Yoqish". It never
    /// comes on the first opens: only after the setup was seen finished on an earlier one.
    private func considerNotificationPrompt() async {
        let seenBefore = PushPermission.takeSetupDoneSeen(finishedNow: PushPermission.setupLooksDone())
        let status = await PushPermission.status()
        guard PushPermission.shouldShowPrompt(setupDoneSeenBefore: seenBefore, status: status) else { return }
        PushPermission.recordPromptShown()
        showsNotificationPrompt = true
    }
}

#if DEBUG
struct ContentView_Previews: PreviewProvider {
    static var previews: some View {
        ContentView().environmentObject(PreferencesStore())
    }
}
#endif

/// iOS 26 only blurs the content that scrolls under the bar (the soft scroll edge), so
/// once the list moves, for instance when the try-it field takes focus, the status card
/// showed through "Yangi alifbo". The hard edge covers it: the card stays below the title.
/// Earlier versions draw an opaque bar on scroll by themselves.
private struct SolidNavigationBar: ViewModifier {
    func body(content: Content) -> some View {
        if #available(iOS 26.0, *) {
            content.scrollEdgeEffectStyle(.hard, for: .top)
        } else {
            content
        }
    }
}

/// A compact sheet on iOS 16+; a full sheet on iOS 15, which has no detents.
private struct PromptSheetSize: ViewModifier {
    func body(content: Content) -> some View {
        if #available(iOS 16.0, *) {
            content.presentationDetents([.height(340)])
        } else {
            content
        }
    }
}
