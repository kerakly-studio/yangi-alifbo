package uz.yangialifbo.keyboard.ime

import uz.yangialifbo.keyboard.model.LayerState

/** Everything the keyboard view can ask the [UzInputMethodService] to do. */
interface KeyboardActionListener {

    /** Commit literal text (letters, digits, symbols, long-press variants, emoji). */
    fun onText(text: String)

    /** Shift was tapped; the service advances the [uz.yangialifbo.keyboard.model.ShiftState]. */
    fun onShift()

    /** Delete one character backwards. Fired repeatedly while the key is held. */
    fun onBackspace()

    /** Delete the whole word before the caret (swipe left on backspace). */
    fun onDeleteWord()

    /** Commit a space. */
    fun onSpace()

    /** Perform the editor action named by `EditorInfo.imeOptions`, or insert a newline. */
    fun onEnter()

    /** Mount another page of the keyboard. */
    fun onLayer(layer: LayerState)

    /** Switch to the next system input method. */
    fun onGlobe()

    /** Open the system input method picker. */
    fun onGlobeLongPress()

    /** Open the clipboard history panel. */
    fun onClipboard()

    /** Open the emoji panel. */
    fun onEmoji()

    /** The toolbar key a build variant adds was tapped. */
    fun onVariantKey()

    /** A suggestion in the toolbar was tapped: [slot] counts from the left, 0 to 2. */
    fun onSuggestion(slot: Int)

    /** Tablet layouts: the Tab key. */
    fun onTab()

    /** Tablet layouts: the Caps Lock key (shown when a single language is enabled). */
    fun onCapsLock()

    /** Tablet layouts: the language key (shown when several languages are enabled) went to the next language. */
    fun onLanguage()

    /** Tablet layouts: long press on the language key opens the list of languages. */
    fun onLanguageList()

    /** Tablet layouts: hide the keyboard. */
    fun onHideKeyboard()

    /** Move the caret by [delta] characters (space bar swipe). */
    fun onCursorMove(delta: Int)
}
