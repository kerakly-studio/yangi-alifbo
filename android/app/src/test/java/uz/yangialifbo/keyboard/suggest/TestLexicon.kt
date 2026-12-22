package uz.yangialifbo.keyboard.suggest

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ln
import kotlin.math.roundToInt

/** Writes the asset format of `tools/lexicon/build.py` for small hand-made lists. */
object TestLexicon {

    fun bytes(words: Map<String, Int>, following: Map<String, List<String>> = emptyMap()): ByteArray {
        val sorted = words.keys.sortedBy { Lexicon.key(it) }
        val ids = sorted.withIndex().associate { Lexicon.key(it.value) to it.index }
        val text = ByteArrayOutputStream()
        val lengths = sorted.map { val b = it.toByteArray(); text.write(b); b.size }
        val next = sorted.map { word -> following[Lexicon.key(word)].orEmpty().map { ids.getValue(it) } }
        val bigrams = next.sumOf { it.size }
        val buffer = ByteBuffer.allocate(20 + sorted.size * 4 + text.size() + bigrams * 2).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("UZLX".toByteArray()).putShort(1).putShort(0).putInt(sorted.size).putInt(text.size()).putInt(bigrams)
        lengths.forEach { buffer.put(it.toByte()) }
        buffer.put(text.toByteArray())
        sorted.forEach { buffer.putShort((ln(words.getValue(it).toDouble()) * 2048).roundToInt().toShort()) }
        next.forEach { buffer.put(it.size.toByte()) }
        next.flatten().forEach { buffer.putShort(it.toShort()) }
        return buffer.array()
    }

    fun of(words: Map<String, Int>, following: Map<String, List<String>> = emptyMap()): Lexicon =
        Lexicon.parse(bytes(words, following))

    /** The asset the app ships. */
    val shipped: Lexicon by lazy {
        Lexicon.parse(File("src/main/assets/${Lexicon.ASSET}").readBytes()).also {
            it.foreign = Lexicon.parseForeign(File("src/main/assets/${Lexicon.FOREIGN_ASSET}").readText())
        }
    }
}
