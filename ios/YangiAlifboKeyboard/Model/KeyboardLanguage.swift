import Foundation

/// A language the keyboard can type (spec §5a).
///
/// The catalogue is data driven: adding a language means adding a case here
/// plus its rows in `LanguageCatalog`.
enum KeyboardLanguage: String, CaseIterable, Identifiable {
    case uzNew = "uz_new"
    case uzCyrl = "uz_cyrl"
    case ru
    case en
    case kaa

    var id: String { rawValue }

    /// Label drawn on the space bar (spec §5a).
    var code: String {
        switch self {
        case .uzNew:
            return "UZ"
        case .uzCyrl:
            return "ЎЗ"
        case .ru:
            return "RU"
        case .en:
            return "EN"
        case .kaa:
            return "QQ"
        }
    }

    /// Only the new Uzbek alphabet has the five `layout_variant` layouts.
    var usesLayoutVariant: Bool { self == .uzNew }

    var titleKey: String { "language.\(rawValue)" }

    /// The language that is always available, so `enabled_languages` can never
    /// become empty.
    static let fallback: KeyboardLanguage = .uzNew

    /// Fresh-install default (spec §5a): both Uzbek scripts enabled from the
    /// start, so the user sees the new alphabet and Cyrillic immediately and
    /// just cycles the globe between them.
    static let defaultEnabled: [KeyboardLanguage] = [.uzNew, .uzCyrl]
}
