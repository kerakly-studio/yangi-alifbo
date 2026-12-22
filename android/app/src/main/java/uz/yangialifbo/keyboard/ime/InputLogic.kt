package uz.yangialifbo.keyboard.ime

import android.os.SystemClock
import android.text.InputType
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.adaptive.WordRules
import uz.yangialifbo.keyboard.ime.hangul.HangulComposer
import uz.yangialifbo.keyboard.model.ShiftState

/**
 * Editor-facing logic of the keyboard: the shift / caps-lock state machine,
 * auto-capitalisation, text commits, word deletion, caret movement and the naming of
 * the enter key. Holds no Android view, so it is unit-testable on the JVM.
 */
class InputLogic(
    private val host: Host,
    /** Milliseconds on a monotonic clock; replaced in unit tests. */
    private val clock: () -> Long = { SystemClock.uptimeMillis() },
) {

    /** The bridge to the hosting [android.inputmethodservice.InputMethodService]. */
    interface Host {
        val inputConnection: InputConnection?
        val editorInfo: EditorInfo?

        /** Asks the host to repaint after a state change. */
        fun onInputStateChanged()

        /** Sends a raw key event (used for caret movement and plain newlines). */
        fun sendKey(keyCode: Int)

        /** `inputType` of the focused editor, [InputType.TYPE_NULL] when unknown. */
        val inputType: Int get() = editorInfo?.inputType ?: InputType.TYPE_NULL
    }

    /** Builds Korean syllables out of jamo; idle for every other language. */
    private val hangul = HangulComposer()

    /** True while a Korean layer is mounted, so jamo go through [hangul]. */
    var composesHangul: Boolean = false
        set(value) {
            if (field == value) return
            if (field) flushComposition()
            field = value
        }

    /** True for right-to-left languages, which invert the caret drag. */
    var isRtl: Boolean = false

    /** Current capitalisation state. */
    var shiftState: ShiftState = ShiftState.OFF
        private set

    private var lastShiftTapAt = 0L

    /** The one-shot shift was set by pressing Shift, not by the automatic capital at a sentence start. */
    private var shiftByHand = false

    /**
     * A two-symbol key of a tablet layout types its upper symbol: Shift was pressed by hand and is still
     * waiting for its one key. Neither the automatic capital nor Caps Lock turns a digit into a symbol.
     */
    val upperSymbols: Boolean get() = shiftState == ShiftState.SHIFTED && shiftByHand

    /** Mirrors the `double_space_period` preference. */
    var doubleSpacePeriodEnabled: Boolean = true

    /** When the last plain space was typed, or [NO_SPACE] if anything else came after it. */
    private var lastSpaceAt = NO_SPACE

    /**
     * Advances the shift state. A second tap inside [DOUBLE_TAP_MS] engages caps lock;
     * any tap while caps lock is on releases it.
     */
    fun onShiftPressed() {
        val now = clock()
        val isDoubleTap = now - lastShiftTapAt <= DOUBLE_TAP_MS
        lastShiftTapAt = now
        shiftState = when {
            shiftState == ShiftState.CAPS_LOCKED -> ShiftState.OFF
            isDoubleTap -> ShiftState.CAPS_LOCKED
            shiftState == ShiftState.SHIFTED -> ShiftState.OFF
            else -> ShiftState.SHIFTED
        }
        shiftByHand = shiftState == ShiftState.SHIFTED
        host.onInputStateChanged()
    }

    /** The Caps Lock key of a tablet layout: engages Caps Lock, or releases it. */
    fun onCapsLockPressed() {
        shiftState = if (shiftState == ShiftState.CAPS_LOCKED) ShiftState.OFF else ShiftState.CAPS_LOCKED
        shiftByHand = false
        host.onInputStateChanged()
    }

    /**
     * Commits [text] and consumes a one-shot shift. On a Korean layer the jamo is fed
     * to the syllable automaton instead, and only finished blocks are committed.
     */
    fun commitText(text: String) {
        lastSpaceAt = NO_SPACE
        val ic = host.inputConnection
        if (composesHangul && ic != null) {
            val result = hangul.input(text)
            ic.beginBatchEdit()
            if (result.committed.isNotEmpty()) ic.commitText(result.committed, CURSOR_AFTER_TEXT)
            ic.setComposingText(result.composing, CURSOR_AFTER_TEXT)
            ic.endBatchEdit()
        } else {
            ic?.commitText(text, CURSOR_AFTER_TEXT)
        }
        if (shiftState == ShiftState.SHIFTED) {
            shiftState = ShiftState.OFF
            shiftByHand = false
            host.onInputStateChanged()
        }
    }

    /**
     * The editor reported a new selection. A Korean block in progress is ended when the
     * caret has left it (tapped elsewhere, moved by another app): otherwise the next
     * jamo would be glued onto a block the user has moved away from.
     *
     * An editor that reports no composing region (`candidatesStart < 0`) is left alone:
     * some never report one, and resetting on every update would break typing there.
     * Updates our own edits cause are harmless: they put the caret at the region's end.
     */
    fun onSelectionChanged(newSelStart: Int, newSelEnd: Int, candidatesStart: Int, candidatesEnd: Int) {
        if (!composesHangul || !hangul.isComposing) return
        if (candidatesStart < 0) return
        if (newSelStart == candidatesEnd && newSelEnd == candidatesEnd) return
        hangul.reset()
        host.inputConnection?.finishComposingText()
    }

    /** Ends any Korean block in progress; called before anything that is not a jamo. */
    fun flushComposition() {
        if (!hangul.isComposing) return
        hangul.finish()
        host.inputConnection?.finishComposingText()
    }

    /**
     * Deletes the selection when there is one, otherwise the last user-perceived
     * character: a whole emoji (flag, skin tone, family, ...), not one code point of it.
     */
    fun deleteBackward() {
        lastSpaceAt = NO_SPACE
        val ic = host.inputConnection ?: return
        if (composesHangul) {
            // Backspace peels one jamo off the block before it touches the editor.
            hangul.backspace()?.let { remaining ->
                ic.setComposingText(remaining, CURSOR_AFTER_TEXT)
                if (remaining.isEmpty()) ic.finishComposingText()
                return
            }
        }
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            deleteLastGrapheme(ic)
        }
        refreshAutoCapitalize()
    }

    private fun deleteLastGrapheme(ic: InputConnection) {
        val before = ic.getTextBeforeCursor(GRAPHEME_LOOKBEHIND, 0)
        val units = if (before.isNullOrEmpty()) 0 else Graphemes.lastLength(before)
        if (units > 0) {
            ic.deleteSurroundingText(units, 0)
        } else {
            // The editor would not show its text; fall back to a plain code point.
            ic.deleteSurroundingTextInCodePoints(1, 0)
        }
    }

    /** Deletes the trailing whitespace plus the word that precedes the caret. */
    fun deleteWord() {
        lastSpaceAt = NO_SPACE
        flushComposition()
        val ic = host.inputConnection ?: return
        val before = ic.getTextBeforeCursor(WORD_LOOKBEHIND, 0)
        if (before.isNullOrEmpty()) return
        var index = before.length
        while (index > 0 && before[index - 1].isWhitespace()) index--
        while (index > 0 && !before[index - 1].isWhitespace()) index--
        var toDelete = before.length - index
        // A window cut inside a surrogate pair starts with a lone low half; take the high
        // half too, or half an emoji would be left in the text.
        if (index == 0 && toDelete > 0 && Character.isLowSurrogate(before[0])) toDelete++
        if (toDelete > 0) ic.deleteSurroundingText(toDelete, 0)
        refreshAutoCapitalize()
    }

    /**
     * Commits a space and re-evaluates auto-capitalisation for the next sentence.
     *
     * A second space soon after the first, behind a letter, a digit or a closing
     * bracket or quote, turns the pair into `. ` (when [doubleSpacePeriodEnabled] and
     * the field allows it). A third space is a plain space again.
     */
    fun commitSpace(): Boolean {
        flushComposition()
        val ic = host.inputConnection ?: return false
        if (replaceDoubleSpace(ic)) {
            lastSpaceAt = NO_SPACE
            refreshAutoCapitalize()
            return true
        }
        ic.commitText(" ", CURSOR_AFTER_TEXT)
        lastSpaceAt = clock()
        refreshAutoCapitalize()
        return false
    }

    /** Several edits the editor should see as one. */
    fun batch(edits: () -> Unit) {
        val ic = host.inputConnection
        ic?.beginBatchEdit()
        try {
            edits()
        } finally {
            ic?.endBatchEdit()
        }
    }

    /** True when the caret has nothing selected and [text] stands right in front of it. */
    fun endsWith(text: String): Boolean {
        val ic = host.inputConnection ?: return false
        if (!ic.getSelectedText(0).isNullOrEmpty()) return false
        return ic.getTextBeforeCursor(text.length, 0)?.toString() == text
    }

    /**
     * Up to [window] characters in front of the caret and a couple behind it, as the editor holds
     * them now; null while text is selected or when the editor would not say.
     */
    fun aroundCaret(window: Int): Pair<CharSequence, CharSequence>? {
        val ic = host.inputConnection ?: return null
        if (!ic.getSelectedText(0).isNullOrEmpty()) return null
        val before = ic.getTextBeforeCursor(window, 0) ?: return null
        return before to (ic.getTextAfterCursor(2, 0) ?: "")
    }

    /**
     * True when [word], right in front of the caret, is a whole word that may be rewritten:
     * nothing selected, no letter behind the caret, and in front of it neither more of a word
     * nor the start of an address, a tag or a path (`@`, `#`, `/`, `.`).
     */
    fun isWholeWord(word: String): Boolean {
        val ic = host.inputConnection ?: return false
        if (!ic.getSelectedText(0).isNullOrEmpty()) return false
        val before = ic.getTextBeforeCursor(word.length + 2, 0)?.toString() ?: return false
        if (!before.endsWith(word)) return false
        val front = before.dropLast(word.length)
        val previous = front.lastOrNull()
        if (previous != null) {
            if (previous.isLetterOrDigit() || previous in ADDRESS_MARKS) return false
            // An apostrophe in front is an opening quote only when no letter precedes it.
            if (WordRules.isApostrophe(previous.code) && front.getOrNull(front.length - 2)?.isLetter() == true) return false
        }
        val next = ic.getTextAfterCursor(1, 0)?.firstOrNull() ?: return true
        return !next.isLetterOrDigit() && !WordRules.isApostrophe(next.code)
    }

    /** Rewrites the [length] characters in front of the caret as [text]; the caller has checked them. */
    fun replaceBeforeCursor(length: Int, text: String) {
        lastSpaceAt = NO_SPACE
        val ic = host.inputConnection ?: return
        batch {
            if (length > 0) ic.deleteSurroundingText(length, 0)
            ic.commitText(text, CURSOR_AFTER_TEXT)
        }
    }

    /** A word was taken from the suggestions: a waiting one-shot shift is used up. */
    fun consumeShift() {
        if (shiftState == ShiftState.SHIFTED) {
            shiftState = ShiftState.OFF
            shiftByHand = false
            host.onInputStateChanged()
        }
        refreshAutoCapitalize()
    }

    /** A one-shot shift ends without looking at the editor: the emoji search types no sentences. */
    fun dropShift() {
        if (shiftState != ShiftState.SHIFTED) return
        shiftState = ShiftState.OFF
        shiftByHand = false
        host.onInputStateChanged()
    }

    /** Swaps the space in front of the caret for `. ` when the rules allow it. */
    private fun replaceDoubleSpace(ic: InputConnection): Boolean {
        if (!doubleSpacePeriodEnabled) return false
        if (lastSpaceAt == NO_SPACE || clock() - lastSpaceAt > DoubleSpacePeriod.WINDOW_MS) return false
        if (!DoubleSpacePeriod.isFieldAllowed(host.inputType)) return false
        val before = ic.getTextBeforeCursor(2, 0)
        if (before == null || before.length < 2 || before[1] != ' ') return false
        if (!DoubleSpacePeriod.canEndSentence(before[0])) return false
        ic.beginBatchEdit()
        ic.deleteSurroundingText(1, 0)
        ic.commitText(". ", CURSOR_AFTER_TEXT)
        ic.endBatchEdit()
        return true
    }

    /**
     * Performs the editor action declared in `imeOptions`, or inserts a newline when the
     * field is multi-line or declares no action.
     *
     * The newline is committed as text, as Gboard does, not sent as an ENTER key event:
     * many editors (Flutter, Compose) handle a key event later, so the auto-capitalise
     * check right after it would still see the old line and leave the letters small.
     * The key event remains the fallback when there is no input connection.
     */
    fun performEnter() {
        lastSpaceAt = NO_SPACE
        flushComposition()
        val info = host.editorInfo
        val options = info?.imeOptions ?: 0
        val action = options and EditorInfo.IME_MASK_ACTION
        val suppressed = options and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0
        if (!suppressed && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            host.inputConnection?.performEditorAction(action)
        } else {
            val ic = host.inputConnection
            if (ic != null) ic.commitText(NEWLINE, CURSOR_AFTER_TEXT) else host.sendKey(KeyEvent.KEYCODE_ENTER)
        }
        refreshAutoCapitalize()
    }

    /**
     * Moves the caret by [delta] characters using arrow key events. [delta] is the
     * visual direction of the swipe, which [RtlSupport] turns into a logical one.
     */
    fun moveCursor(delta: Int) {
        lastSpaceAt = NO_SPACE
        flushComposition()
        val logical = RtlSupport.caretDelta(delta, isRtl)
        val keyCode = if (logical > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
        repeat(kotlin.math.abs(logical)) { host.sendKey(keyCode) }
    }

    /** Inserts text chosen from the clipboard panel. */
    fun pasteText(text: String) {
        lastSpaceAt = NO_SPACE
        flushComposition()
        host.inputConnection?.commitText(text, CURSOR_AFTER_TEXT)
    }

    /** Resets the state machine when a new editor is attached. */
    fun resetForNewInput() {
        hangul.reset()
        shiftState = ShiftState.OFF
        shiftByHand = false
        lastShiftTapAt = 0L
        lastSpaceAt = NO_SPACE
        refreshAutoCapitalize()
    }

    /**
     * Turns shift on at the start of a sentence when the field asks for it. Caps lock is
     * never overridden.
     */
    fun refreshAutoCapitalize() {
        if (shiftState == ShiftState.CAPS_LOCKED) return
        val ic = host.inputConnection ?: return
        val inputType = host.editorInfo?.inputType ?: InputType.TYPE_NULL
        val shouldCapitalize = ic.getCursorCapsMode(inputType) != 0
        val next = if (shouldCapitalize) ShiftState.SHIFTED else ShiftState.OFF
        if (next != shiftState) {
            shiftState = next
            shiftByHand = false
            host.onInputStateChanged()
        }
    }

    /**
     * String resource for the enter key, or `0` when the generic newline icon is right.
     */
    fun enterLabelRes(): Int {
        val options = host.editorInfo?.imeOptions ?: 0
        if (options and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) return 0
        return when (options and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_SEARCH -> R.string.ime_action_search
            EditorInfo.IME_ACTION_NEXT -> R.string.ime_action_next
            EditorInfo.IME_ACTION_SEND -> R.string.ime_action_send
            EditorInfo.IME_ACTION_DONE -> R.string.ime_action_done
            EditorInfo.IME_ACTION_GO -> R.string.ime_action_go
            EditorInfo.IME_ACTION_PREVIOUS -> R.string.ime_action_previous
            else -> 0
        }
    }

    /** True when enter acts as Go / Search / Send / Done, which are drawn in the accent colour. */
    fun enterIsAccent(): Boolean = isAccentAction(host.editorInfo?.imeOptions ?: 0)

    companion object {
        fun isAccentAction(options: Int): Boolean {
            if (options and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) return false
            return when (options and EditorInfo.IME_MASK_ACTION) {
                EditorInfo.IME_ACTION_GO, EditorInfo.IME_ACTION_SEARCH,
                EditorInfo.IME_ACTION_SEND, EditorInfo.IME_ACTION_DONE -> true
                else -> false
            }
        }

        /** [lastSpaceAt] value meaning "the last thing typed was not a plain space". */
        const val NO_SPACE = Long.MIN_VALUE

        /** Two shift taps inside this window mean caps lock. */
        const val DOUBLE_TAP_MS = 320L

        /** Enough UTF-16 units for the longest emoji sequence (a skin-toned family is 19). */
        const val GRAPHEME_LOOKBEHIND = 48

        /** A word glued to one of these is part of an address, a tag or a path. */
        private const val ADDRESS_MARKS = "@#/\\_."

        /** How much text to inspect when deleting a word. */
        const val WORD_LOOKBEHIND = 64

        /** What the enter key types in a field without an editor action. */
        const val NEWLINE = "\n"

        /** `InputConnection.commitText` counts the caret offset from the inserted text. */
        const val CURSOR_AFTER_TEXT = 1
    }
}
