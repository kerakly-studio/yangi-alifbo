import Combine
import Foundation
import UIKit

/// Observable façade over `KeyboardPrefs` for the SwiftUI layer.
///
/// `KeyboardPrefs` stays a plain value store so the extension can use it
/// without importing SwiftUI or Combine.
///
/// The properties are *computed* (they read and write straight through to the
/// App Group defaults) instead of `@Published` mirrors: the shared container is
/// the single source of truth, so no second copy can drift, and the keyboard
/// extension picks every change up on its next `viewWillAppear`.
final class PreferencesStore: ObservableObject {

    private let prefs: KeyboardPrefs

    /// `false` when the App Group is not configured — surfaced in the UI so the
    /// developer notices immediately instead of debugging "my settings are
    /// ignored" later on.
    let usesSharedContainer: Bool

    init(prefs: KeyboardPrefs = .shared) {
        self.prefs = prefs
        self.usesSharedContainer = prefs.usesSharedContainer
    }

    // MARK: - Typing

    var hapticsEnabled: Bool {
        get { prefs.hapticsEnabled }
        set { write { prefs.hapticsEnabled = newValue } }
    }

    var soundEnabled: Bool {
        get { prefs.soundEnabled }
        set { write { prefs.soundEnabled = newValue } }
    }

    /// Spec §3.3 — two spaces in a row type a period.
    var doubleSpacePeriodEnabled: Bool {
        get { prefs.doubleSpacePeriodEnabled }
        set { write { prefs.doubleSpacePeriodEnabled = newValue } }
    }

    var themeMode: ThemeMode {
        get { prefs.themeMode }
        set { write { prefs.themeMode = newValue } }
    }

    /// Spec §2 — one of the seven `uz_new` layouts.
    var layoutVariant: LayoutVariant {
        get { prefs.layoutVariant }
        set { write { prefs.layoutVariant = newValue } }
    }

    // MARK: - Suggestions

    var suggestionsEnabled: Bool {
        get { prefs.suggestionsEnabled }
        set { write { prefs.suggestionsEnabled = newValue } }
    }

    var autoCorrectEnabled: Bool {
        get { prefs.autoCorrectEnabled }
        set { write { prefs.autoCorrectEnabled = newValue } }
    }

    /// The keyboard forgets the learned words when it next reads the settings.
    func clearLearnedWords() {
        write { prefs.learnedWordsClearRequest += 1 }
    }

    // MARK: - Languages (spec §5a)

    var enabledLanguages: [KeyboardLanguage] {
        get { prefs.enabledLanguages }
        set { write { prefs.enabledLanguages = newValue } }
    }

    var activeLanguage: KeyboardLanguage {
        get { prefs.activeLanguage }
        set { write { prefs.activeLanguage = newValue } }
    }

    func isEnabled(_ language: KeyboardLanguage) -> Bool {
        prefs.enabledLanguages.contains(language)
    }

    /// Enables or disables one language, never leaving the list empty.
    func setEnabled(_ language: KeyboardLanguage, _ isOn: Bool) {
        var list = prefs.enabledLanguages
        if isOn {
            guard !list.contains(language) else { return }
            list.append(language)
        } else {
            guard list.count > 1 else { return }
            list.removeAll { $0 == language }
        }
        enabledLanguages = list
    }

    /// Moves a language up or down in the globe's cycle order.
    func move(_ language: KeyboardLanguage, by offset: Int) {
        var list = prefs.enabledLanguages
        guard let index = list.firstIndex(of: language) else { return }
        let target = index + offset
        guard list.indices.contains(target) else { return }
        list.remove(at: index)
        list.insert(language, at: target)
        enabledLanguages = list
    }

    private func write(_ change: () -> Void) {
        objectWillChange.send()
        change()
        // A keyboard that is already on screen is another process: tell it to re-read.
        prefs.flush()
        PreferencesSignal.post()
    }

    /// Forces a redraw, e.g. after coming back from the system settings.
    func reload() {
        objectWillChange.send()
    }
}
