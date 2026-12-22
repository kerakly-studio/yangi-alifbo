import SwiftUI

/// The card at the top of the main screen (v1.3): is the keyboard ready? Shown only while it is not;
/// the root screen owns the model, so the live signal keeps arriving while the card is away.
///
/// Three states (`KeyboardSetupState`):
/// - not enabled: the four steps;
/// - added, Full Access not confirmed: steps 1–3 ticked, step 4 picked out;
/// - ready: one big tick, the steps one tap away.
/// The state is read again whenever the app comes back to the foreground, which is
/// where the user lands after flipping the switches in Settings, and as soon as the
/// keyboard reports itself (`KeyboardStatusModel`).
struct StatusCard: View {

    @ObservedObject var status: KeyboardStatusModel
    @State private var showsSteps = false
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 14) {
                Image(systemName: iconName)
                    .font(.system(size: 30, weight: .regular))
                    .foregroundColor(iconColor)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.headline)
                    Text(subtitle)
                        .font(.subheadline)
                        .foregroundColor(.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 0)
            }

            switch state {
            case .ready:
                Button("status.show.steps") {
                    showsSteps.toggle()
                }
                .font(.subheadline)
                if showsSteps {
                    EnableStepsView()
                }
            case .addedNeedsFullAccess:
                EnableStepsView(completedSteps: 3, highlightedStep: 4,
                                highlightedNote: "enable.step.4.note")
            case .notEnabled:
                EnableStepsView()
            }
        }
        .padding(AppStyle.cardPadding)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(
            RoundedRectangle(cornerRadius: AppStyle.cardCornerRadius, style: .continuous)
                .fill(Color.accentColor.opacity(state == .ready ? 0.10 : 0.06))
        )
        .animation(.easeInOut(duration: 0.2), value: state)
        .onAppear(perform: status.refresh)
        .onChange(of: scenePhase) { phase in
            if phase == .active {
                status.refresh()
            }
        }
    }

    private var iconName: String {
        switch state {
        case .ready: return "checkmark.seal.fill"
        case .addedNeedsFullAccess: return "exclamationmark.circle.fill"
        case .notEnabled: return "keyboard"
        }
    }

    private var iconColor: Color {
        switch state {
        case .ready: return .accentColor
        case .addedNeedsFullAccess: return .orange
        case .notEnabled: return .secondary
        }
    }

    private var title: LocalizedStringKey {
        switch state {
        case .ready: return "status.ready.title"
        case .addedNeedsFullAccess: return "status.access.title"
        case .notEnabled: return "status.waiting.title"
        }
    }

    private var subtitle: LocalizedStringKey {
        switch state {
        case .ready: return "status.ready.subtitle"
        case .addedNeedsFullAccess: return "status.access.subtitle"
        case .notEnabled: return "status.waiting.subtitle"
        }
    }

    private var state: KeyboardSetupState { status.state }
}
