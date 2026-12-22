#if VOICE
import Foundation

/// Where the voice model comes from and what it must hash to; the same files and checksums as the Android keyboard.
///
/// Source: tinyasr (GPL-3.0-or-later, https://github.com/dkaraush/tinyasr), our unchanged fork
/// https://github.com/kerakly-studio/tinyasr at tag `yangi-alifbo-voice-v1` = commit 27a9038d667b49350b529dfcadb45c210f98be75.
/// The primary URL is the public repo's release (it may not exist yet: then the fork's tag serves the same bytes).
/// The SHA-256 is of the downloaded `.gz` bytes and is the same for both URLs.
enum VoiceModelConfig {
    static let tinyasrCommit = "27a9038d667b49350b529dfcadb45c210f98be75"
    static let primaryBase = "https://github.com/kerakly-studio/yangi-alifbo/releases/download/voice-model-v1/"
    static let fallbackBase = "https://raw.githubusercontent.com/kerakly-studio/tinyasr/yangi-alifbo-voice-v1/models/"

    struct Part {
        let remoteName: String
        let localName: String
        let sha256: String
        let sizeBytes: Int64
        var urls: [URL] { [primaryBase + remoteName, fallbackBase + remoteName].compactMap(URL.init(string:)) }
    }

    static let model = Part(remoteName: "uz.tzf.gz", localName: "uz.tzf",
                            sha256: "525696fb30a35ca5adb5615faec55553f451b9c2aa5401b33fa15bec2ae833b6",
                            sizeBytes: 34_192_850)
    static let vad = Part(remoteName: "silero_vad.onnx.gz", localName: "silero_vad.onnx",
                          sha256: "4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13",
                          sizeBytes: 1_936_861)
    static let parts = [model, vad]
    static var totalBytes: Int64 { parts.reduce(0) { $0 + $1.sizeBytes } }
}
#endif
