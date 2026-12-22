package uz.yangialifbo.keyboard.voice

/**
 * Raw JNI surface of libyangivoice.so (see android/app/src/main/cpp). Public on purpose:
 * Kotlin mangles the names of `internal` members, which JNI could not find. Use
 * [VoiceRecognizer], not this.
 */
object NativeTinyAsr {
    /** False when the .so for this ABI was not built (tools/voice/build_tinyasr_android.sh). */
    val available: Boolean = try {
        System.loadLibrary("yangivoice")
        true
    } catch (_: Throwable) {
        // Not only a missing library: a refused load, a security manager, an ABI mismatch. Never a crash.
        false
    }

    @JvmStatic external fun nativeVersion(): Int
    @JvmStatic external fun nativeLoad(asrPath: String, vadPath: String): Long
    @JvmStatic external fun nativeFree(models: Long)
    @JvmStatic external fun nativeSetThreads(models: Long, threads: Int)
    @JvmStatic external fun nativeLangs(models: Long): String
    @JvmStatic external fun nativePinBigCores(): Int
    @JvmStatic external fun nativeSessionNew(models: Long, langs: String?, beam: Int, lowCpu: Boolean): Long
    @JvmStatic external fun nativeSessionPush(session: Long, pcm: FloatArray, n: Int): String?
    @JvmStatic external fun nativeSessionFinish(session: Long): String?
    @JvmStatic external fun nativeSessionFree(session: Long)
    @JvmStatic external fun nativeFileNew(models: Long, langs: String?, beam: Int): Long
    @JvmStatic external fun nativeFilePush(file: Long, pcm: FloatArray, n: Int)
    @JvmStatic external fun nativeFileFinish(file: Long)
    @JvmStatic external fun nativeFileNext(file: Long): String?
    @JvmStatic external fun nativeFileFree(file: Long)
}
