#if VOICE
import AVFoundation

/// The microphone's buffers as 16 kHz mono floats, the recognizer's input. Used by the voice screen and the warm
/// session alike.
struct AudioTap {
    let format: AVAudioFormat
    let block: AVAudioNodeTapBlock

    struct FormatError: LocalizedError { var errorDescription: String? { "audio format" } }

    init(format: AVAudioFormat, samples: @escaping ([Float]) -> Void) throws {
        guard format.sampleRate > 0,
              let target = AVAudioFormat(commonFormat: .pcmFormatFloat32, sampleRate: 16000, channels: 1, interleaved: false),
              let converter = AVAudioConverter(from: format, to: target) else { throw FormatError() }
        self.format = format
        #if DEBUG
        var wav = DebugWav.load()
        #endif
        block = { buffer, _ in
            let ratio = 16000 / format.sampleRate
            let capacity = AVAudioFrameCount(Double(buffer.frameLength) * ratio) + 32
            guard let out = AVAudioPCMBuffer(pcmFormat: target, frameCapacity: capacity) else { return }
            var supplied = false
            var error: NSError?
            converter.convert(to: out, error: &error) { _, status in
                if supplied { status.pointee = .noDataNow; return nil }
                supplied = true
                status.pointee = .haveData
                return buffer
            }
            guard error == nil, let channel = out.floatChannelData?[0], out.frameLength > 0 else { return }
            var heard = Array(UnsafeBufferPointer(start: channel, count: Int(out.frameLength)))
            #if DEBUG
            wav?.replace(&heard)
            #endif
            samples(heard)
        }
    }
}

#if DEBUG
/// Simulator test: with `Documents/voice/mic.wav` (16 kHz mono 16-bit) in the app's container, the file is heard
/// in place of the microphone, in real time, then silence. It starts again when the file is written anew
/// (`touch`).
struct DebugWav {
    private let url: URL
    private var samples: [Float] = []
    private var at = 0
    private var stamp = Date.distantPast

    static func load() -> DebugWav? {
        let url = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
            .appendingPathComponent("voice/mic.wav")
        return FileManager.default.fileExists(atPath: url.path) ? DebugWav(url: url) : nil
    }

    mutating func replace(_ buffer: inout [Float]) {
        let written = (try? FileManager.default.attributesOfItem(atPath: url.path)[.modificationDate]) as? Date
        if let written, written != stamp, let data = try? Data(contentsOf: url), data.count > 44 {
            stamp = written
            at = 0
            samples = data.dropFirst(44).withUnsafeBytes { raw in
                stride(from: 0, to: raw.count - 1, by: 2).map {
                    Float(Int16(littleEndian: raw.loadUnaligned(fromByteOffset: $0, as: Int16.self))) / 32768
                }
            }
        }
        for i in buffer.indices {
            buffer[i] = at < samples.count ? samples[at] : 0
            at += 1
        }
    }
}
#endif

/// The microphone permission, on every iOS this app runs on.
enum MicrophonePermission {
    static var isGranted: Bool {
        if #available(iOS 17.0, *) { return AVAudioApplication.shared.recordPermission == .granted }
        return AVAudioSession.sharedInstance().recordPermission == .granted
    }

    /// Asks only when it was never asked; the answer comes on the main thread.
    static func request(_ done: @escaping @MainActor (Bool) -> Void) {
        let answer: (Bool) -> Void = { granted in Task { @MainActor in done(granted) } }
        if #available(iOS 17.0, *) {
            AVAudioApplication.requestRecordPermission(completionHandler: answer)
        } else {
            AVAudioSession.sharedInstance().requestRecordPermission(answer)
        }
    }
}
#endif
