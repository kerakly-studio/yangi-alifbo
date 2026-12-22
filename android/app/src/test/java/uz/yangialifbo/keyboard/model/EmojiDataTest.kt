package uz.yangialifbo.keyboard.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EmojiDataTest {

    private val real: EmojiData by lazy {
        // Gradle runs unit tests from the module folder (android/app).
        EmojiData.parse(File("../../emoji/emoji.txt").readLines().asSequence())
    }

    @Test
    fun parsesCategoriesSkinsAndVersions() {
        val data = EmojiData.parse(
            sequenceOf(
                "# comment", "@ faces", "1F600|1.0|", "@ people",
                "1F44B|0.6|1F44B 1F3FB;1F44B 1F3FC;1F44B 1F3FD;1F44B 1F3FE;1F44B 1F3FF",
                "@ unknown", "1F600|1.0|", "garbage",
            ),
        )
        assertEquals(listOf(EmojiCategory.FACES, EmojiCategory.PEOPLE), data.categories.keys.toList())
        assertEquals(Emoji("😀", 1.0f), data.categories.getValue(EmojiCategory.FACES).single())
        val wave = data.categories.getValue(EmojiCategory.PEOPLE).single()
        assertEquals("👋🏻", wave.skins.first())
        assertEquals("👋🏿", wave.skins.last())
        assertEquals(5, wave.skins.size)
    }

    @Test
    fun malformedLinesAreSkipped() {
        val data = EmojiData.parse(sequenceOf("@ faces", "ZZZ|1.0|", "1F600|abc|", "1F600", "1F601|1.0|"))
        assertEquals(listOf("😁"), data.categories.getValue(EmojiCategory.FACES).map { it.text })
    }

    @Test
    fun realFileHasEveryCategoryInOrderAndTheRightSizes() {
        assertEquals(EmojiCategory.entries.drop(1), real.categories.keys.toList())
        assertTrue(real.flat.size in 1800..2200)
        for ((category, list) in real.categories) assertTrue("$category", list.size > 50)
    }

    @Test
    fun realFileKeepsTheFirstEmojiAndSkinForms() {
        assertEquals("😀", real.categories.getValue(EmojiCategory.FACES).first { it.text == "😀" }.text)
        val wave = real.categories.getValue(EmojiCategory.PEOPLE).first { it.text == "👋" }
        assertEquals(listOf("👋🏻", "👋🏼", "👋🏽", "👋🏾", "👋🏿"), wave.skins)
        assertTrue(real.categories.getValue(EmojiCategory.FLAGS).all { it.skins.isEmpty() })
    }

    @Test
    fun noDuplicatesAndNoToneModifierAmongPlainEmoji() {
        val texts = real.flat.map { it.text }
        assertEquals(texts.size, texts.toSet().size)
        assertFalse(texts.any { t -> t.codePoints().anyMatch { it in 0x1F3FB..0x1F3FF } })
    }
}
