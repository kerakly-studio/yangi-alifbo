import Foundation

/// Reads the lexicon on a background queue, so the keyboard never waits for it; until it is there
/// `lexicon` is nil and there are simply no suggestions. One copy per process: the system may create
/// several controllers in one extension process. Used from the main thread.
final class LexiconLoader {

    static let shared = LexiconLoader()

    private(set) var lexicon: Lexicon?
    private var isLoading = false
    private var waiting: [() -> Void] = []

    /// Starts reading, once. `onReady` runs on the main thread when this call started or joined a read.
    func load(bundle: Bundle = .main, onReady: @escaping () -> Void) {
        guard lexicon == nil else { return }
        waiting.append(onReady)
        guard !isLoading else { return }
        isLoading = true
        DispatchQueue.global(qos: .userInitiated).async {
            #if DEBUG
            MemoryProbe.log("lexicon: before")
            let start = Date()
            #endif
            let read = LexiconLoader.read(bundle: bundle)
            #if DEBUG
            if let read {
                Log.debug(String(format: "LEXICON %d words in %.0f ms", read.count, Date().timeIntervalSince(start) * 1000))
            }
            MemoryProbe.log("lexicon: after")
            #endif
            DispatchQueue.main.async {
                self.lexicon = read
                self.isLoading = false
                let callbacks = self.waiting
                self.waiting = []
                callbacks.forEach { $0() }
            }
        }
    }

    static func read(bundle: Bundle) -> Lexicon? {
        guard let url = bundle.url(forResource: Lexicon.resourceName, withExtension: Lexicon.resourceExtension) else {
            Log.warning("Lexicon file missing from the bundle.")
            return nil
        }
        do {
            let lexicon = try Lexicon(data: Data(contentsOf: url, options: .alwaysMapped))
            if let foreign = bundle.url(forResource: Lexicon.foreignResourceName, withExtension: "txt"),
               let text = try? String(contentsOf: foreign, encoding: .utf8) {
                lexicon.foreign = Set(text.split(separator: "\n").map(String.init))
            } else {
                Log.warning("Foreign word list missing from the bundle.")
            }
            return lexicon
        } catch {
            Log.warning("Lexicon unreadable: \(error)")
            return nil
        }
    }
}
