import Foundation

/// The last known state of each link in the push chain, kept in UserDefaults so the
/// About screen can show it in release builds. Never holds a token, only outcomes.
enum PushStatus {

    /// Outcome of one step. `detail` is a short error text, empty on success.
    struct Step: Equatable {
        var ok: Bool
        var detail: String
    }

    enum Key: String, CaseIterable {
        case apns = "push.status.apns"
        case fcmToken = "push.status.fcm"
        case topics = "push.status.topics"
    }

    static let maxDetail = 80

    static func record(_ key: Key, ok: Bool, detail: String = "", defaults: UserDefaults = .standard) {
        defaults.set(["ok": ok, "detail": shorten(detail)] as [String: Any], forKey: key.rawValue)
    }

    /// `nil` while the step has not reported yet.
    static func step(_ key: Key, defaults: UserDefaults = .standard) -> Step? {
        guard let raw = defaults.dictionary(forKey: key.rawValue), let ok = raw["ok"] as? Bool else { return nil }
        return Step(ok: ok, detail: raw["detail"] as? String ?? "")
    }

    static func shorten(_ text: String) -> String {
        let single = text.replacingOccurrences(of: "\n", with: " ").trimmingCharacters(in: .whitespaces)
        return single.count > maxDetail ? String(single.prefix(maxDetail - 1)) + "…" : single
    }

    /// Topics succeed only when every one did; the first error text is kept.
    static func recordTopics(errors: [Error?], defaults: UserDefaults = .standard) {
        let first = errors.compactMap { $0 }.first
        record(.topics, ok: first == nil, detail: first?.localizedDescription ?? "", defaults: defaults)
    }
}
