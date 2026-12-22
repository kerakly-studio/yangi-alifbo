#if VOICE
import Foundation
import Tinyasr

/// Swift face of tinyasr's C API (GPL-3.0-or-later, https://github.com/dkaraush/tinyasr). Main app only: the
/// keyboard extension never links or loads it. Not thread-safe: use one object from one queue.
final class TinyAsrModels {
    struct LoadError: Error { let message: String }

    private let handle: OpaquePointer

    init(modelPath: String, vadPath: String) throws {
        var err = [CChar](repeating: 0, count: 512)
        guard let m = tinyasr_load_file(modelPath, vadPath, &err, err.count) else {
            throw LoadError(message: String(cString: err))
        }
        handle = m
    }

    deinit { tinyasr_free(handle) }

    func setThreads(_ n: Int) { tinyasr_set_threads(handle, UInt32(max(n, 1))) }

    func newSession(languages: String?) -> Session? {
        guard let s = tinyasr_session_new(handle, languages, nil, nil, 0, 0) else { return nil }
        return Session(s)
    }

    final class Session {
        private let handle: OpaquePointer
        fileprivate init(_ handle: OpaquePointer) { self.handle = handle }
        deinit { tinyasr_session_free(handle) }

        /// JSON events of this push, or nil.
        func push(_ pcm: [Float]) -> String? {
            pcm.withUnsafeBufferPointer { p in
                tinyasr_session_push(handle, p.baseAddress, p.count).map { String(cString: $0) }
            }
        }

        func finish() -> String? { tinyasr_session_finish(handle).map { String(cString: $0) } }
    }
}
#endif
