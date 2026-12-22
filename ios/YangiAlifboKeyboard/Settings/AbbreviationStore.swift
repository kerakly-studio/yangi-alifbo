import Foundation

/// One shortcut and the text it stands for, as the user wrote them.
struct Abbreviation: Codable, Equatable {
    var shortcut: String
    var phrase: String
}

/// The user's own shortcuts ("salam" → "Assalomu alaykum"), kept in one JSON file of the App Group (the
/// app writes it, the keyboard reads it), apart from the learned words: clearing those never touches
/// them. Next to it, the entries of the iPhone's own text replacements, which the keyboard writes down so
/// the app can show them (read-only). Without an App Group both lists are empty (mirrors
/// `AbbreviationStore.kt`).
final class AbbreviationStore {

    static let fileName = "abbreviations.json"
    static let systemFileName = "system_shortcuts.json"
    static let maxShortcut = 30
    static let maxPhrase = 500

    static let shared = AbbreviationStore()

    enum Problem: Equatable {
        case length, characters, phrase
    }

    private let url: URL?
    private let systemURL: URL?
    private(set) var items: [Abbreviation] = []
    private(set) var system: [Abbreviation] = []
    private var index: [String: Abbreviation] = [:]
    private var stamps: [Date?] = [nil, nil]
    private var loaded = false

    init(url: URL? = AppGroupContainer.fileURL(named: AbbreviationStore.fileName),
         systemURL: URL? = AppGroupContainer.fileURL(named: AbbreviationStore.systemFileName)) {
        self.url = url
        self.systemURL = systemURL
    }

    var count: Int { items.count }

    /// Nothing to replace: neither the user's own nor the iPhone's entries.
    var isEmpty: Bool { items.isEmpty && system.isEmpty }

    /// The entry for what was typed: the user's own first, then the iPhone's.
    func find(_ typed: String) -> Abbreviation? { index[AbbreviationStore.key(typed)] }

    /// The user's own entry only (a duplicate check).
    func own(_ shortcut: String) -> Abbreviation? {
        let key = AbbreviationStore.key(shortcut)
        return items.first { AbbreviationStore.key($0.shortcut) == key }
    }

    /// Reads the files again when either changed since the last read.
    func reloadIfChanged() {
        let now = [AbbreviationStore.stamp(url), AbbreviationStore.stamp(systemURL)]
        guard !loaded || now != stamps else { return }
        loaded = true
        stamps = now
        items = AbbreviationStore.read(url)
        system = AbbreviationStore.read(systemURL)
        rebuild()
    }

    /// Adds `entry`, or replaces the one with the same key; `replacing` is the shortcut being edited.
    func put(_ entry: Abbreviation, replacing: String? = nil) {
        reloadIfChanged()
        if let replacing {
            let old = AbbreviationStore.key(replacing)
            items.removeAll { AbbreviationStore.key($0.shortcut) == old }
        }
        let key = AbbreviationStore.key(entry.shortcut)
        items.removeAll { AbbreviationStore.key($0.shortcut) == key }
        items.append(entry)
        save()
    }

    func remove(_ shortcut: String) {
        reloadIfChanged()
        let key = AbbreviationStore.key(shortcut)
        items.removeAll { AbbreviationStore.key($0.shortcut) == key }
        save()
    }

    /// The keyboard has asked the system for its text replacements: kept in memory, and written for the app
    /// when `persist` (Full Access).
    func setSystem(_ entries: [Abbreviation], persist: Bool) {
        reloadIfChanged()
        system = entries
        rebuild()
        if persist, let systemURL, let data = try? JSONEncoder().encode(Wrapper(version: 1, items: entries)) {
            try? data.write(to: systemURL, options: .atomic)
            stamps[1] = AbbreviationStore.stamp(systemURL)
        }
    }

    private func save() {
        rebuild()
        guard let url, let data = try? JSONEncoder().encode(Wrapper(version: 1, items: items)) else { return }
        try? data.write(to: url, options: .atomic)
        stamps[0] = AbbreviationStore.stamp(url)
        // The keyboard may be open behind the app: it reads the list again at once.
        PreferencesSignal.post()
    }

    private func rebuild() {
        var map: [String: Abbreviation] = [:]
        for entry in system { map[AbbreviationStore.key(entry.shortcut)] = entry }
        for entry in items { map[AbbreviationStore.key(entry.shortcut)] = entry }
        index = map
    }

    private struct Wrapper: Codable {
        var version: Int
        var items: [Abbreviation]
    }

    private static func stamp(_ url: URL?) -> Date? {
        guard let url else { return nil }
        return (try? FileManager.default.attributesOfItem(atPath: url.path))?[.modificationDate] as? Date
    }

    private static func read(_ url: URL?) -> [Abbreviation] {
        guard let url, let data = try? Data(contentsOf: url),
              let wrapper = try? JSONDecoder().decode(Wrapper.self, from: data) else { return [] }
        return wrapper.items.filter { shortcutProblem($0.shortcut) == nil && phraseProblem($0.phrase) == nil }
    }

    // MARK: - Rules

    /// The key a shortcut is compared by: lower case, one kind of apostrophe (the tutuq, U+02BC).
    static func key(_ shortcut: String) -> String {
        String(String.UnicodeScalarView(shortcut.lowercased().unicodeScalars.map {
            apostrophes.contains($0) ? "\u{02BC}" : $0
        }))
    }

    private static let apostrophes: Set<Unicode.Scalar> = ["'", "’", "‘", "ʻ", "ʼ", "ʽ", "ʹ", "´", "`"]

    /// Why `shortcut` cannot be one, or nil: letters and apostrophes only (the keyboard reads words, not
    /// digits), 1 to 30 long.
    static func shortcutProblem(_ shortcut: String) -> Problem? {
        if shortcut.isEmpty || shortcut.count > maxShortcut { return .length }
        if shortcut.unicodeScalars.contains(where: { !$0.properties.isAlphabetic && !apostrophes.contains($0) }) { return .characters }
        return nil
    }

    static func phraseProblem(_ phrase: String) -> Problem? {
        phrase.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || phrase.count > maxPhrase ? .phrase : nil
    }

    /// `phrase` in the case `typed` was written: a leading capital makes the first letter big, nothing else changes.
    static func cased(_ phrase: String, typed: String) -> String {
        guard let first = typed.first, first.isUppercase, let head = phrase.first else { return phrase }
        return String(head).uppercased() + phrase.dropFirst()
    }
}
