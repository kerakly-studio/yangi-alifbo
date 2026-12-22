package uz.yangialifbo.keyboard.model

import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.ime.VariantTools
import uz.yangialifbo.keyboard.suggest.Suggestion
import uz.yangialifbo.keyboard.suggest.SuggestionBar
import uz.yangialifbo.keyboard.model.Key.Companion.WEIGHT_WIDE

/**
 * Builds the toolbar: the low strip above the keys, identical on every layer and for
 * every language so the keyboard never changes shape under the thumb.
 *
 * Three slots, left to right: [leading] icon keys, a [center] group kept on the
 * screen's middle, and [trailing] icon keys. New buttons (arrows, ...) are added to a
 * slot list. The center holds the letters a language moves up here, or nothing; the word
 * suggestions have a strip of their own above (see [suggestionStrip]).
 */
object ToolbarBuilder {

    /** The toolbar is lower than a letter row. */
    const val HEIGHT_FACTOR = 0.8f

    /** The suggestions' own strip above it while they are on: about 36 dp. */
    const val SUGGESTION_STRIP_FACTOR = 0.68f

    /** Same width budget as the 10-unit letter rows, so unit widths line up. */
    private const val ROW_WEIGHT = 10f

    fun emojiKey(): Key = Key(
        label = "",
        output = "",
        weight = WEIGHT_WIDE,
        type = KeyType.EMOJI_PICKER,
        iconRes = R.drawable.ic_key_emoji,
        flat = true,
    )

    fun clipboardKey(): Key = Key(
        label = "",
        output = "",
        weight = WEIGHT_WIDE,
        type = KeyType.CLIPBOARD,
        iconRes = R.drawable.ic_key_clipboard,
        flat = true,
    )

    /**
     * The toolbar for [layout]: its [LanguageLayout.phoneToolbarLetters] between the icons. With [mic] the
     * clipboard key moves to the left, next to the emoji key, and the microphone takes the right end.
     */
    fun build(layout: LanguageLayout, mic: Boolean = false): KeyRow = build(
        center = layout.phoneToolbarLetters.map { letter -> Key(label = letter, longPress = layout.longPress[letter].orEmpty()) },
        mic = mic,
    )

    /**
     * The strip above the toolbar while the suggestions are on: three equal slots across the
     * whole width. An empty slot is a blank, so with nothing to suggest the strip stays, empty.
     * A key's output is its slot's number.
     */
    fun suggestionStrip(bar: SuggestionBar): KeyRow {
        val weight = ROW_WEIGHT / SuggestionBar.SLOTS
        val keys = bar.slots.mapIndexed { index, suggestion ->
            if (suggestion == null) spacer(weight) else slotKey(bar, index, suggestion, weight)
        }
        return KeyRow(keys, SUGGESTION_STRIP_FACTOR)
    }

    private fun slotKey(bar: SuggestionBar, index: Int, suggestion: Suggestion, weight: Float): Key {
        val quoted = suggestion.kind == Suggestion.Kind.TYPED || suggestion.kind == Suggestion.Kind.REVERT
        return Key(
            label = if (quoted) "«${suggestion.text}»" else suggestion.text,
            output = index.toString(),
            weight = weight,
            type = KeyType.SUGGESTION,
            flat = true,
            emphasis = bar.emphasised && index == 1,
        )
    }

    /**
     * A result in the toolbar's middle, between the emoji and the clipboard key. The slot that has none gives its
     * room to the others, so a long phrase in the middle is not cut short.
     */
    fun resultRow(bar: SuggestionBar, mic: Boolean = false): KeyRow {
        val room = ROW_WEIGHT - 2 * WEIGHT_WIDE
        val shares = if (bar.right == null) floatArrayOf(0.34f, 0.66f, 0f) else floatArrayOf(0.3f, 0.4f, 0.3f)
        val slots = bar.slots.mapIndexedNotNull { index, suggestion ->
            if (suggestion == null || shares[index] == 0f) null else slotKey(bar, index, suggestion, room * shares[index])
        }
        val used = slots.sumOf { it.weight.toDouble() }.toFloat()
        val rest = (room - used).coerceAtLeast(0f)
        // Slot 0 is the first, 1 the second: an unused share at the end stays a gap before the clipboard key.
        return KeyRow(listOf(emojiKey()) + slots + (if (rest > 0.001f) listOf(spacer(rest)) else emptyList()) + endKey(mic), HEIGHT_FACTOR)
    }

    /** The suggestions' strip with one line of [text] across its whole width (a status; not tappable). */
    fun bannerStrip(text: String): KeyRow =
        KeyRow(listOf(Key(label = text, output = "0", weight = ROW_WEIGHT, type = KeyType.SUGGESTION, flat = true, emphasis = false)), SUGGESTION_STRIP_FACTOR)

    /**
     * One row like Gboard's: the emoji key, the three suggestion slots and the clipboard key, for a
     * layout that has no letters in its toolbar (`qwerty_en`) while the suggestions are on.
     */
    fun withSuggestions(bar: SuggestionBar, mic: Boolean = false): KeyRow {
        // With the microphone on, a bar with nothing to offer is the plain toolbar: emoji and clipboard on the left.
        if (mic && bar.slots.all { it == null }) return build(mic = true)
        val weight = (ROW_WEIGHT - 2 * WEIGHT_WIDE) / SuggestionBar.SLOTS
        val slots = suggestionStrip(bar).keys.map { it.copy(weight = weight) }
        return KeyRow(listOf(emojiKey()) + slots + endKey(mic), HEIGHT_FACTOR)
    }

    /** The key at the toolbar's right end while a result or suggestions fill its middle: the microphone, else the clipboard. */
    private fun endKey(mic: Boolean): Key = if (mic) VariantTools.micKey() else clipboardKey()

    /**
     * What may stand in the toolbar's middle in place of the letters while the bar is not on screen: only a
     * result of a resolver (a shortcut's text, a calculation), never a word suggestion. Null when [bar] has none.
     */
    fun results(bar: SuggestionBar): SuggestionBar? =
        bar.takeIf { it.middle?.kind in RESULT_KINDS }

    private val RESULT_KINDS = setOf(Suggestion.Kind.ABBREVIATION, Suggestion.Kind.CALCULATOR)

    /**
     * The toolbar's two states. Nothing to show in its middle: emoji and clipboard left, the [center] letters on the
     * screen's middle, and with [mic] the microphone on the right. [leading] and [trailing] override the defaults.
     */
    fun build(
        center: List<Key> = emptyList(),
        mic: Boolean = false,
        leading: List<Key> = if (mic) listOf(emojiKey(), clipboardKey()) else listOf(emojiKey()),
        trailing: List<Key> = listOf(endKey(mic)),
    ): KeyRow {
        val leadingWeight = leading.sumOf { it.weight.toDouble() }.toFloat()
        val trailingWeight = trailing.sumOf { it.weight.toDouble() }.toFloat()
        val centerWeight = center.sumOf { it.weight.toDouble() }.toFloat()
        // Gaps put the center group on the middle of the row, whatever the slots hold.
        val leftGap = (ROW_WEIGHT / 2f - leadingWeight - centerWeight / 2f).coerceAtLeast(0f)
        val rightGap = (ROW_WEIGHT / 2f - trailingWeight - centerWeight / 2f).coerceAtLeast(0f)
        val keys = buildList {
            addAll(leading)
            if (center.isEmpty()) {
                add(spacer(leftGap + rightGap))
            } else {
                add(spacer(leftGap))
                addAll(center)
                add(spacer(rightGap))
            }
            addAll(trailing)
        }
        return KeyRow(keys, HEIGHT_FACTOR)
    }

    private fun spacer(weight: Float): Key = CommonKeys.spacerKey(weight)
}
