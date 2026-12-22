package uz.yangialifbo.keyboard.clipboard

import java.io.File

/**
 * The clipboard history, kept in a single file inside the app's own storage.
 *
 * Nothing leaves the device and nothing is shared with other apps. Unpinned clippings
 * expire after an hour, which is what a user expects of a keyboard that quietly watches
 * everything they copy.
 *
 * The on-disk format is one record per line — `pinned\tcopiedAt\ttext` with the text's
 * own newlines escaped — so the store stays plain Kotlin and is unit-testable without
 * an Android runtime.
 */
class ClipboardStore(
    private val file: File,
    /**
     * Where the serialized history goes. The default writes on the calling thread, which
     * keeps the unit tests simple; the keyboard passes [AsyncFileWriter.write] so the main
     * thread never touches storage on a copy.
     */
    private val writer: (File, String) -> Unit = ::writeFileAtomically,
    private val now: () -> Long = System::currentTimeMillis,
) {

    private val entries = ArrayList<ClipEntry>()
    private var loaded = false

    /** Current history, pinned first, newest first within each group. */
    fun entries(): List<ClipEntry> {
        ensureLoaded()
        prune()
        return entries.sortedWith(compareByDescending<ClipEntry> { it.pinned }.thenByDescending { it.copiedAt })
    }

    /**
     * Records a new clipping. A repeat of something already stored is moved back to the
     * top rather than duplicated, and blank text is ignored.
     */
    fun add(text: String) {
        if (text.isBlank()) return
        ensureLoaded()
        val existing = entries.firstOrNull { it.text == text }
        entries.remove(existing)
        entries += ClipEntry(text, now(), pinned = existing?.pinned == true)
        prune()
        save()
    }

    /** Pins or unpins a clipping; pinned ones survive the hourly sweep. */
    fun setPinned(text: String, pinned: Boolean) {
        ensureLoaded()
        val index = entries.indexOfFirst { it.text == text }
        if (index < 0) return
        entries[index] = entries[index].copy(pinned = pinned)
        save()
    }

    fun remove(text: String) {
        ensureLoaded()
        entries.removeAll { it.text == text }
        save()
    }

    /** Wipes the history, including pinned clippings — the privacy escape hatch. */
    fun clear() {
        ensureLoaded()
        entries.clear()
        save()
    }

    /** Drops expired clippings and trims the history to [MAX_ENTRIES]. */
    private fun prune() {
        val deadline = now() - EXPIRY_MS
        entries.removeAll { !it.pinned && it.copiedAt < deadline }
        if (entries.size <= MAX_ENTRIES) return
        val keep = entries
            .sortedWith(compareByDescending<ClipEntry> { it.pinned }.thenByDescending { it.copiedAt })
            .take(MAX_ENTRIES)
        entries.retainAll(keep.toSet())
    }

    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        val raw = runCatching { file.takeIf { it.isFile }?.readText() }.getOrNull() ?: return
        for (line in raw.lineSequence()) {
            if (line.isEmpty()) continue
            val parts = line.split(FIELD, limit = 3)
            if (parts.size < 3) continue
            val text = decode(parts[2])
            if (text.isEmpty()) continue
            entries += ClipEntry(text, parts[1].toLongOrNull() ?: 0L, parts[0] == "1")
        }
    }

    private fun save() {
        val body = entries.joinToString(LINE) { entry ->
            listOf(
                if (entry.pinned) "1" else "0",
                entry.copiedAt.toString(),
                encode(entry.text),
            ).joinToString(FIELD)
        }
        runCatching { writer(file, body) }
    }

    /** Escapes the separators so a clipping may contain tabs and newlines. */
    private fun encode(text: String): String =
        text.replace("\\", "\\\\").replace("\n", "\\n").replace("\t", "\\t")

    private fun decode(stored: String): String {
        val out = StringBuilder(stored.length)
        var index = 0
        while (index < stored.length) {
            val char = stored[index]
            if (char == '\\' && index + 1 < stored.length) {
                index++
                when (stored[index]) {
                    'n' -> out.append('\n')
                    't' -> out.append('\t')
                    else -> out.append(stored[index])
                }
            } else {
                out.append(char)
            }
            index++
        }
        return out.toString()
    }

    companion object {
        private val instances = HashMap<String, ClipboardStore>()
        private val sharedWriter = AsyncFileWriter()

        /**
         * The one store of [file] in this process, writing in the background.
         *
         * The keyboard and the host app's "Clear clipboard" button share a process, and
         * a store keeps its history in memory: a second instance clearing the file left
         * the keyboard's copy intact, which then wrote the "cleared" clippings back on
         * the next copy. Both must go through the same object.
         */
        @Synchronized
        fun shared(file: File): ClipboardStore =
            instances.getOrPut(file.absolutePath) { ClipboardStore(file, sharedWriter::write) }

        /** Blocks until every queued write of the shared stores is on disk; for tests. */
        fun awaitSharedWrites() = sharedWriter.awaitIdle()

        /** Unpinned clippings disappear an hour after they were copied. */
        const val EXPIRY_MS = 60L * 60L * 1000L

        /** Upper bound on the history, pinned clippings included. */
        const val MAX_ENTRIES = 20

        const val FILE_NAME = "clipboard.txt"

        private const val FIELD = "\t"
        private const val LINE = "\n"
    }
}
