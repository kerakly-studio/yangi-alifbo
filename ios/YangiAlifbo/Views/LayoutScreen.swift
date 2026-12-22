import SwiftUI

/// Spec §2 — the seven `uz_new` layouts, each with a preview (v1.3: its own
/// screen rather than a section).
struct LayoutScreen: View {

    @EnvironmentObject private var store: PreferencesStore

    var body: some View {
        List {
            Section(footer: Text("layout.footer")) {
                ForEach(LayoutVariant.allCases) { variant in
                    LayoutRow(variant: variant,
                              isSelected: store.layoutVariant == variant) {
                        store.layoutVariant = variant
                    }
                }
            }
        }
        .listStyle(.insetGrouped)
        .navigationTitle("menu.layout")
    }
}

private struct LayoutRow: View {

    let variant: LayoutVariant
    let isSelected: Bool
    let onSelect: () -> Void

    var body: some View {
        Button(action: onSelect) {
            VStack(alignment: .leading, spacing: 8) {
                HStack(spacing: 8) {
                    Text(LocalizedStringKey(variant.titleKey))
                        .font(.body.weight(isSelected ? .semibold : .regular))
                        .foregroundColor(.primary)
                    Spacer(minLength: 0)
                    Image(systemName: isSelected ? "checkmark.circle.fill" : "circle")
                        .foregroundColor(isSelected ? .accentColor : .secondary)
                }
                Text(LocalizedStringKey(variant.subtitleKey))
                    .font(.caption)
                    .foregroundColor(.secondary)
                    .fixedSize(horizontal: false, vertical: true)
                LayoutPreview(variant: variant, isSelected: isSelected)
            }
            .padding(.vertical, 6)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(.isButton)
    }
}
