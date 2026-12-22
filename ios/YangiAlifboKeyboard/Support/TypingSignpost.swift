import Foundation
import os
import QuartzCore

/// Measures what a key press costs: from the moment the press is typed to the moment the text
/// is in the document (`commit`), and until the main thread has finished the follow-up work
/// (`settle`), which is what the next touch has to wait for. Signposts show up in Instruments
/// (category `typing`); in debug builds a line is logged as well.
enum TypingSignpost {

    private static let signposter = OSSignposter(subsystem: AppGroupContainer.scope(), category: "typing")
    private static var state: OSSignpostIntervalState?
    private static var start: CFTimeInterval = 0
    private static var committed: CFTimeInterval = 0
    /// Layouts built since the press (a layout build reads the host's text traits).
    static var layoutBuilds = 0
    static var contextReads = 0
    /// Reads of the host's text traits (debug counter).
    static var proxyReads = 0

    static func begin() {
        start = CACurrentMediaTime()
        layoutBuilds = 0
        contextReads = 0
        state = signposter.beginInterval("press", id: signposter.makeSignpostID())
    }

    /// The text is in the document.
    static func committedText() {
        guard let current = state else { return }
        committed = CACurrentMediaTime()
        signposter.endInterval("press", current)
        state = nil
        #if DEBUG
        Log.debug(String(format: "TYPEPERF commit=%.2fms contextReads=%d", (committed - start) * 1000, contextReads))
        #endif
    }

    /// Times the host's text callbacks, which run on the main thread after every key press
    /// (`textDidChange`, `selectionDidChange`) and delay the next touch.
    static func measure(_ name: StaticString, _ work: () -> Void) {
        let t0 = CACurrentMediaTime()
        let id = signposter.makeSignpostID()
        let interval = signposter.beginInterval(name, id: id)
        let builds = layoutBuilds
        let reads = contextReads
        work()
        signposter.endInterval(name, interval)
        let ms = (CACurrentMediaTime() - t0) * 1000
        #if DEBUG
        Log.debug(String(format: "TYPEPERF %@=%.2fms layouts=%d contextReads=%d", "\(name)", ms,
                         layoutBuilds - builds, contextReads - reads))
        #endif
    }
}
