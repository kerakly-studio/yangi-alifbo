package uz.yangialifbo.keyboard.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.nio.file.Files

class VoiceModelStoreTest {
    private val sha = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855" // empty input

    @Test fun configHasOneShaPerPartAndBothUrls() {
        for (p in VoiceModelConfig.PARTS) {
            assertEquals(64, p.sha256.length)
            assertEquals(2, p.urls.size)
            assertTrue(p.urls[0].startsWith("https://github.com/kerakly-studio/yangi-alifbo/releases/download/voice-model-v1/"))
            assertTrue(p.urls[1].contains("/yangi-alifbo-voice-v1/models/"))
        }
    }

    @Test fun mismatchDeletesTheFileAndThrows() {
        val dir = Files.createTempDirectory("vm").toFile()
        val f = java.io.File(dir, "x.part").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        try { VoiceModelStore.verify(f, VoiceModelConfig.MODEL); fail() } catch (e: ModelVerificationException) { }
        assertFalse(f.exists())
    }

    @Test fun badDownloadLeavesNoModelAndTriesBothUrls() {
        val dir = Files.createTempDirectory("vm").toFile()
        val tried = mutableListOf<String>()
        try {
            VoiceModelStore.download(dir, open = { tried += it; ByteArrayInputStream(ByteArray(10)) }) { _, _ -> }
            fail()
        } catch (e: IOException) { }
        assertEquals(2, tried.size)
        assertFalse(VoiceModelStore.isReady(dir))
        assertEquals(0, VoiceModelStore.dir(dir).listFiles()?.size ?: 0)
    }

    @Test fun shaOfEmptyFile() {
        val f = Files.createTempFile("e", "").toFile()
        assertEquals(sha, VoiceModelStore.sha256(f))
    }
}
