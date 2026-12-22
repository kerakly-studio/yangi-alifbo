import SwiftUI

/// "Qisqartmalar": the user's shortcuts. A list, a plus button, a tap to edit, a swipe (or long press) to
/// delete after asking; below it, read-only, the iPhone's own text replacements the keyboard has written down.
struct AbbreviationsScreen: View {

    private struct Editing: Identifiable {
        let id = UUID()
        let original: Abbreviation?
    }

    private let store = AbbreviationStore.shared
    @State private var items: [Abbreviation] = []
    @State private var system: [Abbreviation] = []
    @State private var editing: Editing?
    @State private var pendingDelete: Abbreviation?

    var body: some View {
        List {
            if items.isEmpty {
                Section {
                    VStack(alignment: .leading, spacing: 6) {
                        Text("abbr.empty.title").font(.headline)
                        Text("abbr.empty.body").font(.callout).foregroundColor(.secondary)
                    }
                    .padding(.vertical, 6)
                }
            } else {
                Section(footer: Text("abbr.hint")) {
                    ForEach(items, id: \.shortcut) { entry in
                        Button { editing = Editing(original: entry) } label: { row(entry) }
                            .buttonStyle(.plain)
                            .swipeActions(edge: .trailing, allowsFullSwipe: false) {
                                Button(role: .destructive) { pendingDelete = entry } label: {
                                    Label("abbr.delete", systemImage: "trash")
                                }
                            }
                            .contextMenu {
                                Button(role: .destructive) { pendingDelete = entry } label: {
                                    Label("abbr.delete", systemImage: "trash")
                                }
                            }
                    }
                }
            }
            systemSection
        }
        .navigationTitle(Text("typing.abbreviations"))
        .toolbar {
            ToolbarItem(placement: .navigationBarTrailing) {
                Button { editing = Editing(original: nil) } label: { Image(systemName: "plus") }
                    .accessibilityLabel(Text("abbr.add"))
            }
        }
        .sheet(item: $editing) { target in
            AbbreviationEditor(original: target.original, store: store) { reload() }
        }
        .alert(item: $pendingDelete) { entry in
            Alert(title: Text("abbr.delete.title"),
                  message: Text(verbatim: "\(entry.shortcut) → \(entry.phrase)"),
                  primaryButton: .destructive(Text("abbr.delete")) {
                      store.remove(entry.shortcut)
                      reload()
                  },
                  secondaryButton: .cancel(Text("abbr.cancel")))
        }
        .onAppear(perform: reload)
    }

    /// The iPhone's text replacements: shown only when the keyboard could write them down (Full Access).
    @ViewBuilder private var systemSection: some View {
        if KeyboardPrefs.shared.reportedFullAccess == true {
            Section(header: Text("abbr.system.title"), footer: Text("abbr.system.footer")) {
                if system.isEmpty {
                    Text("abbr.system.empty").foregroundColor(.secondary)
                } else {
                    ForEach(system, id: \.shortcut) { row($0) }
                }
            }
        } else {
            Section(footer: Text("abbr.system.needs_full_access")) { EmptyView() }
        }
    }

    private func row(_ entry: Abbreviation) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(entry.shortcut)
            Text(entry.phrase).font(.caption).foregroundColor(.secondary).lineLimit(2)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .contentShape(Rectangle())
    }

    private func reload() {
        store.reloadIfChanged()
        items = store.items
        system = store.system
    }
}

extension Abbreviation: Identifiable {
    var id: String { shortcut }
}

/// Add and edit in one sheet: "Qisqartma" and "Matn". A bad value stays in the sheet with a note.
private struct AbbreviationEditor: View {
    let original: Abbreviation?
    let store: AbbreviationStore
    let onDone: () -> Void

    @Environment(\.presentationMode) private var presentation
    @State private var shortcut = ""
    @State private var phrase = ""
    @State private var shortcutError: LocalizedStringKey?
    @State private var phraseError: LocalizedStringKey?

    var body: some View {
        NavigationView {
            Form {
                Section(header: Text("abbr.field.shortcut"), footer: error(shortcutError)) {
                    TextField("", text: $shortcut)
                        .autocapitalization(.none)
                        .disableAutocorrection(true)
                }
                Section(header: Text("abbr.field.phrase"), footer: error(phraseError)) {
                    TextEditor(text: $phrase).frame(minHeight: 110)
                }
            }
            .navigationTitle(Text(original == nil ? "abbr.new.title" : "abbr.edit.title"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("abbr.cancel") { presentation.wrappedValue.dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("abbr.save", action: save)
                }
            }
        }
        .onAppear {
            shortcut = original?.shortcut ?? ""
            phrase = original?.phrase ?? ""
        }
    }

    @ViewBuilder private func error(_ key: LocalizedStringKey?) -> some View {
        if let key { Text(key).foregroundColor(.red) }
    }

    private func save() {
        let entered = shortcut.trimmingCharacters(in: .whitespacesAndNewlines)
        switch AbbreviationStore.shortcutProblem(entered) {
        case .length?: shortcutError = "abbr.error.length"
        case .characters?: shortcutError = "abbr.error.characters"
        default:
            let same = store.own(entered)
            let editingSame = original.map { AbbreviationStore.key($0.shortcut) == AbbreviationStore.key(entered) } ?? false
            shortcutError = same != nil && !editingSame ? "abbr.error.duplicate" : nil
        }
        phraseError = AbbreviationStore.phraseProblem(phrase) == nil ? nil : "abbr.error.phrase"
        guard shortcutError == nil, phraseError == nil else { return }
        store.put(Abbreviation(shortcut: entered, phrase: phrase), replacing: original?.shortcut)
        onDone()
        presentation.wrappedValue.dismiss()
    }
}
