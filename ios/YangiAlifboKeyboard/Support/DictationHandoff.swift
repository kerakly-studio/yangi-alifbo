#if VOICE
import Foundation

/// What the keyboard and the host app say to each other about voice typing.
///
/// The keyboard never loads the recognizer (an extension has a small memory limit): the host app listens and
/// recognizes. When its warm session is not running, the keyboard opens the app with `yangialifbo://dictate?lang=...`;
/// then the two talk through `VoiceMailbox`. No network, nothing said is kept after use.
enum DictationHandoff {

    static let scheme = "yangialifbo"
    static let host = "dictate"

    /// `uz-Latn`, `uz-Cyrl` or `en`: the languages the model knows (same codes as the Android keyboard).
    enum Language: String, Codable {
        case uzLatin = "uz-Latn"
        case uzCyrillic = "uz-Cyrl"
        case english = "en"
    }

    /// `nil` for the languages the model does not know (Russian, Karakalpak): no microphone there.
    static func language(for language: KeyboardLanguage, variant: LayoutVariant) -> Language? {
        switch language {
        case .uzNew: return variant == .qwertyEn ? .english : .uzLatin
        case .uzCyrl: return .uzCyrillic
        case .en: return .english
        case .ru, .kaa: return nil
        }
    }

    static func url(language: Language) -> URL {
        URL(string: "\(scheme)://\(host)?lang=\(language.rawValue)")!
    }

    /// The language asked for in `url`, or `nil` if it is not a dictation link.
    static func parse(_ url: URL) -> Language?? {
        guard url.scheme == scheme, url.host == host else { return nil }
        let value = URLComponents(url: url, resolvingAgainstBaseURL: false)?
            .queryItems?.first { $0.name == "lang" }?.value
        return .some(value.flatMap(Language.init(rawValue:)))
    }

    private static let readyKey = "dictation.model.ready"
    private static let minutesKey = "voice.session.minutes"
    private static let explainedKey = "voice.session.explained"

    /// How long the app keeps the microphone open without a dictation.
    static let sessionChoices = [1, 5, 15]

    static func sessionMinutes(defaults: UserDefaults? = nil) -> Int {
        let value = (defaults ?? shared)?.integer(forKey: minutesKey) ?? 0
        return sessionChoices.contains(value) ? value : 5
    }

    static func setSessionMinutes(_ minutes: Int, defaults: UserDefaults? = nil) {
        (defaults ?? shared)?.set(minutes, forKey: minutesKey)
    }

    /// Set when the keyboard's explanation was accepted with "don't show again": 🎤 then opens the app at once.
    static func skipsExplanation(defaults: UserDefaults? = nil) -> Bool {
        (defaults ?? shared)?.bool(forKey: explainedKey) ?? false
    }

    static func setSkipsExplanation(_ skips: Bool, defaults: UserDefaults? = nil) {
        (defaults ?? shared)?.set(skips, forKey: explainedKey)
    }

    private static var shared: UserDefaults? {
        AppGroupContainer.isAvailable() ? UserDefaults(suiteName: AppGroupContainer.identifier) : nil
    }

    /// The app says whether the model is downloaded and checked: only then the keyboard shows the microphone.
    static func setModelReady(_ ready: Bool, defaults: UserDefaults? = nil) {
        (defaults ?? shared)?.set(ready, forKey: readyKey)
    }

    static func isModelReady(defaults: UserDefaults? = nil) -> Bool {
        (defaults ?? shared)?.bool(forKey: readyKey) ?? false
    }
}
#endif
