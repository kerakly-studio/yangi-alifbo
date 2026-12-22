#if VOICE
import Foundation

/// Everything that touches tinyasr runs here, on one queue. Not on the main thread.
final class DictationWorker: @unchecked Sendable {
    private let queue = DispatchQueue(label: "uz.yangialifbo.voice", qos: .userInitiated)
    private static let silenceMs = 3000
    private static let startTimeoutMs = 7000
    private static let chunk = 1600

    private var models: TinyAsrModels?
    private var session: TinyAsrModels.Session?
    private var dictated = DictationText()
    private var watch = SilenceWatch(silenceMs: 3000, startTimeoutMs: 7000)
    private var pending: [Float] = []

    /// Puts the model in memory ahead of the first dictation.
    func load(threads: Int, done: @escaping @MainActor (String?) -> Void) {
        queue.async {
            do {
                if self.models == nil { self.models = try TinyAsrModels(modelPath: VoiceModelStore.modelPath, vadPath: VoiceModelStore.vadPath) }
                self.models?.setThreads(threads)
                Task { @MainActor in done(nil) }
            } catch {
                let message = (error as? TinyAsrModels.LoadError)?.message ?? "\(error)"
                Task { @MainActor in done(message) }
            }
        }
    }

    func open(language: String, done: @escaping @MainActor (String?) -> Void) {
        queue.async {
            do {
                if self.models == nil {
                    let m = try TinyAsrModels(modelPath: VoiceModelStore.modelPath, vadPath: VoiceModelStore.vadPath)
                    m.setThreads(Self.performanceCores())
                    self.models = m
                }
                guard let session = self.models?.newSession(languages: language) else {
                    throw TinyAsrModels.LoadError(message: "session")
                }
                self.session = session
                self.dictated = DictationText()
                self.watch = SilenceWatch(silenceMs: Self.silenceMs, startTimeoutMs: Self.startTimeoutMs)
                self.pending = []
                Task { @MainActor in done(nil) }
            } catch {
                let message = (error as? TinyAsrModels.LoadError)?.message ?? "\(error)"
                Task { @MainActor in done(message) }
            }
        }
    }

    /// 100 ms pieces go to the recognizer and to the silence check.
    func feed(_ samples: [Float], update: @escaping (_ text: String, _ committed: String, _ level: Double, _ verdict: SilenceWatch.Verdict) -> Void) {
        queue.async {
            self.pending += samples
            while self.pending.count >= Self.chunk, let session = self.session {
                let piece = Array(self.pending.prefix(Self.chunk))
                self.pending.removeFirst(Self.chunk)
                self.dictated.handle(session.push(piece))
                let rms = piece.withUnsafeBufferPointer { SilenceWatch.rms($0) }
                let verdict = self.watch.feed(rms: rms, ms: 100)
                update(self.dictated.text, self.dictated.finalText, SilenceWatch.level(rms: rms), verdict)
            }
        }
    }

    func close(done: @escaping (String) -> Void) {
        queue.async {
            if let session = self.session {
                if !self.pending.isEmpty { self.dictated.handle(session.push(self.pending)); self.pending = [] }
                self.dictated.handle(session.finish())
            }
            self.dictated.closeOpen()
            self.session = nil
            done(self.dictated.finalText)
        }
    }

    func unload() { queue.async { self.session = nil; self.models = nil } }

    static func performanceCores() -> Int {
        var n: Int32 = 0
        var size = MemoryLayout<Int32>.size
        if sysctlbyname("hw.perflevel0.physicalcpu", &n, &size, nil, 0) == 0, n > 0 { return Int(n) }
        return max(ProcessInfo.processInfo.activeProcessorCount / 2, 1)
    }
}
#endif
