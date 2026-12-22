import Foundation

/// Where the emoji panel keeps what it learns: recent emoji, per-emoji skin tones and
/// the glyph check's answer. Lives in the same App Group defaults as the other settings.
final class EmojiStore {
    static let shared = EmojiStore()

    private enum Key {
        static let recents = "emoji.recents"
        static let skins = "emoji.skins"
        static let support = "emoji.support"
        static let supportFor = "emoji.support.for"
    }

    private let defaults: UserDefaults
    private(set) var recents: EmojiRecents
    private(set) var skins: SkinChoices

    init(defaults: UserDefaults = KeyboardPrefs.shared.store) {
        self.defaults = defaults
        recents = EmojiRecents.decode(defaults.string(forKey: Key.recents))
        skins = SkinChoices.decode(defaults.string(forKey: Key.skins))
    }

    func use(_ emoji: String) {
        recents.use(emoji)
        defaults.set(recents.encoded, forKey: Key.recents)
    }

    func chooseSkin(base: String, tone: Int) {
        skins.choose(base, tone: tone)
        defaults.set(skins.encoded, forKey: Key.skins)
    }

    /// The cached glyph check, when it was made for `key` (the OS version and list size).
    func cachedSupport(for key: String) -> EmojiSupport? {
        guard defaults.string(forKey: Key.supportFor) == key else { return nil }
        return EmojiSupport.decode(defaults.string(forKey: Key.support))
    }

    func saveSupport(_ support: EmojiSupport, for key: String) {
        defaults.set(support.encoded, forKey: Key.support)
        defaults.set(key, forKey: Key.supportFor)
    }
}
