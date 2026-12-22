#if VOICE
import CryptoKit
import Foundation

/// The downloaded voice model: files in Application Support (not backed up), checked by SHA-256 before use.
@MainActor
final class VoiceModelStore: ObservableObject {

    enum State: Equatable {
        case missing
        case downloading(Double)
        case unpacking
        case ready
        case failed(String)
    }

    static let shared = VoiceModelStore()

    @Published private(set) var state: State

    private var task: Task<Void, Never>?
    private var downloader: Downloader?

    private init() {
        state = Self.filesAreReady ? .ready : .missing
        DictationHandoff.setModelReady(state == .ready)
    }

    nonisolated static var folder: URL {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        return base.appendingPathComponent("Voice", isDirectory: true)
    }

    nonisolated static var modelPath: String { folder.appendingPathComponent(VoiceModelConfig.model.localName).path }
    nonisolated static var vadPath: String { folder.appendingPathComponent(VoiceModelConfig.vad.localName).path }
    private static var marker: URL { folder.appendingPathComponent("model.ok") }

    /// Both files are there and the marker, written only after the checksums matched, names this model.
    nonisolated static var filesAreReady: Bool {
        let fm = FileManager.default
        guard fm.fileExists(atPath: folder.appendingPathComponent(VoiceModelConfig.model.localName).path),
              fm.fileExists(atPath: folder.appendingPathComponent(VoiceModelConfig.vad.localName).path),
              let text = try? String(contentsOf: folder.appendingPathComponent("model.ok"), encoding: .utf8) else { return false }
        return text == markerText
    }

    nonisolated private static var markerText: String {
        VoiceModelConfig.parts.map(\.sha256).joined(separator: "\n")
    }

    func download() {
        guard task == nil, state != .ready else { return }
        state = .downloading(0)
        task = Task { [weak self] in
            guard let self else { return }
            do {
                try await self.run()
                self.state = .ready
                DictationHandoff.setModelReady(true)
            } catch is CancellationError {
                self.state = .missing
            } catch {
                self.state = .failed((error as? LocalizedError)?.errorDescription ?? error.localizedDescription)
            }
            self.task = nil
            self.downloader = nil
        }
    }

    func cancel() {
        downloader?.cancel()
        task?.cancel()
    }

    func delete() {
        cancel()
        try? FileManager.default.removeItem(at: Self.folder)
        state = .missing
        DictationHandoff.setModelReady(false)
    }

    private func run() async throws {
        let fm = FileManager.default
        try fm.createDirectory(at: Self.folder, withIntermediateDirectories: true)
        var folder = Self.folder
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try? folder.setResourceValues(values)
        try? fm.removeItem(at: Self.marker)

        let total = Double(VoiceModelConfig.totalBytes)
        var done = 0.0
        for part in VoiceModelConfig.parts {
            let base = done
            let archive = try await fetch(part) { [weak self] received in
                Task { @MainActor in self?.state = .downloading(min((base + received) / total, 1)) }
            }
            defer { try? fm.removeItem(at: archive) }
            done += Double(part.sizeBytes)
            state = .unpacking
            let target = Self.folder.appendingPathComponent(part.localName)
            let partial = target.appendingPathExtension("part")
            try? fm.removeItem(at: partial)
            try await Task.detached(priority: .utility) { try Gunzip.unpack(archive, to: partial) }.value
            try? fm.removeItem(at: target)
            try fm.moveItem(at: partial, to: target)
        }
        try Self.markerText.write(to: Self.marker, atomically: true, encoding: .utf8)
    }

    /// The first URL that gives the right bytes; a 404 or a wrong checksum goes on to the next.
    private func fetch(_ part: VoiceModelConfig.Part, progress: @escaping (Double) -> Void) async throws -> URL {
        var lastError: Error = VoiceError.network
        for url in part.urls {
            try Task.checkCancellation()
            let loader = Downloader()
            downloader = loader
            do {
                let file = try await loader.download(url, progress: progress)
                if try await Self.sha256(of: file) == part.sha256 { return file }
                try? FileManager.default.removeItem(at: file)
                lastError = VoiceError.checksum
            } catch is CancellationError {
                throw CancellationError()
            } catch {
                lastError = error
            }
        }
        throw lastError
    }

    private nonisolated static func sha256(of url: URL) async throws -> String {
        try await Task.detached(priority: .utility) {
            let handle = try FileHandle(forReadingFrom: url)
            defer { try? handle.close() }
            var hasher = SHA256()
            while let chunk = try handle.read(upToCount: 1 << 20), !chunk.isEmpty { hasher.update(data: chunk) }
            return hasher.finalize().map { String(format: "%02x", $0) }.joined()
        }.value
    }
}

enum VoiceError: LocalizedError {
    case network, checksum

    var errorDescription: String? {
        switch self {
        case .network: return NSLocalizedString("voice.error.network", comment: "")
        case .checksum: return NSLocalizedString("voice.error.checksum", comment: "")
        }
    }
}

/// One download to a temporary file, with progress; a status other than 200 fails.
private final class Downloader: NSObject, URLSessionDownloadDelegate {
    private var continuation: CheckedContinuation<URL, Error>?
    private var progress: ((Double) -> Void)?
    private var session: URLSession?
    private var finished = false

    func download(_ url: URL, progress: @escaping (Double) -> Void) async throws -> URL {
        self.progress = progress
        return try await withTaskCancellationHandler {
            try await withCheckedThrowingContinuation { (c: CheckedContinuation<URL, Error>) in
                continuation = c
                let session = URLSession(configuration: .ephemeral, delegate: self, delegateQueue: nil)
                self.session = session
                session.downloadTask(with: url).resume()
            }
        } onCancel: { [weak self] in self?.cancel() }
    }

    func cancel() { session?.invalidateAndCancel() }

    private func finish(_ result: Result<URL, Error>) {
        guard !finished else { return }
        finished = true
        continuation?.resume(with: result)
        session?.finishTasksAndInvalidate()
    }

    func urlSession(_ session: URLSession, downloadTask: URLSessionDownloadTask, didWriteData bytesWritten: Int64,
                    totalBytesWritten: Int64, totalBytesExpectedToWrite: Int64) {
        progress?(Double(totalBytesWritten))
    }

    func urlSession(_ session: URLSession, downloadTask: URLSessionDownloadTask, didFinishDownloadingTo location: URL) {
        guard (downloadTask.response as? HTTPURLResponse)?.statusCode == 200 else { return finish(.failure(VoiceError.network)) }
        // The system removes `location` when this returns.
        let kept = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString + ".gz")
        do {
            try FileManager.default.moveItem(at: location, to: kept)
            finish(.success(kept))
        } catch {
            finish(.failure(error))
        }
    }

    func urlSession(_ session: URLSession, task: URLSessionTask, didCompleteWithError error: Error?) {
        guard let error else { return }
        finish(.failure((error as? URLError)?.code == .cancelled ? CancellationError() : error))
    }
}
#endif
