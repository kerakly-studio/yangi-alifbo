import Foundation

/// The saved word list and the model built from it, in the extension's own container (writable without
/// Full Access). Nothing here leaves the device and the folder is kept out of backups. Mirrors
/// `WordStore.kt`. Used from the main thread; reading and writing the files happen elsewhere.
final class WordStore: UserWords {

    static let wordsFile = "typing_words.tsv"
    static let pairsFile = "typing_bigrams.tsv"

    /// What was read from disk.
    struct Contents {
        var model = UserWordModel()
        var bigrams = UserBigrams()
    }

    private let folder: URL
    private let today: () -> Int
    private let saveEvery: Int
    private let writer: (URL, String) -> Void
    private var contents: Contents?
    private var dirty = 0
    /// The pair reported last, taken back together with its word.
    private var lastPair: (previous: String, word: String)?

    init(folder: URL,
         today: @escaping () -> Int = { Int(Date().timeIntervalSince1970 / 86_400) },
         saveEvery: Int = 50,
         writer: @escaping (URL, String) -> Void = WordStore.writeInBackground) {
        self.folder = folder
        self.today = today
        self.saveEvery = saveEvery
        self.writer = writer
    }

    /// The extension's private folder.
    static var defaultFolder: URL {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        return base.appendingPathComponent("typing", isDirectory: true)
    }

    var isReady: Bool { contents != nil }
    var wordCount: Int { contents?.model.size ?? 0 }

    /// Reads the files. Safe to call off the main thread; hand the result to `install` on it.
    func read() -> Contents {
        var read = Contents()
        if let text = try? String(contentsOf: folder.appendingPathComponent(WordStore.wordsFile), encoding: .utf8) {
            read.model.load(text, today: today())
        }
        if let text = try? String(contentsOf: folder.appendingPathComponent(WordStore.pairsFile), encoding: .utf8) {
            read.bigrams.load(text, today: today())
        }
        return read
    }

    func install(_ read: Contents) {
        if contents == nil { contents = read }
    }

    func load() { install(read()) }

    func onWord(_ word: String) {
        guard contents != nil else { return }
        contents?.model.add(word, today: today())
        changed()
    }

    func onWordUndone(_ word: String) {
        guard contents != nil else { return }
        contents?.model.undo(word, today: today())
        if let pair = lastPair, pair.word == word { contents?.bigrams.undo(pair.previous, pair.word, today: today()) }
        lastPair = nil
        changed()
    }

    func onPair(_ previous: String, _ word: String) {
        guard contents != nil else { return }
        contents?.bigrams.add(previous, word, today: today())
        lastPair = (previous, word)
        changed()
    }

    /// The user took a correction of `spelling` back; `remember` writes that down.
    func keep(_ spelling: String, remember: Bool) {
        guard contents != nil else { return }
        contents?.bigrams.keep(spelling, remember: remember)
        if remember { changed() }
    }

    func count(_ word: String) -> Double { contents?.model.count(word, today: today()) ?? 0 }

    func completions(_ prefix: String, limit: Int) -> [(String, Double)] {
        contents?.model.completions(prefix, limit: limit, today: today()) ?? []
    }

    func following(_ previous: String) -> [(String, Double)] {
        contents?.bigrams.following(previous, today: today()) ?? []
    }

    func isKept(_ spelling: String) -> Bool { contents?.bigrams.isKept(spelling) ?? false }

    /// The keyboard went away: a correction taken back only once is made again from now on.
    func endSession() {
        contents?.bigrams.endSession()
    }

    /// Writes the lists if anything changed since the last save; call when the keyboard goes away.
    func save() {
        guard let contents, dirty > 0 else { return }
        dirty = 0
        writer(folder.appendingPathComponent(WordStore.wordsFile), contents.model.serialize())
        writer(folder.appendingPathComponent(WordStore.pairsFile), contents.bigrams.serialize())
    }

    /// Forgets every learned word and deletes the files.
    func clear() {
        if contents != nil { contents = Contents() }
        lastPair = nil
        dirty = 0
        let folder = self.folder
        WordStore.queue.sync {
            try? FileManager.default.removeItem(at: folder.appendingPathComponent(WordStore.wordsFile))
            try? FileManager.default.removeItem(at: folder.appendingPathComponent(WordStore.pairsFile))
        }
    }

    private func changed() {
        dirty += 1
        if dirty >= saveEvery { save() }
    }

    /// One queue, so writes keep their order.
    static let queue = DispatchQueue(label: "typing-words", qos: .utility)

    static func writeInBackground(_ url: URL, _ text: String) {
        queue.async { write(url, text) }
    }

    static func write(_ url: URL, _ text: String) {
        var folder = url.deletingLastPathComponent()
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try? folder.setResourceValues(values)
        try? Data(text.utf8).write(to: url, options: .atomic)
    }
}
