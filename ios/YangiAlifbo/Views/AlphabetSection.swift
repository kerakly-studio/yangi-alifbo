import SwiftUI

/// Spec 1 and 5 — the new alphabet and the old → new conversion table, opened in place under its row.
struct AlphabetRows: View {

    private let columns = [GridItem(.adaptive(minimum: 36), spacing: 8)]
    @State private var expanded = false

    var body: some View {
        Button {
            withAnimation { expanded.toggle() }
        } label: {
            HStack {
                SettingLabel(title: "alphabet.menu", icon: "textformat.abc")
                    .foregroundColor(.primary)
                Spacer(minLength: 0)
                Image(systemName: "chevron.right")
                    .font(.footnote.weight(.semibold))
                    .foregroundColor(Color(.tertiaryLabel))
                    .rotationEffect(.degrees(expanded ? 90 : 0))
            }
        }
        .appRow()
        .accessibilityValue(Text(expanded ? "alphabet.less" : "alphabet.more"))

        if expanded {
            LazyVGrid(columns: columns, spacing: 8) {
                ForEach(UzAlphabet.letters + [UzAlphabet.tutuq], id: \.self) { letter in
                    Text(letter.uppercased())
                        .font(.system(size: 17, weight: .medium))
                        .frame(width: 36, height: 36)
                        .background(
                            RoundedRectangle(cornerRadius: 8, style: .continuous)
                                .fill(Color.secondary.opacity(0.12))
                        )
                }
            }
            .padding(.vertical, 4)

            Text("alphabet.legacy.title")
                .font(.footnote.weight(.semibold))
                .foregroundColor(.secondary)

            ForEach(UzAlphabet.legacyTable) { pair in
                HStack {
                    Text(pair.legacy)
                        .font(.system(.body, design: .monospaced))
                    Image(systemName: "arrow.right")
                        .font(.caption)
                        .foregroundColor(.secondary)
                    Text(pair.modern)
                        .font(.system(.body, design: .monospaced).weight(.semibold))
                    Spacer()
                }
            }
        }
    }
}
