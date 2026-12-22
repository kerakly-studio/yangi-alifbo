import Foundation

/// The notifications list and what the user has read. Everything is kept on this
/// device; the read ids are never sent anywhere.
@MainActor
final class NotificationsStore: ObservableObject {

    @Published private(set) var items: [NotificationItem] = []
    @Published private(set) var readIds: Set<String>
    @Published private(set) var isLoading = false

    private let defaults: UserDefaults
    private static let readKey = "notifications.read"
    private static let cacheKey = "notifications.cache"

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        readIds = Set(defaults.stringArray(forKey: Self.readKey) ?? [])
        if let cached = defaults.data(forKey: Self.cacheKey),
           let parsed = try? NotificationsFeed.parse(cached) {
            items = NotificationsFeed.newestFirst(parsed)
        }
    }

    /// Re-reads what the page saved (read ids, cache) without touching the network.
    func reload() {
        readIds = Set(defaults.stringArray(forKey: Self.readKey) ?? [])
        if let cached = defaults.data(forKey: Self.cacheKey),
           let parsed = try? NotificationsFeed.parse(cached) {
            items = NotificationsFeed.newestFirst(parsed)
        }
    }

    var unreadCount: Int { NotificationsFeed.unreadCount(items, read: readIds) }

    func markRead(_ id: String) {
        guard !readIds.contains(id) else { return }
        readIds.insert(id)
        defaults.set(Array(readIds), forKey: Self.readKey)
    }

    func markAllRead() {
        readIds.formUnion(items.map(\.id))
        defaults.set(Array(readIds), forKey: Self.readKey)
    }

    /// Replaces the list with the server's. On a network or format error the saved
    /// list stays as it was.
    func refresh() async {
        isLoading = true
        defer { isLoading = false }
        guard let data = try? await Self.load(),
              let parsed = try? NotificationsFeed.parse(data) else { return }
        defaults.set(data, forKey: Self.cacheKey)
        items = NotificationsFeed.newestFirst(parsed)
    }

    /// Release: one plain GET carrying only the platform. Debug: a bundled sample,
    /// because the API is not live yet.
    private static func load() async throws -> Data {
        #if DEBUG
        return Data(NotificationsSample.json.utf8)
        #else
        var request = URLRequest(url: URL(string: "https://kerakly.uz/api/yangi-alifbo/notifications?platform=ios")!)
        request.timeoutInterval = 10
        request.httpShouldHandleCookies = false
        let (data, response) = try await URLSession.shared.data(for: request)
        guard (response as? HTTPURLResponse)?.statusCode == 200 else { throw NotificationsFeed.ParseError() }
        return data
        #endif
    }
}

#if DEBUG
/// Three sample messages for debug builds.
enum NotificationsSample {
    static let json = """
    {"items":[
     {"id":"3","title":"Yangi versiya chiqdi","body":"Klaviaturada emoji paneli va raqam paneli yangilandi. Batafsil maʼlumot saytda.","url":"https://kerakly.uz/yangi-alifbo","important":false,"created_at":"2026-11-27T09:30:00+05:00"},
     {"id":"2","title":"Muhim yangilanish","body":"Eng soʻnggi versiyaga yangilashingizni tavsiya qilamiz: xatolar tuzatildi.","important":true,"created_at":"2026-11-20T18:00:00+05:00"},
     {"id":"1","title":"Xush kelibsiz!","body":"Yangi alifbo klaviaturasini tanlaganingiz uchun rahmat.","important":false,"created_at":"2026-11-01T12:00:00Z"}
    ]}
    """
}
#endif
