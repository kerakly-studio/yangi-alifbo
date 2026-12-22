package uz.yangialifbo.keyboard.ime

import android.content.Context
import android.view.inputmethod.InputConnection
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.model.Key
import uz.yangialifbo.keyboard.model.KeyType
import uz.yangialifbo.keyboard.voice.VoiceDictation

/**
 * The tool behind the toolbar's microphone key (voice dictation). The key itself shows only while
 * `VoicePrefs.micKeyAvailable` holds: the user switched voice on and the model is on the phone.
 */
interface VariantTool {
    /** The variant key was tapped. */
    fun onKey()

    /**
     * The user is about to type, delete, move the caret or paste: a tool that has text in the editor
     * which is still changing (a composing text) must settle it first, or the typing would replace it.
     */
    fun onTyping() = Unit

    /**
     * Backspace (or delete word) was pressed. True: the tool used it up (it stopped and settled its
     * text) and nothing is deleted; false: not running, delete as usual.
     */
    fun onBackspace(): Boolean = false

    /** The keyboard left the editor: whatever the tool is doing is over. */
    fun onInputFinished()

    fun onDestroy()
}

/** What the service offers a [VariantTool]. */
interface VariantHost {
    val context: Context
    val inputConnection: InputConnection?

    /** Puts [text] in the editor like a paste: no auto replacement, no suggestions, no learning. */
    fun insertPlainText(text: String)

    /**
     * The tool changed the editor's text itself (through [inputConnection]): the keyboard forgets the
     * word it was tracking, so neither a suggestion nor an automatic correction touches that text.
     */
    fun textChangedByTool()

    /** A line of status over the suggestions' strip; null brings the suggestions back. */
    fun setBanner(text: String?)

    /** Draws the variant key as pressed (a tool is running). */
    fun setActive(active: Boolean)

    /**
     * A tool that listens shows its live loudness: 0..1 while it runs (the variant key turns accent
     * coloured and swells, the banner gets a wave), null when it is over.
     */
    fun setLevel(level: Float?)

    /** One short vibration, if haptics are on in the settings. */
    fun vibrate()

    /** What the dictation should recognize, from the active layout (see `VoiceLanguage`); null: no voice for it. */
    fun voiceLanguage(): String?
}

object VariantTools {
    /** The toolbar's microphone key. */
    fun micKey(): Key = Key(
        label = "",
        output = "",
        weight = Key.WEIGHT_WIDE,
        type = KeyType.VARIANT,
        iconRes = R.drawable.ic_key_mic,
        flat = true,
    )

    fun create(host: VariantHost): VariantTool = VoiceDictation(host)
}
