#if VOICE
import Foundation

/// Decides from the loudness of 100 ms chunks when dictation should end by itself: `silenceMs` of quiet after the
/// person has spoken, or `startTimeoutMs` without any speech at all (0 = that check is off). Same rules as the
/// Android keyboard's `SilenceWatch`: an energy check with a moving noise floor, so a hum is not speech.
struct SilenceWatch {
    enum Verdict { case listen, silence, noSpeech }

    private let silenceMs: Int
    private let startTimeoutMs: Int
    private(set) var spoke = false
    private var elapsed = 0
    private var quiet = 0
    private var loudRun = 0
    private var floor = -1.0

    init(silenceMs: Int, startTimeoutMs: Int) {
        self.silenceMs = silenceMs
        self.startTimeoutMs = startTimeoutMs
    }

    private static let minFloor = 20.0, maxFloor = 700.0, startFloorMax = 100.0
    private static let onRatio = 3.0, offRatio = 2.0, minOn = 350.0, minOff = 220.0

    /// One chunk of `ms` milliseconds with the RMS `rms` (16-bit sample units).
    mutating func feed(rms: Double, ms: Int) -> Verdict {
        elapsed += ms
        if floor < 0 { floor = min(max(rms, Self.minFloor), Self.startFloorMax) }
        let loud = rms > max(floor * Self.onRatio, Self.minOn)
        let near = rms < max(floor * Self.offRatio, Self.minOff)
        if rms < floor { floor += (rms - floor) * 0.5 } else if !loud && !spoke { floor += (rms - floor) * 0.05 }
        floor = min(max(floor, Self.minFloor), Self.maxFloor)
        if !spoke {
            loudRun = loud ? loudRun + 1 : 0
            if loudRun >= 2 { spoke = true; quiet = 0 }
        } else {
            quiet = near ? quiet + ms : 0
        }
        if spoke && silenceMs > 0 && quiet >= silenceMs { return .silence }
        if !spoke && startTimeoutMs > 0 && elapsed >= startTimeoutMs { return .noSpeech }
        return .listen
    }

    /// RMS of 16-bit-scaled samples (`floats` are in -1...1).
    static func rms(_ floats: UnsafeBufferPointer<Float>) -> Double {
        guard !floats.isEmpty else { return 0 }
        var sum = 0.0
        for v in floats { let s = Double(v) * 32768; sum += s * s }
        return (sum / Double(floats.count)).squareRoot()
    }

    /// Loudness for the screen: -58 dBFS and below is 0, -18 dBFS and above is 1.
    static func level(rms: Double) -> Double {
        let db = 20 * log10(max(rms, 1) / 32768)
        return min(max((db + 58) / 40, 0), 1)
    }
}
#endif
