import Foundation

/// One entry of the notifications list, as served by the notifications API.
struct NotificationItem: Equatable, Identifiable {
    let id: String
    let title: String
    let body: String
    /// Optional link, opened in the browser. Only http(s) survives parsing.
    let url: URL?
    let important: Bool
    let createdAt: Date
}

/// Parsing and ordering of `{"items":[{id,title,body,url?,important,created_at}]}`.
enum NotificationsFeed {

    struct ParseError: Error {}

    /// Throws `ParseError` when `data` is not the expected shape.
    static func parse(_ data: Data) throws -> [NotificationItem] {
        guard let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let raw = root["items"] as? [[String: Any]] else { throw ParseError() }
        return raw.compactMap { entry in
            guard let id = identifier(entry["id"]) else { return nil }
            var link: URL?
            if let text = entry["url"] as? String, let url = URL(string: text),
               ["http", "https"].contains(url.scheme?.lowercased()) {
                link = url
            }
            return NotificationItem(
                id: id,
                title: entry["title"] as? String ?? "",
                body: entry["body"] as? String ?? "",
                url: link,
                important: entry["important"] as? Bool ?? false,
                createdAt: date(entry["created_at"] as? String ?? "")
            )
        }
    }

    /// Newest first.
    static func newestFirst(_ items: [NotificationItem]) -> [NotificationItem] {
        items.sorted { $0.createdAt > $1.createdAt }
    }

    static func unreadCount(_ items: [NotificationItem], read: Set<String>) -> Int {
        items.filter { !read.contains($0.id) }.count
    }

    /// ISO 8601 with an offset or `Z`, fractional seconds optional. An unreadable
    /// stamp becomes the epoch, so it sorts last.
    static func date(_ text: String) -> Date {
        let plain = ISO8601DateFormatter()
        let fractional = ISO8601DateFormatter()
        fractional.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        return plain.date(from: text) ?? fractional.date(from: text) ?? Date(timeIntervalSince1970: 0)
    }

    private static func identifier(_ value: Any?) -> String? {
        switch value {
        case let text as String: return text.isEmpty ? nil : text
        case let number as NSNumber: return number.stringValue
        default: return nil
        }
    }
}
