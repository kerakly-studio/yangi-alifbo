import SwiftUI

/// Spec §5a — enable languages and set the order the globe key cycles through
/// (v1.3: its own screen).
struct LanguagesScreen: View {

    @EnvironmentObject private var store: PreferencesStore

    var body: some View {
        List {
            Section(footer: Text("languages.footer")) {
                ForEach(KeyboardLanguage.allCases) { language in
                    LanguageRow(language: language)
                }
            }
        }
        .listStyle(.insetGrouped)
        .navigationTitle("menu.languages")
    }
}

private struct LanguageRow: View {

    @EnvironmentObject private var store: PreferencesStore
    let language: KeyboardLanguage

    private var isEnabled: Bool { store.isEnabled(language) }
    private var position: Int? { store.enabledLanguages.firstIndex(of: language) }
    private var isOnlyEnabled: Bool { isEnabled && store.enabledLanguages.count == 1 }

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Toggle(isOn: binding) {
                HStack(spacing: 8) {
                    Text(LocalizedStringKey(language.titleKey))
                    Text(language.code)
                        .font(.caption.weight(.semibold))
                        .padding(.horizontal, 6)
                        .padding(.vertical, 2)
                        .background(Capsule().fill(Color.secondary.opacity(0.15)))
                }
            }
            .disabled(isOnlyEnabled)

            if isEnabled, let position {
                HStack(spacing: 16) {
                    (Text("languages.order") + Text(" \(position + 1)"))
                        .font(.caption)
                        .foregroundColor(.secondary)
                    Spacer(minLength: 0)
                    Button {
                        store.move(language, by: -1)
                    } label: {
                        Image(systemName: "arrow.up")
                    }
                    .disabled(position == 0)
                    Button {
                        store.move(language, by: 1)
                    } label: {
                        Image(systemName: "arrow.down")
                    }
                    .disabled(position >= store.enabledLanguages.count - 1)
                }
                .buttonStyle(.borderless)
            }
        }
        .appRow()
    }

    private var binding: Binding<Bool> {
        Binding(get: { store.isEnabled(language) },
                set: { store.setEnabled(language, $0) })
    }
}
