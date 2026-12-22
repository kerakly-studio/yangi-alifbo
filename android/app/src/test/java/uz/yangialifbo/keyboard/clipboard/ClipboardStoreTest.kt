package uz.yangialifbo.keyboard.clipboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** History, pinning, expiry and the hard cap. */
class ClipboardStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private var now = 1_000_000L

    private fun store(file: File = File(folder.root, "clip.txt")) =
        ClipboardStore(file) { now }

    @Test
    fun newestClippingComesFirst() {
        val store = store()
        store.add("one")
        now += 1000
        store.add("two")
        assertEquals(listOf("two", "one"), store.entries().map { it.text })
    }

    @Test
    fun blankTextIsIgnored() {
        val store = store()
        store.add("   ")
        store.add("")
        assertTrue(store.entries().isEmpty())
    }

    @Test
    fun copyingTheSameTextAgainMovesItUpInsteadOfDuplicating() {
        val store = store()
        store.add("a")
        now += 1000
        store.add("b")
        now += 1000
        store.add("a")
        assertEquals(listOf("a", "b"), store.entries().map { it.text })
    }

    @Test
    fun unpinnedClippingsExpireAfterAnHour() {
        val store = store()
        store.add("old")
        now += ClipboardStore.EXPIRY_MS + 1
        store.add("fresh")
        assertEquals(listOf("fresh"), store.entries().map { it.text })
    }

    @Test
    fun pinnedClippingsNeverExpireAndStayOnTop() {
        val store = store()
        store.add("keep")
        store.setPinned("keep", true)
        now += ClipboardStore.EXPIRY_MS * 5
        store.add("new")
        assertEquals(listOf("keep", "new"), store.entries().map { it.text })
    }

    @Test
    fun theHistoryIsCappedAtTwentyEntries() {
        val store = store()
        repeat(30) {
            now += 10
            store.add("item $it")
        }
        val entries = store.entries()
        assertEquals(ClipboardStore.MAX_ENTRIES, entries.size)
        assertEquals("item 29", entries.first().text)
    }

    @Test
    fun removeAndClearForgetEntries() {
        val store = store()
        store.add("a")
        store.add("b")
        store.remove("a")
        assertEquals(listOf("b"), store.entries().map { it.text })
        store.clear()
        assertTrue(store.entries().isEmpty())
    }

    @Test
    fun historySurvivesAReload() {
        val file = File(folder.root, "clip.txt")
        val first = store(file)
        first.add("persisted")
        first.setPinned("persisted", true)
        val reloaded = store(file)
        assertEquals(listOf("persisted"), reloaded.entries().map { it.text })
        assertTrue(reloaded.entries().first().pinned)
    }

    @Test
    fun theHistoryIsHandedToTheWriterNotWrittenByTheStoreItself() {
        val file = File(folder.root, "writer.txt")
        val writes = ArrayList<Pair<File, String>>()
        val store = ClipboardStore(file, { f, text -> writes += f to text }) { now }
        store.add("first")
        store.add("second")
        assertEquals(2, writes.size)
        assertEquals(file, writes.last().first)
        assertTrue(writes.last().second.contains("second") && writes.last().second.contains("first"))
        assertTrue("the store must not write on its own", !file.exists())
    }

    @Test
    fun anAtomicWriteReplacesTheFileAndLeavesNoTempFile() {
        val file = File(folder.root, "atomic.txt")
        writeFileAtomically(file, "one")
        writeFileAtomically(file, "two")
        assertEquals("two", file.readText())
        assertTrue(!File(file.path + ".tmp").exists())
    }

    @Test
    fun theBackgroundWriterKeepsOrderAndTheLastWriteWins() {
        val file = File(folder.root, "async.txt")
        val writer = AsyncFileWriter()
        val store = ClipboardStore(file, writer::write) { now }
        repeat(20) { index ->
            now += 1000
            store.add("item $index")
        }
        writer.awaitIdle()
        val reloaded = ClipboardStore(file) { now }
        assertEquals("item 19", reloaded.entries().first().text)
        assertEquals(ClipboardStore.MAX_ENTRIES.coerceAtMost(20), reloaded.entries().size)
    }

    @Test
    fun theSameFileGivesTheSameSharedStore() {
        val file = File(folder.root, "shared.txt")
        assertTrue(ClipboardStore.shared(file) === ClipboardStore.shared(File(file.path)))
        assertTrue(ClipboardStore.shared(file) !== ClipboardStore.shared(File(folder.root, "other.txt")))
    }

    @Test
    fun separateInstancesLetAClearedClippingComeBack() {
        // The bug the shared store fixes: the host app cleared through its own instance.
        val file = File(folder.root, "stale.txt")
        val keyboard = ClipboardStore(file) { now }
        keyboard.add("secret")
        ClipboardStore(file) { now }.clear()
        keyboard.add("later")
        assertTrue(ClipboardStore(file) { now }.entries().any { it.text == "secret" })
    }

    @Test
    fun clearingThroughTheSharedStoreEmptiesWhatTheKeyboardSees() {
        val file = File(folder.root, "cleared.txt")
        val keyboard = ClipboardStore.shared(file)
        keyboard.add("secret")
        ClipboardStore.shared(file).clear() // what the host app's button does
        keyboard.add("later")
        ClipboardStore.awaitSharedWrites()
        assertEquals(listOf("later"), keyboard.entries().map { it.text })
        assertEquals(listOf("later"), ClipboardStore(file).entries().map { it.text })
    }
}
