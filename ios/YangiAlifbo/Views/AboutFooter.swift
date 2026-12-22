import SwiftUI

/// The About door and the signature under the last group.
struct AboutRow: View {

    var body: some View {
        NavigationLink {
            AboutScreen()
        } label: {
            SettingLabel(title: "about.menu", icon: "info.circle")
        }
        .appRow()
    }
}

struct AboutSignature: View {

    var body: some View {
        VStack(spacing: 2) {
            Text("about.signature")
            Text(AppLinks.versionText)
        }
        .font(.footnote)
        .foregroundColor(.secondary)
        .frame(maxWidth: .infinity)
        .padding(.top, 12)
    }
}
