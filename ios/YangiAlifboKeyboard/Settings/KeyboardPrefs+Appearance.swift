import Foundation

/// Language preferences (spec §5a).
///
/// Kept apart from the core preferences so neither file grows unwieldy; both
/// read and write the same App Group store.
extension KeyboardPrefs {

    // MARK: - Languages (spec §5a)

    /// The ordered list the globe key cycles through.
    ///
    /// Never empty: an unknown or empty stored value falls back to
    /// `KeyboardLanguage.fallback`, and duplicates are dropped while the
    /// user's order is kept.
    var enabledLanguages: [KeyboardLanguage] {
        get {
            let raw = store.string(forKey: Keys.enabledLanguages) ?? ""
            var result: [KeyboardLanguage] = []
            for piece in raw.components(separatedBy: KeyboardPrefs.languageSeparator) {
                let id = piece.trimmingCharacters(in: .whitespaces)
                guard let language = KeyboardLanguage(rawValue: id),
                      !result.contains(language) else { continue }
                result.append(language)
            }
            return result.isEmpty ? [KeyboardLanguage.fallback] : result
        }
        set {
            var unique: [KeyboardLanguage] = []
            for language in newValue where !unique.contains(language) {
                unique.append(language)
            }
            let list = unique.isEmpty ? [KeyboardLanguage.fallback] : unique
            store.set(list.map { $0.rawValue }
                        .joined(separator: KeyboardPrefs.languageSeparator),
                      forKey: Keys.enabledLanguages)
            // Keep the active language inside the enabled set.
            if let active = list.first, !list.contains(activeLanguage) {
                activeLanguage = active
            }
        }
    }

    /// The language currently on screen; always one of `enabledLanguages`.
    var activeLanguage: KeyboardLanguage {
        get {
            let raw = store.string(forKey: Keys.activeLanguage)
                ?? KeyboardLanguage.fallback.rawValue
            let stored = KeyboardLanguage(rawValue: raw) ?? .fallback
            let enabled = enabledLanguages
            return enabled.contains(stored) ? stored : (enabled.first ?? .fallback)
        }
        set { store.set(newValue.rawValue, forKey: Keys.activeLanguage) }
    }

    /// The language after `activeLanguage` in the enabled list, wrapping round
    /// (spec §5a — what the globe key does).
    func languageAfterActive() -> KeyboardLanguage {
        let enabled = enabledLanguages
        guard let index = enabled.firstIndex(of: activeLanguage), enabled.count > 1 else {
            return enabled.first ?? .fallback
        }
        return enabled[(index + 1) % enabled.count]
    }
}
