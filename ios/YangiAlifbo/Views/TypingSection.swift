import SwiftUI

/// "Yozish": the suggestions and the automatic replacement. The arrangement is picked in `LayoutScreen`.
struct TypingSection: View {

    @EnvironmentObject private var store: PreferencesStore
    @State private var abbreviationCount = AbbreviationStore.shared.count

    var body: some View {
        Section(header: Text("typing.title"), footer: Text("typing.summary")) {
            Toggle(isOn: $store.suggestionsEnabled) {
                SettingLabel(title: "typing.suggestions", icon: "sparkles")
            }
            .appRow()
            VStack(alignment: .leading, spacing: 2) {
                Toggle(isOn: $store.autoCorrectEnabled) {
                    SettingLabel(title: "typing.autocorrect", icon: "arrow.triangle.2.circlepath")
                }
                .disabled(!store.suggestionsEnabled)
                if !store.suggestionsEnabled {
                    Text("typing.autocorrect.hint")
                        .font(.caption)
                        .foregroundColor(.secondary)
                        .padding(.leading, 40)
                }
            }
            .appRow()

            NavigationLink {
                AbbreviationsScreen()
            } label: {
                SettingValueLabel(title: "typing.abbreviations",
                                  icon: "text.badge.plus",
                                  value: Text(verbatim: String(abbreviationCount)))
            }
            .appRow()
            .onAppear {
                AbbreviationStore.shared.reloadIfChanged()
                abbreviationCount = AbbreviationStore.shared.count
            }

            #if VOICE
            VoiceRow()
            #endif
        }
    }
}
