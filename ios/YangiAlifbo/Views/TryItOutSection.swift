import SwiftUI

/// Spec §5 — one plain line to try the keyboard out, no header. Pinned above the list when the
/// keyboard is ready (so a switch changes the open keyboard in view), scrolled with it otherwise.
struct TryItField: View {

    /// Pinned on top it draws its own rounded card; inside the list the section already is one.
    var framed = true

    @State private var sample = ""
    #if DEBUG
    /// Debug only: which `UIKeyboardType` the field asks for, to see which keyboard iOS shows.
    @State private var debugType = 0
    private let debugTypes: [(String, UIKeyboardType)] = [
        ("default", .default), ("numberPad", .numberPad), ("decimalPad", .decimalPad),
        ("asciiNumber", .asciiCapableNumberPad), ("phonePad", .phonePad), ("namePhone", .namePhonePad)
    ]
    private var keyType: UIKeyboardType { debugTypes[debugType].1 }
    #else
    private var keyType: UIKeyboardType { .default }
    #endif

    var body: some View {
        HStack(spacing: 8) {
            TextField(placeholder, text: $sample)
                .font(.body)
                .keyboardType(keyType)
                #if DEBUG
                .id(debugType)
                #endif
            if !sample.isEmpty {
                Button { sample = "" } label: {
                    Image(systemName: "xmark.circle.fill").foregroundColor(.secondary)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Text("try.clear"))
            }
            #if DEBUG
            Menu {
                Picker("kbd type", selection: $debugType) {
                    ForEach(0..<debugTypes.count, id: \.self) { Text(debugTypes[$0].0).tag($0) }
                }
            } label: {
                Image(systemName: "slider.horizontal.3")
            }
            #endif
        }
        .padding(.horizontal, framed ? 16 : 0)
        .frame(minHeight: AppStyle.rowMinHeight)
        .background(
            RoundedRectangle(cornerRadius: 10, style: .continuous)
                .fill(framed ? Color(.secondarySystemGroupedBackground) : Color.clear)
        )
    }

    /// "Shu yerda yozib ko'ring · Matn": what the field asks for follows the debug picker.
    private var placeholder: String {
        #if DEBUG
        let kind = debugTypes[debugType].0
        #else
        let kind = String(localized: "try.type.text")
        #endif
        return "\(String(localized: "try.placeholder")) · \(kind)"
    }
}
