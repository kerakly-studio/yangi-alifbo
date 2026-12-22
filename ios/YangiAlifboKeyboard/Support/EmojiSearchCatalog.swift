import Foundation

/// The search index of `emoji_search.txt`. Unlike `EmojiCatalog` it is not kept for the life of
/// the extension: built on a background queue when the search opens and released when it closes.
/// Main queue only, apart from the parsing itself.
final class EmojiSearchCatalog {
    static let shared = EmojiSearchCatalog()

    private(set) var index: EmojiSearch?
    /// Called on the main queue when `index` becomes available.
    var onReady: (() -> Void)?

    private var loading = false
    /// Raised by `release`, so that a load still running does not bring the index back.
    private var generation = 0
    private let queue = DispatchQueue(label: "uz.yangialifbo.emoji-search", qos: .userInitiated)

    /// - Parameter shown: the emoji this phone can draw, in the panel's order.
    func load(shown: [Emoji], url: URL? = Bundle.main.url(forResource: "emoji_search", withExtension: "txt")) {
        guard index == nil, !loading, let url else { return }
        loading = true
        let wanted = generation
        queue.async { [weak self] in
            let result = (try? String(contentsOf: url, encoding: .utf8)).map { EmojiSearch.parse($0, shown: shown) }
            DispatchQueue.main.async {
                guard let self, self.generation == wanted else { return }
                self.loading = false
                self.index = result
                self.onReady?()
            }
        }
    }

    func release() {
        generation += 1
        loading = false
        index = nil
        onReady = nil
    }
}
