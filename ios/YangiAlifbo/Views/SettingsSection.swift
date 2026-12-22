import SwiftUI

/// "Sezish": the feedback switches. Theme lives with the keyboard group (`MainMenuSection`).
struct SettingsSection: View {

    @EnvironmentObject private var store: PreferencesStore

    var body: some View {
        Section(header: Text("group.feel")) {
            Toggle(isOn: $store.hapticsEnabled) {
                SettingLabel(title: "settings.haptics", icon: "iphone.radiowaves.left.and.right")
            }
            .appRow()
            Toggle(isOn: $store.soundEnabled) {
                SettingLabel(title: "settings.sound", icon: "speaker.wave.2")
            }
            .appRow()
        }
    }
}
