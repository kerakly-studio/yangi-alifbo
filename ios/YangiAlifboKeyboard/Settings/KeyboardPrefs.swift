import Foundation

/// Shared preferences for the host app **and** the keyboard extension.
///
/// Backed by the App Group suite so both processes see the same values
/// (spec 5). If the App Group is missing — e.g. the developer has not added the
/// capability yet — we fall back to `.standard` so that the app still runs
/// instead of crashing; the keyboard then simply uses the defaults.
final class KeyboardPrefs {

    /// The App Group id (`AppGroupContainer`), the same as in both entitlements files.
    static let suiteName = AppGroupContainer.identifier

    static let shared = KeyboardPrefs()

    /// Preference keys — identical strings on Android (spec 5).
    enum Keys {
        static let haptics = "haptics_enabled"
        static let sound = "sound_enabled"
        static let doubleSpacePeriod = "double_space_period"
        static let themeMode = "theme_mode"
        static let layoutVariant = "layout_variant"
        static let enabledLanguages = "enabled_languages"
        static let activeLanguage = "active_language"
        /// iOS only: set by the keyboard the first time it appears, so the host app knows the
        /// setup really worked (the system gives apps no way to ask).
        static let keyboardUsed = "keyboard_used"
        /// iOS only: the keyboard's `hasFullAccess` at its last appearance, and when that was
        /// (seconds since 1970). Without Full Access iOS may refuse the write, so a missing
        /// value means "not confirmed", never "off".
        static let fullAccess = "full_access"
        static let fullAccessReportedAt = "full_access_reported_at"
        static let suggestions = "suggestions_enabled"
        static let autoCorrect = "autocorrect_enabled"
        /// iOS only: raised by the host app to make the keyboard forget the learned words (they live in the
        /// extension's own container).
        static let learnedWordsClear = "learned_words_clear"
    }

    /// Separator used by `enabled_languages` — same on Android.
    static let languageSeparator = ","

    private let defaults: UserDefaults
    private let suite: String
    /// This process's own defaults: the keyboard without Full Access cannot write the shared ones.
    private let local: UserDefaults

    /// `true` when the App Group container is really reachable, i.e. the host app and
    /// the keyboard share one copy of the settings.
    let usesSharedContainer: Bool

    /// - Parameter groupAvailable: whether the App Group entitlement is held; the
    ///   default asks the system. Injectable so the fallback can be tested.
    init(suiteName: String = KeyboardPrefs.suiteName,
         groupAvailable: Bool? = nil,
         local: UserDefaults = .standard) {
        suite = suiteName
        self.local = local
        let available = groupAvailable ?? AppGroupContainer.isAvailable(identifier: suiteName)
        usesSharedContainer = available
        if available, let shared = UserDefaults(suiteName: suiteName) {
            defaults = shared
        } else {
            defaults = UserDefaults(suiteName: suiteName) ?? .standard
            Log.warning("App Group \(suiteName) unavailable: settings are private to this process.")
        }
        defaults.register(defaults: [
            Keys.haptics: true,
            Keys.sound: false,
            // Spec §3.3 — two spaces in a row type a period, on by default.
            Keys.doubleSpacePeriod: true,
            Keys.themeMode: ThemeMode.system.rawValue,
            // Spec §5 — the widest-key layout is the default.
            Keys.layoutVariant: LayoutVariant.qwertyUz.rawValue,
            // Spec §5a — both Uzbek scripts enabled from a fresh install.
            Keys.enabledLanguages: KeyboardLanguage.defaultEnabled
                .map { $0.rawValue }
                .joined(separator: KeyboardPrefs.languageSeparator),
            Keys.activeLanguage: KeyboardLanguage.fallback.rawValue,
            // `suggestions_enabled` is not registered: see `settleSuggestionsDefault`.
            Keys.autoCorrect: true
        ])
    }

    /// The keyboard has been shown at least once on this device.
    var keyboardUsed: Bool {
        get { defaults.bool(forKey: Keys.keyboardUsed) }
        set { defaults.set(newValue, forKey: Keys.keyboardUsed) }
    }

    /// The keyboard's last report of `hasFullAccess`; `nil` when it never got one through.
    var reportedFullAccess: Bool? {
        defaults.object(forKey: Keys.fullAccess) as? Bool
    }

    /// Called by the keyboard each time it appears. A write the system refuses (no Full
    /// Access on a device) is simply lost; nothing to handle.
    func reportFullAccess(_ hasFullAccess: Bool, at date: Date = Date()) {
        defaults.set(hasFullAccess, forKey: Keys.fullAccess)
        defaults.set(date.timeIntervalSince1970, forKey: Keys.fullAccessReportedAt)
    }

    var hapticsEnabled: Bool {
        get { defaults.bool(forKey: Keys.haptics) }
        set { defaults.set(newValue, forKey: Keys.haptics) }
    }

    var soundEnabled: Bool {
        get { defaults.bool(forKey: Keys.sound) }
        set { defaults.set(newValue, forKey: Keys.sound) }
    }

    var doubleSpacePeriodEnabled: Bool {
        get { defaults.bool(forKey: Keys.doubleSpacePeriod) }
        set { defaults.set(newValue, forKey: Keys.doubleSpacePeriod) }
    }

    var themeMode: ThemeMode {
        get {
            let raw = defaults.string(forKey: Keys.themeMode) ?? ThemeMode.system.rawValue
            return ThemeMode(rawValue: raw) ?? .system
        }
        set { defaults.set(newValue.rawValue, forKey: Keys.themeMode) }
    }

    /// Spec §2 — which of the five `uz_new` layouts is on screen. Default
    /// `qwerty_uz`, the variant with the widest keys (spec §5).
    var layoutVariant: LayoutVariant {
        get {
            let raw = defaults.string(forKey: Keys.layoutVariant)
                ?? LayoutVariant.qwertyUz.rawValue
            return LayoutVariant(rawValue: raw) ?? .qwertyUz
        }
        set { defaults.set(newValue.rawValue, forKey: Keys.layoutVariant) }
    }

    /// Keys an earlier version wrote and none reads now: `alphabet_variant` (the arrangement the
    /// removed "Yangi alifbo / Inglizcha QWERTY" toggle went back to) and `keyboard_height` (the
    /// height setting is gone; the keyboard has one height). Deleted once, a no-op when none is stored.
    static let retiredKeys = ["alphabet_variant", "keyboard_height"]

    /// Call after `settleSuggestionsDefault`, which has to see the container as the last version left it.
    func dropRetiredKeys() {
        let stored = Set((defaults.persistentDomain(forName: suite) ?? [:]).keys)
        for key in Self.retiredKeys where stored.contains(key) {
            defaults.removeObject(forKey: key)
        }
    }

    /// The suggestion bar and the learning behind it.
    var suggestionsEnabled: Bool {
        get {
            (defaults.object(forKey: Keys.suggestions) as? Bool)
                ?? (local.object(forKey: Self.decidedKey) as? Bool)
                ?? true
        }
        set { defaults.set(newValue, forKey: Keys.suggestions) }
    }

    /// The decision of `settleSuggestionsDefault`, repeated in this process's own defaults.
    private static let decidedKey = "suggestions_default"

    /// Suggestions start on for a new install and off after an update, and the value is written once.
    ///
    /// - Parameter oldInstallKeys: keys of this process's own defaults that earlier versions wrote.
    ///   Call before this launch writes anything.
    func settleSuggestionsDefault(oldInstallKeys: [String]) {
        guard local.object(forKey: Self.decidedKey) == nil else { return }
        let shared = Set((defaults.persistentDomain(forName: suite) ?? [:]).keys)
        let usedBefore = oldInstallKeys.contains { local.object(forKey: $0) != nil }
        guard let value = KeyboardPrefs.initialSuggestions(storedKeys: shared, usedBefore: usedBefore) else { return }
        defaults.set(value, forKey: Keys.suggestions)
        local.set(value, forKey: Self.decidedKey)
    }

    /// Nil when a value is already stored. Anything an earlier version left behind means an old user.
    static func initialSuggestions(storedKeys: Set<String>, usedBefore: Bool) -> Bool? {
        storedKeys.contains(Keys.suggestions) ? nil : storedKeys.isEmpty && !usedBefore
    }

    /// A space or a mark may rewrite `sh`, `ch`, `o'`, `g'` in the new letters. Works only with suggestions.
    var autoCorrectEnabled: Bool {
        get { defaults.bool(forKey: Keys.autoCorrect) }
        set { defaults.set(newValue, forKey: Keys.autoCorrect) }
    }

    /// `TypingLog`'s switch (TestFlight and debug builds only).
    var typingLogEnabled: Bool {
        get { TypingLog.isTestBuild && defaults.bool(forKey: TypingLog.enabledKey) }
        set { defaults.set(newValue, forKey: TypingLog.enabledKey) }
    }

    /// Host app, each launch: a test build starts with the typing log on (once), a store build always off.
    func settleTypingLogDefault() {
        if !TypingLog.isTestBuild {
            defaults.set(false, forKey: TypingLog.enabledKey)
        } else if defaults.object(forKey: TypingLog.enabledKey) == nil {
            defaults.set(true, forKey: TypingLog.enabledKey)
        }
    }

    /// Goes up each time the user asks for the learned words to be cleared.
    var learnedWordsClearRequest: Int {
        get { defaults.integer(forKey: Keys.learnedWordsClear) }
        set { defaults.set(newValue, forKey: Keys.learnedWordsClear) }
    }

    /// Pushes pending writes out to the shared container so another process that
    /// reads right after a change notification sees them.
    func flush() {
        defaults.synchronize()
    }

    /// `store` is `internal` so the appearance extension can reach it.
    var store: UserDefaults { defaults }

    /// A snapshot of everything the keyboard needs, read once per
    /// `viewWillAppear` so that `build`-time code never touches `UserDefaults`.
    struct Snapshot: Equatable {
        let hapticsEnabled: Bool
        let soundEnabled: Bool
        let doubleSpacePeriodEnabled: Bool
        let themeMode: ThemeMode
        let layoutVariant: LayoutVariant
        let enabledLanguages: [KeyboardLanguage]
        let activeLanguage: KeyboardLanguage
        let suggestionsEnabled: Bool
        let autoCorrectEnabled: Bool
        let learnedWordsClearRequest: Int
    }

    func snapshot() -> Snapshot {
        Snapshot(hapticsEnabled: hapticsEnabled,
                 soundEnabled: soundEnabled,
                 doubleSpacePeriodEnabled: doubleSpacePeriodEnabled,
                 themeMode: themeMode,
                 layoutVariant: layoutVariant,
                 enabledLanguages: enabledLanguages,
                 activeLanguage: activeLanguage,
                 suggestionsEnabled: suggestionsEnabled,
                 autoCorrectEnabled: autoCorrectEnabled,
                 learnedWordsClearRequest: learnedWordsClearRequest)
    }
}
