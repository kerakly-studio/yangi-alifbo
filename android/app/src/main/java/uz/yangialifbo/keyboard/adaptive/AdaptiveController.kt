package uz.yangialifbo.keyboard.adaptive

import android.content.Context
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import uz.yangialifbo.keyboard.BuildConfig
import uz.yangialifbo.keyboard.clipboard.AsyncFileWriter
import uz.yangialifbo.keyboard.ime.KeyboardView
import uz.yangialifbo.keyboard.model.Languages
import uz.yangialifbo.keyboard.model.LayoutVariant
import uz.yangialifbo.keyboard.settings.KeyboardPrefs
import uz.yangialifbo.keyboard.suggest.UserWords
import java.io.File
import java.util.concurrent.Executors

/**
 * "Aqlli bosish" glue for the input method service (ADAPTIVE_TOUCH_PLAN.md): owns the learned
 * words, follows the word being typed and hands the keyboard view the bias for the key boundaries.
 * The pieces it ties together are pure and tested on their own.
 *
 * The word is tracked when the language is the new Uzbek alphabet, the field is plain text
 * ([LearningPolicy.allowsBias]) and something needs it: "Aqlli bosish", the suggestions or the
 * automatic correction. Learning is further off in fields that ask for it
 * ([LearningPolicy.allowsLearning]). Everything runs on the main thread, except reading the
 * lexicons and writing the files.
 */
class AdaptiveController(
    private val context: Context,
    private val prefs: KeyboardPrefs,
    private val inputConnection: () -> InputConnection?,
) {

    /** Writes the word file off the main thread; its thread is started early, see [ensureLoaded]. */
    private val writer = AsyncFileWriter()

    private val store = WordStore(
        file = File(context.filesDir, FILE_NAME),
        seedProvider = {
            context.assets.open(SEED_ASSET).bufferedReader().use { SeedLexicon.parse(it.readText()) }
        },
        writer = writer::write,
        bigramFile = File(context.filesDir, BIGRAM_FILE_NAME),
    )

    private var learningAllowed = false
    val tracker = WordTracker(
        object : WordTracker.Listener {
            override fun onWord(word: String) {
                if (learningAllowed) store.onWord(word)
            }

            override fun onWordUndone(word: String) {
                if (learningAllowed) store.onWordUndone(word)
            }

            override fun onPair(previous: String, word: String) {
                if (learningAllowed) store.onPair(previous, word)
            }
        },
    )
    private val caret = CaretTracker()
    private val bias = LanguageBias(prefix = { tracker.prefix }, counts = store::childCounts)

    private val stats = if (BuildConfig.DEBUG) AdaptiveStats() else null
    private val debugPrefs = if (BuildConfig.DEBUG) AdaptiveDebugPrefs(context) else null
    private var untilFlush = FLUSH_EVERY

    private var view: KeyboardView? = null
    private var inputType = 0
    private var imeOptions = 0
    private var loading = false

    /** True while the word is tracked in the focused field. */
    private var tracking = false

    /** True while the focused field takes suggestions and the preference asks for them. */
    /** Shortcuts may be replaced in this field: any plain text field, whatever the language or the other switches. */
    var replacerAllowed = false
        private set

    var suggestionsShown = false
        private set

    /** True while a separator may rewrite the word in the focused field. */
    var autoCorrects = false
        private set

    /** The user's own words, for the suggestions. */
    val userWords: UserWords get() = store

    /** The user took the correction of [spelling] back. */
    fun keep(spelling: String) = store.keep(spelling, remember = learningAllowed)

    /** The keyboard itself moved the caret by [delta] characters. */
    fun ownEdit(delta: Int) {
        caret.ownEdit(delta)
        view?.refreshZones()
    }

    init {
        stats?.restore(debugPrefs!!.load())
    }

    fun attach(keyboard: KeyboardView) {
        view = keyboard
        keyboard.touchStats = stats
        refresh()
    }

    /** A new editor got the keyboard (or the same one restarted). */
    fun onStartInput(info: EditorInfo?, restarting: Boolean) {
        inputType = info?.inputType ?: 0
        imeOptions = info?.imeOptions ?: 0
        refresh()
        val start = info?.initialSelStart ?: -1
        caret.reset(start)
        if (tracking && start == (info?.initialSelEnd ?: -1)) resyncFromEditor() else tracker.invalidate()
    }

    /** Preference, language, layout or field changed: decides again what is on. */
    fun refresh() {
        val uzbek = prefs.activeLanguage.id == Languages.UZ_NEW.id
        val plainText = uzbek && LearningPolicy.allowsBias(inputType)
        val suggestable = uzbek && LearningPolicy.allowsSuggestions(inputType)
        replacerAllowed = LearningPolicy.allowsSuggestions(inputType)
        suggestionsShown = suggestable && prefs.suggestionsEnabled
        autoCorrects = suggestable && prefs.autoCorrectActive
        // The bias's seed lexicon is in the new alphabet: on the English arrangement, where `sh`
        // is two letters, it would push the finger away from the `h`.
        val bias = plainText && prefs.adaptiveTouchEnabled && prefs.layoutVariant != LayoutVariant.QWERTY_EN
        tracking = plainText && (prefs.adaptiveTouchEnabled || suggestionsShown || autoCorrects)
        learningAllowed = tracking && LearningPolicy.allowsLearning(inputType, imeOptions)
        if (tracking) ensureLoaded()
        tracker.enabled = tracking
        view?.let {
            it.languageBias = if (bias) this.bias else null
            val zones = BuildConfig.DEBUG && prefs.adaptiveZonesVisible
            if (it.zonesVisible != zones) {
                it.zonesVisible = zones
                it.invalidate()
            }
        }
    }

    /** A preference changed; handles the two "forget" requests the About screen makes. */
    fun onPreferenceChanged(key: String?) {
        when (key) {
            KeyboardPrefs.KEY_ADAPTIVE_CLEAR -> {
                store.clear()
                flushDebug()
            }
            KeyboardPrefs.KEY_ADAPTIVE_RESET_STATS -> {
                stats?.reset()
                store.resetSaveTimes()
                debugPrefs?.resetStats()
            }
        }
        if (key == KeyboardPrefs.KEY_ADAPTIVE_TOUCH || key == KeyboardPrefs.KEY_ADAPTIVE_ZONES ||
            key == KeyboardPrefs.KEY_SUGGESTIONS || key == KeyboardPrefs.KEY_AUTOCORRECT
        ) {
            val wasTracking = tracking
            refresh()
            if (tracking && !wasTracking) resyncFromEditor()
        }
    }

    // region editor events

    fun onText(text: String) {
        stats?.onOtherInput()
        caret.ownEdit(text.length)
        if (!tracking) return
        tracker.onText(text)
        afterChange()
    }

    /** @param period the space and the one before it became `. ` (the net change is still one character). */
    fun onSpace(period: Boolean = false) {
        stats?.onOtherInput()
        caret.ownEdit(1)
        if (!tracking) return
        tracker.onSpace()
        if (period) tracker.endSentence()
        afterChange()
    }

    fun onEnter() {
        stats?.onOtherInput()
        caret.ownEditUnknown()
        if (!tracking) return
        tracker.onSeparator()
        afterChange()
    }

    /** @param oneUnit false when the key may have taken more than one unit (a whole emoji). */
    fun onBackspace(oneUnit: Boolean = true) {
        stats?.onBackspace()
        if (oneUnit) caret.ownEdit(-1) else caret.ownEditUnknown()
        if (!tracking) return
        tracker.onBackspace()
        // Deleted past what the tracker knew: the editor says what is in front of the caret now.
        if (tracker.prefix == null) resyncFromEditor()
        afterChange()
    }

    fun onDeleteWord() {
        stats?.onOtherInput()
        caret.ownEditUnknown()
        if (!tracking) return
        tracker.onDeleteWord()
        if (tracker.prefix == null) resyncFromEditor()
        afterChange()
    }

    /** The caret was moved by the space bar. */
    fun onCursorMoved() {
        stats?.onOtherInput()
        if (tracking) resyncFromEditor()
    }

    /** Text was pasted. */
    fun onPasted() {
        stats?.onOtherInput()
        if (tracking) resyncFromEditor()
    }

    /** Whether the last selection report was a change the keyboard did not make, in any field or language. */
    var changedByOthers = false
        private set

    /** Forgets edits still unreported, before something that must not mistake them (the emoji panel). */
    fun settleCaret() = caret.settle()

    /**
     * The editor reported the selection; anything we did not do ourselves is read from the editor
     * again. True when that happened.
     */
    fun onSelectionUpdate(start: Int, end: Int): Boolean {
        changedByOthers = caret.onUpdate(start, end) == CaretTracker.Update.EXTERNAL
        if (!tracking || !changedByOthers) return false
        if (start == end) resyncFromEditor() else tracker.invalidate()
        afterChange()
        return true
    }

    // endregion

    /** The keyboard goes away for now: write the words. */
    fun onFinishInput() {
        store.endSession()
        store.save()
        flushDebug()
    }

    fun destroy() {
        store.save()
        flushDebug()
        loader.shutdown()
    }

    private fun resyncFromEditor() {
        val ic = inputConnection()
        val before = ic?.getTextBeforeCursor(WordTracker.MAX_TRACKED + 1, 0)
        if (ic == null || before == null) {
            tracker.invalidate()
            return
        }
        val after = ic.getTextAfterCursor(2, 0) ?: ""
        tracker.resync(before, after)
    }

    private fun afterChange() {
        view?.refreshZones()
        if (stats != null && --untilFlush <= 0) flushDebug()
    }

    private val loader = Executors.newSingleThreadExecutor { Thread(it, "adaptive-lexicon") }

    private fun ensureLoaded() {
        if (loading || store.ready) return
        loading = true
        loader.execute {
            // Start the writer's thread now, so the first save on the main thread does not pay for it.
            writer.awaitIdle()
            store.load()
        }
    }

    private fun flushDebug() {
        val debug = debugPrefs ?: return
        untilFlush = FLUSH_EVERY
        debug.save(stats!!.snapshot(), store.wordCount, store.lastSaveMicros, store.maxSaveMicros)
    }

    private companion object {
        const val FILE_NAME = KeyboardFiles.WORDS
        const val BIGRAM_FILE_NAME = KeyboardFiles.PAIRS
        const val SEED_ASSET = "lexicon_uz_new.tsv"
        const val FLUSH_EVERY = 25
    }
}
