import Foundation
import UIKit

/// The emoji list, read once on a background queue and kept for the life of the extension.
/// The list is small (a few hundred KB as strings); what costs memory is drawing, which
/// the panel limits to the cells on screen.
final class EmojiCatalog {
    static let shared = EmojiCatalog()

    /// The list without what this phone cannot draw; nil until `start()` has finished.
    private(set) var data: EmojiData?
    /// Called on the main queue when `data` becomes available.
    var onReady: (() -> Void)?

    private var started = false
    private let queue = DispatchQueue(label: "uz.yangialifbo.emoji", qos: .userInitiated)

    func start(url: URL? = Bundle.main.url(forResource: "emoji", withExtension: "txt"),
               store: EmojiStore = .shared) {
        guard !started, data == nil, let url else { return }
        started = true
        queue.async { [weak self] in
            let result = Self.load(url: url, store: store)
            DispatchQueue.main.async {
                guard let self else { return }
                self.data = result
                self.onReady?()
            }
        }
    }

    static func load(url: URL, store: EmojiStore) -> EmojiData? {
        guard let text = try? String(contentsOf: url, encoding: .utf8) else { return nil }
        let raw = EmojiData.parse(text)
        let key = "\(UIDevice.current.systemVersion)_\(raw.flat.count)"
        let support: EmojiSupport
        if let cached = store.cachedSupport(for: key) {
            support = cached
        } else {
            support = EmojiSupport.compute(raw, hasGlyph: GlyphCheck.canDraw)
            store.saveSupport(support, for: key)
            Log.debug("Emoji glyph check: \(support.missing.count) hidden, \(support.noSkins.count) without tones")
        }
        return support.filter(raw)
    }
}
