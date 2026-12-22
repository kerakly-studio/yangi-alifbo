import SwiftUI
import UIKit

/// Spec §5 — the four-step "turn the keyboard on" guide plus a shortcut into
/// the system settings. Lives inside `StatusCard`.
struct EnableStepsView: View {

    private let steps: [LocalizedStringKey] = [
        "enable.step.1",
        "enable.step.2",
        "enable.step.3",
        "enable.step.4"
    ]

    /// Steps already done (shown ticked), counted from the first.
    var completedSteps = 0
    /// The step that still needs doing, picked out; 1-based.
    var highlightedStep: Int? = nil
    /// A short hint under the highlighted step.
    var highlightedNote: LocalizedStringKey? = nil

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            ForEach(Array(steps.enumerated()), id: \.offset) { index, step in
                StepRow(number: index + 1, text: step,
                        isDone: index < completedSteps,
                        isHighlighted: highlightedStep == index + 1,
                        note: highlightedStep == index + 1 ? highlightedNote : nil)
            }
            Button {
                openSettings()
            } label: {
                Label("enable.button", systemImage: "gear")
                    .font(.subheadline.weight(.medium))
            }
            .padding(.top, 2)
        }
    }

    private func openSettings() {
        guard let url = URL(string: UIApplication.openSettingsURLString) else { return }
        UIApplication.shared.open(url)
    }
}

private struct StepRow: View {
    let number: Int
    let text: LocalizedStringKey
    var isDone = false
    var isHighlighted = false
    var note: LocalizedStringKey? = nil

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 12) {
            badge
            VStack(alignment: .leading, spacing: 4) {
                Text(text)
                    .font(isHighlighted ? .subheadline.weight(.semibold) : .subheadline)
                    .foregroundColor(isDone ? .secondary : .primary)
                    .fixedSize(horizontal: false, vertical: true)
                if let note {
                    Text(note)
                        .font(.footnote)
                        .foregroundColor(.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
        }
        .padding(.vertical, isHighlighted ? 8 : 0)
        .padding(.horizontal, isHighlighted ? 8 : 0)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(
            RoundedRectangle(cornerRadius: 10, style: .continuous)
                .fill(isHighlighted ? Color.orange.opacity(0.15) : Color.clear)
        )
        .padding(.horizontal, isHighlighted ? -8 : 0)
    }

    @ViewBuilder private var badge: some View {
        if isDone {
            Image(systemName: "checkmark")
                .font(.footnote.weight(.bold))
                .foregroundColor(.white)
                .frame(width: 24, height: 24)
                .background(Circle().fill(Color.accentColor))
                .accessibilityLabel(Text("\(number)"))
        } else {
            Text("\(number)")
                .font(.footnote.weight(.bold))
                .frame(width: 24, height: 24)
                .background(Circle().fill(isHighlighted ? Color.orange.opacity(0.35)
                                                         : Color.accentColor.opacity(0.15)))
        }
    }
}
