import SwiftUI

/// "Klaviatura": the arrangement, the languages and the theme.
///
/// The first two push a full screen (`NavigationLink`, not a sheet) and show the current choice;
/// the theme is a menu picker in the row itself and writes `theme_mode`.
struct MainMenuSection: View {

    @EnvironmentObject private var store: PreferencesStore

    var body: some View {
        Section(header: Text("group.keyboard")) {
            NavigationLink {
                LayoutScreen()
            } label: {
                SettingValueLabel(title: "menu.layout",
                                  icon: "keyboard",
                                  value: Text(LocalizedStringKey(store.layoutVariant.titleKey)))
            }
            .appRow()

            NavigationLink {
                LanguagesScreen()
            } label: {
                SettingValueLabel(title: "menu.languages",
                                  icon: "globe",
                                  value: Text(languageSummary))
            }
            .appRow()

            Picker(selection: $store.themeMode) {
                ForEach(ThemeMode.allCases) { mode in
                    Text(LocalizedStringKey(mode.titleKey)).tag(mode)
                }
            } label: {
                SettingLabel(title: "settings.theme", icon: "paintpalette")
            }
            .pickerStyle(.menu)
            .appRow()
        }
    }

    private var languageSummary: String {
        store.enabledLanguages.map { $0.code }.joined(separator: " · ")
    }
}
