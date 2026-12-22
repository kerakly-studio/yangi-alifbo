import SwiftUI

/// "Ma'lumotlar": the two clear rows. Each asks first, says it cannot be undone, then confirms briefly.
///
/// The clipboard history lives in the keyboard; the learned words in its own container. Here the
/// user only empties them.
struct DataSection: View {

    @EnvironmentObject private var store: PreferencesStore
    @EnvironmentObject private var toaster: Toaster
    @State private var askingWords = false
    @State private var askingClipboard = false

    var body: some View {
        Section(header: Text("group.data"), footer: Text("clipboard.settings.note")) {
            Button { askingWords = true } label: {
                SettingLabel(title: "typing.clear", icon: "trash")
                    .foregroundColor(.primary)
            }
            .appRow()
            .confirmationDialog("clear.words.title", isPresented: $askingWords, titleVisibility: .visible) {
                Button("clear.confirm.action", role: .destructive) {
                    store.clearLearnedWords()
                    toaster.show("typing.cleared")
                }
                Button("clear.confirm.cancel", role: .cancel) {}
            } message: {
                Text("clear.words.body")
            }

            Button { askingClipboard = true } label: {
                SettingLabel(title: "clipboard.settings.clear", icon: "doc.on.clipboard")
                    .foregroundColor(.primary)
            }
            .appRow()
            .confirmationDialog("clear.clipboard.title", isPresented: $askingClipboard, titleVisibility: .visible) {
                Button("clear.confirm.action", role: .destructive) {
                    ClipboardStore.shared.clear()
                    toaster.show("clipboard.settings.cleared")
                }
                Button("clear.confirm.cancel", role: .cancel) {}
            } message: {
                Text("clear.clipboard.body")
            }
        }
    }
}
