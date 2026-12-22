package uz.yangialifbo.keyboard.voice

/**
 * The single place that says where the voice model comes from and what it must hash to.
 *
 * Source: tinyasr (GPL-3.0-or-later, https://github.com/dkaraush/tinyasr), our fork
 * https://github.com/kerakly-studio/tinyasr pinned by tag `yangi-alifbo-voice-v1`
 * = commit 27a9038d667b49350b529dfcadb45c210f98be75. The files are the unmodified gzip files from `models/`
 * of that commit.
 *
 * The primary URL is the GitHub Release of the public repo (a direct download link, not the API).
 * It does not exist until that repo and its `voice-model-v1` release are created; until then the
 * fallback (raw file of the fork's tag, plain git, not LFS) serves the same bytes.
 * The SHA-256 is of the downloaded `.gz` bytes and is the same for both URLs.
 */
object VoiceModelConfig {
    const val TINYASR_COMMIT = "27a9038d667b49350b529dfcadb45c210f98be75"
    const val TINYASR_TAG = "yangi-alifbo-voice-v1"

    const val PRIMARY_BASE = "https://github.com/kerakly-studio/yangi-alifbo/releases/download/voice-model-v1/"
    const val FALLBACK_BASE = "https://raw.githubusercontent.com/kerakly-studio/tinyasr/$TINYASR_TAG/models/"

    class Part(
        /** File name on the server (gzip). */
        val remoteName: String,
        /** Name of the unpacked file in `filesDir/voice/`. */
        val localName: String,
        /** SHA-256 (lowercase hex) of the downloaded gzip bytes. */
        val sha256: String,
        /** Size in bytes of the downloaded gzip. */
        val sizeBytes: Long,
    ) {
        /** Both URLs in the order they are tried. */
        val urls: List<String> get() = listOf(PRIMARY_BASE + remoteName, FALLBACK_BASE + remoteName)
    }

    val MODEL = Part(
        remoteName = "uz.tzf.gz",
        localName = "uz.tzf",
        sha256 = "525696fb30a35ca5adb5615faec55553f451b9c2aa5401b33fa15bec2ae833b6",
        sizeBytes = 34_192_850L,
    )
    val VAD = Part(
        remoteName = "silero_vad.onnx.gz",
        localName = "silero_vad.onnx",
        sha256 = "4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13",
        sizeBytes = 1_936_861L,
    )
    val PARTS = listOf(MODEL, VAD)

    /** Bytes to download in total (for the progress and the "34 MB" label). */
    val TOTAL_BYTES: Long get() = PARTS.sumOf { it.sizeBytes }
}
