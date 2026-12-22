import SwiftUI

/// One settings row's label: an accent-coloured symbol (no coloured tile) and the title.
/// The same look in every row, so the list reads as one system.
struct SettingLabel: View {
    let title: LocalizedStringKey
    let icon: String

    var body: some View {
        HStack(spacing: 14) {
            Image(systemName: icon)
                .font(.system(size: 17))
                .foregroundColor(.accentColor)
                .frame(width: 26)
            Text(title)
        }
    }
}

/// A row that pushes a screen and shows the current choice under its title.
struct SettingValueLabel: View {
    let title: LocalizedStringKey
    let icon: String
    let value: Text

    var body: some View {
        HStack(spacing: 14) {
            Image(systemName: icon)
                .font(.system(size: 17))
                .foregroundColor(.accentColor)
                .frame(width: 26)
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                value
                    .font(.caption)
                    .foregroundColor(.secondary)
            }
            Spacer(minLength: 0)
        }
    }
}

/// A short confirmation after a clear row ran (the iOS counterpart of Android's Snackbar).
final class Toaster: ObservableObject {
    @Published private(set) var message: LocalizedStringKey?
    private var generation = 0

    func show(_ message: LocalizedStringKey) {
        generation += 1
        let mine = generation
        withAnimation { self.message = message }
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.5) { [weak self] in
            guard let self, self.generation == mine else { return }
            withAnimation { self.message = nil }
        }
    }
}

struct ToastOverlay: View {
    @ObservedObject var toaster: Toaster

    var body: some View {
        if let message = toaster.message {
            Text(message)
                .font(.subheadline)
                .padding(.horizontal, 16)
                .padding(.vertical, 10)
                .background(Capsule().fill(Color(.secondarySystemBackground)))
                .overlay(Capsule().stroke(Color.secondary.opacity(0.25)))
                .shadow(radius: 4, y: 2)
                .padding(.bottom, 16)
                .transition(.opacity.combined(with: .move(edge: .bottom)))
                .accessibilityAddTraits(.updatesFrequently)
        }
    }
}
