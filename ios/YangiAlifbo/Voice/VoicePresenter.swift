#if VOICE
import SwiftUI
import UIKit

/// Shows the voice screen on top of whatever the app is showing: a pushed screen, a sheet or an alert, in a cold
/// start or a warm one. A navigation link inside the settings list could not do it: its row does not exist before the
/// list is drawn, and not at all while another screen is pushed or a sheet is open.
@MainActor
final class VoicePresenter {
    static let shared = VoicePresenter()

    private weak var shown: UIViewController?

    func present(attempt: Int = 0) {
        // Already up: the screen itself reacts to the new request (`VoiceRouter.requestID`).
        if let shown, shown.presentingViewController != nil || shown.view.window != nil { return }
        guard let top = Self.topController() else {
            // A cold start: the window and its root controller are not there yet.
            guard attempt < 40 else { return }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.1) { self.present(attempt: attempt + 1) }
            return
        }
        // A controller that is still being presented or dismissed would drop the new one.
        if top.isBeingPresented || top.isBeingDismissed {
            guard attempt < 40 else { return }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.1) { self.present(attempt: attempt + 1) }
            return
        }
        let host = UIHostingController(rootView: VoiceModal())
        host.modalPresentationStyle = .fullScreen
        shown = host
        top.present(host, animated: attempt == 0)
    }

    /// The front-most controller of the foreground window. An alert is closed first: it would swallow the request.
    private static func topController() -> UIViewController? {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        let scene = scenes.first { $0.activationState == .foregroundActive } ?? scenes.first
        guard let window = scene?.windows.first(where: \.isKeyWindow) ?? scene?.windows.first,
              var top = window.rootViewController else { return nil }
        while true {
            if let alert = top as? UIAlertController, let below = alert.presentingViewController {
                alert.dismiss(animated: false)
                top = below
            } else if let next = top.presentedViewController {
                top = next
            } else {
                return top
            }
        }
    }
}

/// What the keyboard's 🎤 shows: the voice screen over everything, with the session already starting.
struct VoiceModal: View {
    @ObservedObject private var router = VoiceRouter.shared
    @StateObject private var toaster = Toaster()
    @Environment(\.presentationMode) private var presentation

    var body: some View {
        NavigationView {
            VoiceScreen(fromKeyboard: true)
                // On the right: the top left is where the system's "◀ app" button leads back.
                .toolbar {
                    ToolbarItem(placement: .navigationBarTrailing) {
                        Button("voice.close") { presentation.wrappedValue.dismiss() }
                    }
                }
                .overlay(alignment: .bottom) { ToastOverlay(toaster: toaster) }
        }
        .navigationViewStyle(.stack)
        .environmentObject(toaster)
        .onDisappear { router.finishedHandoff() }
    }
}
#endif
