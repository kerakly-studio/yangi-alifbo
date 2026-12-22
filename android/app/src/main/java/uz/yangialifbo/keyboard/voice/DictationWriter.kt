package uz.yangialifbo.keyboard.voice

/** The text field as the writer needs it; the keyboard backs it with the editor's InputConnection. */
interface DictationField {
    /** The character right before the caret, or null at the start of the field. */
    fun charBeforeCaret(): Char?

    /** Replaces the composing (underlined) text, or starts it at the caret; the caret goes after it. */
    fun setComposing(text: String)

    /** Makes the composing text ordinary text. */
    fun finishComposing()
}

/**
 * Writes recognized words straight into a field while they are being spoken.
 *
 * The words still open (the model may change them) are the field's composing text and are replaced
 * on every update. A sentence the model closes replaces them with its final words and is frozen
 * (finishComposing); the next words start a new composing text after it, with a space between. Nothing
 * here goes through the keyboard's own typing path, so there is no auto replacement, no suggestion and
 * no learning for this text.
 */
class DictationWriter(private val field: DictationField) {
    /** A composing text is in the field. */
    var isOpen = false
        private set

    /** Something of this dictation is already frozen in the field. */
    private var wroteBefore = false
    private var prefix = ""

    /** [committed] words are final, [open] (null = unchanged) are the words still being heard. */
    fun update(committed: List<VoiceRecognizer.Word>, open: List<VoiceRecognizer.Word>?) {
        if (committed.isNotEmpty()) put(committed, freeze = true)
        if (open != null) put(open, freeze = false)
    }

    /** Freezes what is composing now (the last part when listening stops, a field switch, a keystroke). */
    fun freeze() {
        if (!isOpen) return
        field.finishComposing()
        isOpen = false
        wroteBefore = true
    }

    private fun put(words: List<VoiceRecognizer.Word>, freeze: Boolean) {
        val body = VoiceRecognizer.join(words).trim()
        if (body.isEmpty()) {
            if (isOpen) { field.setComposing(""); isOpen = false }
            return
        }
        if (!isOpen) {
            // Read before the composing text exists: afterwards the caret is behind it.
            prefix = if (words.first().join) "" else spaceBefore(field.charBeforeCaret())
            isOpen = true
        }
        field.setComposing(prefix + body)
        if (freeze) this.freeze()
    }

    private fun spaceBefore(c: Char?): String = when {
        c == null || c.isWhitespace() -> ""
        // Our own earlier sentence: always a space, whatever it ended in.
        wroteBefore -> " "
        // Words typed before: a space after a letter, a digit or the end of a clause or sentence.
        c.isLetterOrDigit() || c in ".,;:!?" -> " "
        else -> ""
    }
}
