package uz.yangialifbo.keyboard.ime

import android.app.Dialog
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.util.Log
import android.view.inputmethod.InputMethodSubtype
import uz.yangialifbo.keyboard.BuildConfig
import android.content.ComponentName
import android.widget.FrameLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import uz.yangialifbo.keyboard.adaptive.AdaptiveController
import uz.yangialifbo.keyboard.model.EmojiSearch
import uz.yangialifbo.keyboard.model.FieldKind
import uz.yangialifbo.keyboard.model.KeyType
import uz.yangialifbo.keyboard.model.LayerState
import uz.yangialifbo.keyboard.model.SymbolLayers
import uz.yangialifbo.keyboard.settings.KeyboardPrefs
import uz.yangialifbo.keyboard.voice.VoiceLanguage
import uz.yangialifbo.keyboard.voice.VoicePrefs
import uz.yangialifbo.keyboard.settings.PrefUpdate
import uz.yangialifbo.keyboard.suggest.LexiconLoader
import uz.yangialifbo.keyboard.suggest.AbbreviationStore
import uz.yangialifbo.keyboard.suggest.SuggestionController
import uz.yangialifbo.keyboard.suggest.SuggestionEngine

/**
 * Entry point of the "Yangi alifbo" input method.
 *
 * Owns the single [KeyboardView], forwards its events to [InputLogic] and keeps both in
 * sync with [KeyboardPrefs]. Everything that touches an `InputConnection` lives in
 * [InputLogic]; everything that paints lives in the view.
 */
class UzInputMethodService :
    InputMethodService(),
    KeyboardActionListener,
    InputLogic.Host,
    SharedPreferences.OnSharedPreferenceChangeListener {

    private lateinit var prefs: KeyboardPrefs
    private lateinit var logic: InputLogic
    private lateinit var adaptive: AdaptiveController
    private val background = KeyboardBackground()
    private var keyboardView: KeyboardView? = null
    private var inputRoot: FrameLayout? = null
    private var languageDialog: Dialog? = null
    private lateinit var clipboard: ClipboardController
    private lateinit var emoji: EmojiController

    /** What was typed on the symbol pages since they were opened; see [SymbolPageMemory]. */
    private val symbolPages = SymbolPageMemory()

    /** What the focused editor expects; URL and e-mail fields get a period key. */
    private var fieldKind = FieldKind.TEXT

    private lateinit var lexicon: LexiconLoader
    private lateinit var suggestions: SuggestionController
    private lateinit var abbreviations: AbbreviationStore

    /** The build variant's tool behind the toolbar's extra key; does nothing in a release build. */
    private val variantTool: VariantTool by lazy {
        VariantTools.create(
            object : VariantHost {
                override val context: Context get() = this@UzInputMethodService
                override val inputConnection: InputConnection? get() = currentInputConnection
                override fun insertPlainText(text: String) {
                    logic.pasteText(text)
                    adaptive.onPasted()
                    suggestions.touched = false
                    suggestions.onOtherInput()
                }
                override fun textChangedByTool() {
                    adaptive.onPasted()
                    suggestions.touched = false
                    suggestions.onOtherInput()
                }
                override fun voiceLanguage(): String? = VoiceLanguage.of(prefs.activeLanguage.id, prefs.layoutVariant)
                override fun setBanner(text: String?) { keyboardView?.banner = text }
                override fun setActive(active: Boolean) {
                    keyboardView?.activeKeyType = if (active) KeyType.VARIANT else null
                }
                override fun setLevel(level: Float?) { keyboardView?.activityLevel = level }
                override fun vibrate() { keyboardView?.vibrateOnce() }
            },
        )
    }

    private val inputMethodManager: InputMethodManager?
        get() = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager

    override fun onCreate() {
        super.onCreate()
        prefs = KeyboardPrefs(this)
        logic = InputLogic(this)
        adaptive = AdaptiveController(this, prefs) { currentInputConnection }
        abbreviations = AbbreviationStore.shared(this)
        lexicon = LexiconLoader(this) { suggestions.refresh() }
        suggestions = SuggestionController(
            tracker = adaptive.tracker,
            engine = SuggestionEngine(lexicon::lexicon, adaptive.userWords) { abbreviations.find(it) },
            logic = logic,
            options = {
                // Reading the asset starts when it is first wanted, never on the main thread.
                if (adaptive.suggestionsShown || adaptive.autoCorrects) lexicon.load()
                SuggestionController.Options(
                    adaptive.suggestionsShown, adaptive.autoCorrects, adaptive.replacerAllowed && abbreviations.size > 0,
                    calculator = adaptive.replacerAllowed,
                )
            },
            ownEdit = adaptive::ownEdit,
            keep = adaptive::keep,
            show = { bar -> keyboardView?.suggestions = bar },
        )
        clipboard = ClipboardController(this) { text ->
            variantTool.onTyping()
            logic.pasteText(text)
            adaptive.onPasted()
            suggestions.touched = false
            suggestions.drop()
            suggestions.onOtherInput()
        }
        clipboard.start()
        emoji = EmojiController(
            this,
            onText = ::typeText,
            onBackspace = { onBackspace() },
            onFeedback = { keyboardView?.performKeyFeedback() },
            searchLanguage = { prefs.activeLanguage.id.takeIf { it in EmojiSearch.LANGUAGES } ?: EmojiSearch.UZ },
            onSearchChanged = ::onEmojiSearch,
        )
        emoji.start()
        prefs.registerListener(this)
    }

    /**
     * Builds the input view inside a root that absorbs the navigation bar inset. Since
     * API 35 an IME window is laid out edge to edge, so without this padding the system
     * IME navigation bar would be drawn on top of the bottom key row.
     */
    override fun onCreateInputView(): View {
        val view = KeyboardView(this)
        view.actionListener = this
        keyboardView = view
        val root = FrameLayout(this)
        root.addView(
            view,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        ViewCompat.setOnApplyWindowInsetsListener(root) { host, insets ->
            val bottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            host.updatePadding(bottom = bottom)
            // The background keeps the full width; only the keys move clear of a notch.
            // A cutout is a real obstruction, so it is avoided in full; the gesture
            // strip is ~30dp a side and would crush the keys, so it only nudges them.
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val gestures = insets.getInsets(WindowInsetsCompat.Type.systemGestures())
            view.edgeInset = view.clampEdgeInset(
                cutout = maxOf(cutout.left, cutout.right).toFloat(),
                gesture = maxOf(gestures.left, gestures.right).toFloat(),
            )
            insets
        }
        root.addView(
            clipboard.attach(this, view),
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        root.addView(
            emoji.attach(this, view),
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        root.addView(
            emoji.attachSearch(this),
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0),
        )
        inputRoot = root
        adaptive.attach(view)
        rebuildKeyboard(view)
        return root
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val view = keyboardView ?: return
        variantTool.onInputFinished()
        clipboard.onEditorChanged(info)
        clipboard.hide()
        emoji.hide()
        fieldKind = FieldKind.of(info?.inputType ?: InputType.TYPE_NULL)
        symbolPages.reset()
        // Opening the keyboard always shows the letters, even if it was closed on a
        // symbol page. A restart of the same editor (the app reset its text while the
        // keyboard stayed open) keeps the page the user is typing on.
        rebuildKeyboard(view, layer = if (restarting) view.layer else LayerState.LETTERS)
        // Our language is the truth: the system's subtype is brought in line with it before it may speak.
        pushSubtype()
        subtypeSyncReady = true
        logic.resetForNewInput()
        adaptive.onStartInput(info, restarting)
        // The settings screen may have changed the shortcuts since the keyboard was last open.
        abbreviations.reloadIfChanged()
        suggestions.touched = false
        suggestions.drop()
        suggestions.onOtherInput()
        view.shiftState = logic.shiftState
        view.enterLabel = logic.enterLabelRes().takeIf { it != 0 }?.let(::getString)
        view.enterAccent = logic.enterIsAccent()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        variantTool.onInputFinished()
        keyboardView?.cancelGestures()
        logic.flushComposition()
        suggestions.closeWord()
        suggestions.drop()
        adaptive.onFinishInput()
        clipboard.hide()
        emoji.hide()
        dismissLanguageDialog()
        super.onFinishInputView(finishingInput)
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int,
    ) {
        super.onUpdateSelection(
            oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd,
        )
        logic.onSelectionChanged(newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        if (newSelStart != newSelEnd) suggestions.drop()
        val wordBefore = suggestions.trackedWord
        val external = adaptive.onSelectionUpdate(newSelStart, newSelEnd)
        // A tap in the editor, or the app changing it, means the emoji are not wanted any more.
        if (adaptive.changedByOthers) closeEmoji()
        // The editor is left alone while the keys type into the emoji search.
        if (emoji.isSearching) return
        logic.refreshAutoCapitalize()
        // A change behind our back ends what could be taken back; either way the editor is read again.
        if (external) suggestions.onExternalChange(wordBefore) else suggestions.refresh()
    }

    /** A tap on the editor, which reports no selection change when it lands on the caret itself. */
    @Deprecated("Deprecated in Java")
    override fun onViewClicked(focusChanged: Boolean) {
        @Suppress("DEPRECATION")
        super.onViewClicked(focusChanged)
        suggestions.drop()
        closeEmoji()
    }

    private fun closeEmoji() {
        if (emoji.isOpen || emoji.isSearching) emoji.hide()
    }

    /** Keeping the editor visible beats the legacy fullscreen extract view. */
    override fun onEvaluateFullscreenMode(): Boolean = false

    /** Rebuild from scratch: row heights and the background crop are size dependent. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        dismissLanguageDialog()
        // The views are rebuilt below: an open emoji search would outlive its strip and keep taking the keys.
        emoji.hide()
        background.recycle()
        setInputView(onCreateInputView())
    }

    override fun onDestroy() {
        variantTool.onDestroy()
        adaptive.destroy()
        lexicon.destroy()
        clipboard.stop()
        clipboard.detach()
        emoji.detach()
        prefs.unregisterListener(this)
        dismissLanguageDialog()
        background.recycle()
        keyboardView = null
        inputRoot = null
        super.onDestroy()
    }

    /** Refreshes only as much of the keyboard as the changed preference affects. */
    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        adaptive.onPreferenceChanged(key)
        suggestions.drop()
        val view = keyboardView ?: return
        // After the rebuild below, when there is one: the bar depends on what that decides.
        view.post { if (!emoji.isSearching) suggestions.onOtherInput() }
        if (key == KeyboardPrefs.KEY_ACTIVE_LANGUAGE || key == KeyboardPrefs.KEY_LAYOUT_VARIANT) variantTool.onTyping()
        if (key == KeyboardPrefs.KEY_ACTIVE_LANGUAGE || key == KeyboardPrefs.KEY_ENABLED_LANGUAGES) pushSubtype()
        when (KeyboardPrefs.updateFor(key)) {
            PrefUpdate.REBUILD -> rebuildKeyboard(view)
            PrefUpdate.APPEARANCE -> applyAppearance(view)
            PrefUpdate.FLAGS -> applyFeedback(view)
        }
    }

    /**
     * Pushes every preference into the view: feedback, then sizes and rows, then paint.
     * [layer] is the page to mount; a preference change keeps the current one.
     */
    private fun rebuildKeyboard(view: KeyboardView, layer: LayerState = view.layer) {
        applyFeedback(view)
        applyLayout(view, layer)
        applyAppearance(view)
    }

    /** Haptics, key sound and double-space period, read on every press. */
    private fun applyFeedback(view: KeyboardView) {
        view.hapticsEnabled = prefs.hapticsEnabled
        view.soundEnabled = prefs.soundEnabled
        logic.doubleSpacePeriodEnabled = true // always on, no setting
    }

    /** Sizes first, then the rows, then the flags that depend on the active language. */
    private fun applyLayout(view: KeyboardView, layer: LayerState) {
        val language = prefs.activeLanguage
        view.applyHeight(prefs.keyboardHeight)
        view.setLayer(
            target = layer,
            language = language,
            variant = prefs.layoutVariant,
            numberRow = prefs.numberRowEnabled,
            fieldKind = fieldKind,
            multiLanguage = prefs.enabledLanguages.size > 1,
            showGlobe = offersSystemSwitch(),
            suggestionsEnabled = prefs.suggestionsEnabled,
            micKey = VoicePrefs.micKeyAvailable(this) && VoiceLanguage.of(language.id, prefs.layoutVariant) != null,
        )
        logic.composesHangul = language.usesHangul
        logic.isRtl = language.isRtl
        adaptive.refresh()
    }

    /** Palette, background and key paint; the photo is decoded here, so it is not free. */
    private fun applyAppearance(view: KeyboardView) {
        val theme = AppearanceResolver.resolve(this, prefs, background)
        view.applyAppearance(theme)
        clipboard.applyTheme(theme)
        emoji.applyTheme(theme)
        // The root paints the background so it also fills the navigation bar inset.
        inputRoot?.background = KeyboardBackgroundDrawable(background)
        inputRoot?.invalidate()
    }

    // region KeyboardActionListener

    override fun onText(text: String) {
        variantTool.onTyping()
        if (!emoji.isSearching) {
            typeText(text)
            return
        }
        emoji.type(text)
        logic.dropShift()
        val layer = keyboardView?.layer ?: LayerState.LETTERS
        if (layer != LayerState.LETTERS && SymbolLayers.returnsToLetters(text)) onLayer(LayerState.LETTERS)
    }

    /** [text] goes into the editor, whether or not the emoji search is open. */
    private fun typeText(text: String) {
        val layer = keyboardView?.layer ?: LayerState.LETTERS
        symbolPages.onTextTyped(layer)
        val type = {
            logic.commitText(text)
            adaptive.onText(text)
        }
        if (SuggestionController.isSeparator(text)) {
            suggestions.onSeparator(text, type)
        } else {
            suggestions.onKey(text, type)
            suggestions.touched = true
            suggestions.onOtherInput()
        }
        // The iPhone habit: an apostrophe on a symbol page types and goes back to the letters.
        if (layer != LayerState.LETTERS && SymbolLayers.returnsToLetters(text)) onLayer(LayerState.LETTERS)
    }

    override fun onShift() {
        logic.onShiftPressed()
        if (!emoji.isSearching) suggestions.refresh()
    }

    override fun onSuggestion(slot: Int) {
        variantTool.onTyping()
        if (emoji.isSearching) return
        suggestions.pick(slot)
    }

    override fun onTab() {
        variantTool.onTyping()
        if (emoji.isSearching) return
        suggestions.drop()
        sendDownUpKeyEvents(KeyEvent.KEYCODE_TAB)
    }

    override fun onCapsLock() {
        logic.onCapsLockPressed()
        if (!emoji.isSearching) suggestions.refresh()
    }

    /** The tablet's language key: the next enabled language. */
    override fun onLanguage() {
        variantTool.onTyping()
        LanguageSwitcher.next(prefs.enabledLanguages, prefs.activeLanguage)?.let { prefs.activeLanguage = it }
    }

    override fun onHideKeyboard() {
        requestHideSelf(0)
    }

    override fun onBackspace() {
        // While a tool listens, backspace only stops it and settles its text; it deletes nothing.
        if (variantTool.onBackspace()) return
        if (emoji.isSearching) {
            emoji.backspace()
            return
        }
        // Right after an automatic correction, backspace brings the typed word back instead.
        if (suggestions.revertOnBackspace()) return
        // Inside a word being typed the new letters are spelled again (`ş` goes back to `s`).
        if (suggestions.onBackspace()) {
            suggestions.touched = true
            return
        }
        logic.deleteBackward()
        // The panel's backspace takes whole emoji, so where the caret lands is not counted.
        adaptive.onBackspace(oneUnit = !emoji.isOpen)
        suggestions.touched = true
        suggestions.onOtherInput()
    }

    override fun onDeleteWord() {
        if (variantTool.onBackspace()) return
        if (emoji.isSearching) {
            emoji.clearQuery()
            return
        }
        logic.deleteWord()
        adaptive.onDeleteWord()
        suggestions.touched = false
        suggestions.drop()
        suggestions.onOtherInput()
    }

    /** On a symbol page a space after a typed symbol also brings the letters back. */
    override fun onSpace() {
        variantTool.onTyping()
        if (emoji.isSearching) {
            emoji.type(" ")
            return
        }
        val view = keyboardView
        val backToLetters = view != null && symbolPages.returnsToLettersAfterSpace(view.layer)
        suggestions.onSeparator(" ") { adaptive.onSpace(period = logic.commitSpace()) }
        if (backToLetters) onLayer(LayerState.LETTERS)
    }

    /** On a symbol page Enter after a typed symbol brings the letters back, like the space bar. */
    override fun onEnter() {
        variantTool.onTyping()
        if (emoji.isSearching) {
            emoji.pickFirst()
            return
        }
        val view = keyboardView
        val backToLetters = view != null && symbolPages.returnsToLettersAfterSpace(view.layer)
        // Before the key: a Send or Go action takes the replaced text with it.
        suggestions.closeWord()
        logic.performEnter()
        adaptive.onEnter()
        suggestions.touched = false
        suggestions.onOtherInput()
        if (backToLetters) onLayer(LayerState.LETTERS)
    }

    override fun onLayer(layer: LayerState) {
        variantTool.onTyping()
        val view = keyboardView ?: return
        symbolPages.onLayerChanged(view.layer, layer)
        view.setLayer(layer)
    }

    /** Rotates through the enabled languages; hands over to the next IME when alone. */
    override fun onGlobe() {
        variantTool.onTyping()
        // With a language key on the layout (a tablet with several languages) the globe is only the system one.
        if (keyboardView?.hasLanguageKey == true) {
            switchToNextKeyboard()
            return
        }
        val next = LanguageSwitcher.next(prefs.enabledLanguages, prefs.activeLanguage)
        if (next != null) {
            prefs.activeLanguage = next
            return
        }
        switchToNextKeyboard()
    }

    /** Long press opens the language list, with the system picker as its last row. */
    override fun onGlobeLongPress() {
        // The language key has its own list; the globe next to it offers the system's.
        if (keyboardView?.hasLanguageKey == true) {
            inputMethodManager?.showInputMethodPicker()
        } else {
            onLanguageList()
        }
    }

    /** The language list: the enabled languages, with the system picker as its last row. */
    override fun onLanguageList() {
        variantTool.onTyping()
        val view = keyboardView ?: return
        dismissLanguageDialog()
        languageDialog = LanguagePickerDialog.show(
            context = this,
            anchor = view,
            enabled = prefs.enabledLanguages,
            active = prefs.activeLanguage,
            onLanguage = { language -> prefs.activeLanguage = language },
            onSystemPicker = { inputMethodManager?.showInputMethodPicker() },
        )
    }

    override fun onCursorMove(delta: Int) {
        variantTool.onTyping()
        if (emoji.isSearching) return
        logic.moveCursor(delta)
        adaptive.onCursorMoved()
        suggestions.touched = false
        suggestions.drop()
        suggestions.onOtherInput()
    }

    override fun onVariantKey() {
        keyboardView?.cancelGestures()
        variantTool.onKey()
    }

    /** The clipboard key swaps the keys for the history, at the very same height. */
    override fun onClipboard() {
        variantTool.onTyping()
        keyboardView?.cancelGestures()
        emoji.hide()
        clipboard.toggle()
    }

    /** The emoji key does the same with the emoji panel. */
    override fun onEmoji() {
        variantTool.onTyping()
        keyboardView?.cancelGestures()
        clipboard.hide()
        adaptive.settleCaret()
        suggestions.drop()
        emoji.toggle()
    }

    // endregion

    /** The keys change hands between the editor and the emoji search. */
    private fun onEmojiSearch(searching: Boolean) {
        val view = keyboardView ?: return
        if (searching) {
            logic.flushComposition()
            logic.dropShift()
            view.enterLabel = null
            view.enterAccent = false
        } else {
            logic.refreshAutoCapitalize()
            view.enterLabel = logic.enterLabelRes().takeIf { it != 0 }?.let(::getString)
            view.enterAccent = logic.enterIsAccent()
            suggestions.onOtherInput()
        }
        view.shiftState = logic.shiftState
    }

    /**
     * Whether a tablet layout shows its globe (the system keyboard switch). From Android 9 the system tells whether
     * there is another keyboard to go to; before that the globe stays. A phone layout always keeps its globe.
     */
    private fun offersSystemSwitch(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.P || shouldOfferSwitchingToNextInputMethod()

    // region System subtype

    /** The subtype value we last asked the system for; its echo is not a change by the user. */
    private var expectedExtra: String? = null

    /** The system may speak only after our own language was pushed once, so a stale subtype never wins. */
    private var subtypeSyncReady = false

    /** The system's language switcher chose a subtype: follow it when it is one of the Uzbek languages. */
    override fun onCurrentInputMethodSubtypeChanged(newSubtype: InputMethodSubtype?) {
        super.onCurrentInputMethodSubtypeChanged(newSubtype)
        val extra = newSubtype?.extraValue
        if (extra != null && extra == expectedExtra) {
            expectedExtra = null
            return
        }
        if (!subtypeSyncReady) return
        val enabled = prefs.enabledLanguages
        val id = SubtypeSync.adopt(extra, prefs.activeLanguage.id, enabled.map { it.id }) ?: return
        enabled.firstOrNull { it.id == id }?.let { prefs.activeLanguage = it }
    }

    /** Moves the system's subtype to the one that mirrors our language, when there is one and it differs. */
    private fun pushSubtype() {
        val manager = inputMethodManager ?: return
        val currentExtra = manager.currentInputMethodSubtype?.extraValue
        val wanted = SubtypeSync.push(prefs.activeLanguage.id, currentExtra)
        if (BuildConfig.DEBUG) Log.d("UzSubtype", "push active=${prefs.activeLanguage.id} current=$currentExtra wanted=$wanted")
        if (wanted == null) return
        val id = ComponentName(this, UzInputMethodService::class.java).flattenToShortString()
        val info = manager.enabledInputMethodList.firstOrNull { it.id == id } ?: return
        // The subtypes the user enabled first; any declared one works when they did not (only the system's own
        // switcher cycles the enabled ones, the switch we ask for does not need it).
        val subtype = manager.getEnabledInputMethodSubtypeList(info, true).firstOrNull { it.extraValue == wanted }
            ?: (0 until info.subtypeCount).map { info.getSubtypeAt(it) }.firstOrNull { it.extraValue == wanted }
            ?: return
        expectedExtra = wanted
        if (BuildConfig.DEBUG) Log.d("UzSubtype", "switch to $wanted")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            switchInputMethod(id, subtype)
        } else {
            val token = window?.window?.attributes?.token ?: run { expectedExtra = null; return }
            @Suppress("DEPRECATION")
            manager.setInputMethodAndSubtype(token, id, subtype)
        }
    }

    // endregion

    private fun switchToNextKeyboard() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            switchToNextInputMethod(false)
            return
        }
        val token = window?.window?.attributes?.token
        @Suppress("DEPRECATION")
        val switched = token != null && inputMethodManager?.switchToNextInputMethod(token, false) == true
        if (!switched) inputMethodManager?.showInputMethodPicker()
    }

    private fun dismissLanguageDialog() {
        languageDialog?.takeIf { it.isShowing }?.dismiss()
        languageDialog = null
    }

    // region InputLogic.Host

    override val inputConnection: InputConnection?
        get() = currentInputConnection

    override val editorInfo: EditorInfo?
        get() = currentInputEditorInfo

    override fun onInputStateChanged() {
        keyboardView?.upperSymbols = logic.upperSymbols
        keyboardView?.shiftState = logic.shiftState
    }

    override fun sendKey(keyCode: Int) = sendDownUpKeyEvents(keyCode)

    // endregion
}
