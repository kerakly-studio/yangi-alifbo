package uz.yangialifbo.keyboard.suggest

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import uz.yangialifbo.keyboard.BuildConfig
import java.util.concurrent.Executors

/**
 * Reads the lexicon asset on its own thread, so the keyboard never waits for it; until it is
 * there [lexicon] is null and there are simply no suggestions. [onReady] runs on the main thread.
 */
class LexiconLoader(private val context: Context, private val onReady: () -> Unit) {

    @Volatile
    var lexicon: Lexicon? = null
        private set

    private var started = false
    private var destroyed = false
    private val executor = Executors.newSingleThreadExecutor { Thread(it, "suggest-lexicon") }
    private val main = Handler(Looper.getMainLooper())

    /** Starts reading, once. Called on the main thread. */
    fun load() {
        if (started || destroyed) return
        started = true
        executor.execute {
            val begin = SystemClock.elapsedRealtimeNanos()
            val read = runCatching {
                val lexicon = context.assets.open(Lexicon.ASSET).use { Lexicon.parse(it.readBytes()) }
                runCatching {
                    lexicon.foreign = context.assets.open(Lexicon.FOREIGN_ASSET).use { Lexicon.parseForeign(it.readBytes().decodeToString()) }
                }
                lexicon
            }
            lexicon = read.getOrNull()
            if (BuildConfig.DEBUG) {
                val millis = (SystemClock.elapsedRealtimeNanos() - begin) / 1_000_000
                read.onSuccess { Log.d(TAG, "lexicon: ${it.size} words in $millis ms") }
                    .onFailure { Log.e(TAG, "lexicon unreadable", it) }
            }
            main.post { if (!destroyed) onReady() }
        }
    }

    fun destroy() {
        destroyed = true
        executor.shutdown()
    }

    private companion object {
        const val TAG = "UzLexicon"
    }
}
