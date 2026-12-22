import SwiftUI

/// "Nima yangi": reachable only from the About screen.
struct ChangelogScreen: View {

    private let entries: [LocalizedStringKey] = [
        "changelog.1", "changelog.2", "changelog.3",
        "changelog.4", "changelog.5", "changelog.6"
    ]

    var body: some View {
        List {
            Section(header: Text(AppLinks.versionText)) {
                ForEach(Array(entries.enumerated()), id: \.offset) { _, entry in
                    Text(entry)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.vertical, 4)
                }
            }
        }
        .listStyle(.insetGrouped)
        .navigationTitle("about.changelog")
        .navigationBarTitleDisplayMode(.inline)
    }
}
