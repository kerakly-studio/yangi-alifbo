import Foundation

/// A typing log for our own tests: where each finger landed, which key that typed, and what the
/// replacement decided at each word's end. Only in TestFlight and debug builds, only while the switch in
/// the host app is on, and only on this device: the host app shares the file when the tester asks.
///
/// The keyboard writes it into the App Group container, which it can reach only with Full Access; without
/// it nothing is written. Both targets compile this file: the keyboard writes, the host app shares and
/// clears.
enum TypingLog {

    /// The host app's switch, in the shared preferences.
    static let enabledKey = "typing_log_enabled"

    private static let folderName = "Logs"
    private static let fileName = "typing-log.txt"
    private static let oldFileName = "typing-log.1.txt"
    /// One file grows to this, then becomes the old one; two files at most.
    private static let maxBytes = 512 * 1024

    /// A TestFlight or debug build: a store build never logs, whatever the switch says.
    static var isTestBuild: Bool {
        #if DEBUG
        return true
        #else
        return Bundle.main.appStoreReceiptURL?.lastPathComponent == "sandboxReceipt"
        #endif
    }

    /// Set by the keyboard from the shared preferences each time it appears.
    static var isEnabled = false
    /// On while the keys type into the emoji search: what is typed there is never written down.
    static var isMuted = false

    private static let queue = DispatchQueue(label: "uz.yangialifbo.typing-log", qos: .utility)
    private static let clock: DateFormatter = {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "MM-dd HH:mm:ss.SSS"
        return formatter
    }()

    static var fileURL: URL? {
        AppGroupContainer.folderURL(named: folderName, create: true)?.appendingPathComponent(fileName)
    }

    private static var oldFileURL: URL? {
        AppGroupContainer.folderURL(named: folderName, create: true)?.appendingPathComponent(oldFileName)
    }

    /// Writes one line; `line` is only built while the log is on.
    static func write(_ line: @autoclosure () -> String) {
        guard isEnabled, !isMuted else { return }
        let text = "\(clock.string(from: Date())) \(line())\n"
        queue.async { append(text) }
    }

    private static func append(_ text: String) {
        guard let url = fileURL, let data = text.data(using: .utf8) else { return }
        let manager = FileManager.default
        if let size = (try? manager.attributesOfItem(atPath: url.path)[.size] as? Int), size > maxBytes,
           let old = oldFileURL {
            try? manager.removeItem(at: old)
            try? manager.moveItem(at: url, to: old)
        }
        if !manager.fileExists(atPath: url.path) {
            manager.createFile(atPath: url.path, contents: nil)
        }
        guard let handle = try? FileHandle(forWritingTo: url) else { return }
        defer { try? handle.close() }
        _ = try? handle.seekToEnd()
        try? handle.write(contentsOf: data)
    }

    /// The whole log, older part first, for sharing; nil when there is none.
    static func exportFile() -> URL? {
        let manager = FileManager.default
        var data = Data()
        for url in [oldFileURL, fileURL].compactMap({ $0 }) where manager.fileExists(atPath: url.path) {
            data.append((try? Data(contentsOf: url)) ?? Data())
        }
        guard !data.isEmpty else { return nil }
        let out = manager.temporaryDirectory.appendingPathComponent("yangi-alifbo-typing-log.txt")
        try? data.write(to: out)
        return out
    }

    static func clear() {
        for url in [oldFileURL, fileURL].compactMap({ $0 }) {
            try? FileManager.default.removeItem(at: url)
        }
    }

    /// Short, readable form of a word or key for the log (spaces and new lines made visible).
    static func shown(_ text: String?) -> String {
        guard let text else { return "nil" }
        return "'" + text.replacingOccurrences(of: "\n", with: "⏎").replacingOccurrences(of: " ", with: "␣") + "'"
    }
}
