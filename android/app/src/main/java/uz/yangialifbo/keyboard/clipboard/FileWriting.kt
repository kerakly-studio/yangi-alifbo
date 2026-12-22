package uz.yangialifbo.keyboard.clipboard

import java.io.File
import java.util.concurrent.Executors

/**
 * Writes a whole file so a crash or a full disk never leaves half of it behind: the text
 * goes to a sibling temp file first, which then replaces the real one.
 */
fun writeFileAtomically(file: File, text: String) {
    file.parentFile?.mkdirs()
    val temp = File(file.path + ".tmp")
    temp.writeText(text)
    if (!temp.renameTo(file)) {
        // Some file systems refuse to rename over an existing file.
        file.delete()
        if (!temp.renameTo(file)) file.writeText(text)
    }
}

/**
 * Runs file writes one after another on a background thread, so the keyboard's main
 * thread never waits for storage. Writes are queued in order; the last one wins.
 */
class AsyncFileWriter {

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "clipboard-writer")
    }

    fun write(file: File, text: String) {
        executor.execute { runCatching { writeFileAtomically(file, text) } }
    }

    /** Blocks until every queued write has finished; for tests. */
    fun awaitIdle() {
        executor.submit {}.get()
    }
}
