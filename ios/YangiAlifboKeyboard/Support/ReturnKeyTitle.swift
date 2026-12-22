import UIKit

/// Spec 3.6 — the return cap is named after the host field's `returnKeyType`.
enum ReturnKeyTitle {

    /// Fallback glyph when the field asks for a plain newline.
    static let defaultGlyph = "\u{23CE}"

    /// Go, Search, Send and Done are drawn in the accent colour; a plain return and
    /// the rest (Next, Join, ...) look like every other key.
    static func isAccent(_ type: UIReturnKeyType) -> Bool {
        switch type {
        case .go, .google, .yahoo, .search, .send, .done: return true
        default: return false
        }
    }

    static func title(for type: UIReturnKeyType) -> String {
        switch type {
        case .go:
            return L10n.text("key.return.go")
        case .google, .yahoo, .search:
            return L10n.text("key.return.search")
        case .join:
            return L10n.text("key.return.join")
        case .next:
            return L10n.text("key.return.next")
        case .route:
            return L10n.text("key.return.route")
        case .send:
            return L10n.text("key.return.send")
        case .done:
            return L10n.text("key.return.done")
        case .emergencyCall:
            return L10n.text("key.return.call")
        case .continue:
            return L10n.text("key.return.continue")
        case .default:
            return defaultGlyph
        @unknown default:
            return defaultGlyph
        }
    }
}
