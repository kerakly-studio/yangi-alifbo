import SwiftUI

/// Our own explanation, shown before the system permission dialog.
struct NotificationPromptSheet: View {

    let onEnable: () -> Void
    let onLater: () -> Void

    var body: some View {
        VStack(spacing: 16) {
            Image(systemName: "bell.badge")
                .font(.system(size: 44))
                .foregroundColor(.accentColor)
                .padding(.top, 28)
            Text("notif.prompt.title")
                .font(.title2.weight(.semibold))
                .multilineTextAlignment(.center)
            Text("notif.prompt.body")
                .font(.body)
                .foregroundColor(.secondary)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
            Spacer(minLength: 8)
            Button(action: onEnable) {
                Text("notif.prompt.enable")
                    .font(.headline)
                    .frame(maxWidth: .infinity, minHeight: 50)
            }
            .buttonStyle(.borderedProminent)
            Button("notif.prompt.later", action: onLater)
                .frame(minHeight: 44)
        }
        .padding(.horizontal, 24)
        .padding(.bottom, 12)
    }
}
