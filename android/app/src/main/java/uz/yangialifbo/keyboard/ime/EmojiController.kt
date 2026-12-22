package uz.yangialifbo.keyboard.ime

import android.content.Context
import android.graphics.Paint
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import androidx.core.graphics.PaintCompat
import uz.yangialifbo.keyboard.BuildConfig
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.model.EmojiData
import uz.yangialifbo.keyboard.model.EmojiQuery
import uz.yangialifbo.keyboard.model.EmojiSearch
import uz.yangialifbo.keyboard.model.EmojiRecents
import uz.yangialifbo.keyboard.model.EmojiSupport
import uz.yangialifbo.keyboard.model.KeyType
import uz.yangialifbo.keyboard.model.SkinChoices

/**
 * Owns the emoji panel: reads the list once in the background, hides what this phone
 * cannot draw, remembers recents and skin tones, and puts the panel over the whole
 * keyboard: its search field takes the toolbar's place. Only a keyboard with no strip
 * above its keys grows, by that one field.
 */
class EmojiController(
    context: Context,
    private val onText: (String) -> Unit,
    private val onBackspace: () -> Unit,
    private val onFeedback: () -> Unit,
    /** The language whose words the search puts first: `uz`, `ru` or `en`. */
    private val searchLanguage: () -> String,
    /** The search opened (true) or closed. */
    private val onSearchChanged: (Boolean) -> Unit,
) {

    private val appContext = context.applicationContext
    private val store = appContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private val recents = EmojiRecents.decode(store.getString(KEY_RECENTS, null))
    private val skins = SkinChoices.decode(store.getString(KEY_SKINS, null))
    private var data: EmojiData? = null
    private var panel: EmojiPanelView? = null
    private var keyboard: KeyboardView? = null
    private var loading = false
    private var searchView: EmojiSearchView? = null
    private var index: EmojiSearch? = null
    private var indexLoading = false
    /** What is typed into the search: in memory only, never stored or logged. */
    private val query = EmojiQuery()
    private var results: List<String> = emptyList()

    /** While true the keys type into the search, not into the editor. */
    var isSearching = false
        private set

    val isOpen: Boolean get() = panel?.visibility == View.VISIBLE

    /** Reads and filters the list on a worker thread, once per process (and cached across them). */
    fun start() {
        if (data != null || loading) return
        loading = true
        Thread({
            val result = runCatching { load() }.getOrNull()
            main.post {
                loading = false
                data = result
                if (panel != null) render()
                if (isSearching) loadIndex()
            }
        }, "emoji-load").start()
    }

    private fun load(): EmojiData {
        val raw = appContext.assets.open(ASSET).bufferedReader().use { EmojiData.parse(it.lineSequence().toList().asSequence()) }
        val key = "${Build.FINGERPRINT.hashCode()}_${raw.flat.size}"
        val cached = if (store.getString(KEY_SUPPORT_FOR, null) == key) EmojiSupport.decode(store.getString(KEY_SUPPORT, null)) else null
        val support = cached ?: run {
            val started = System.nanoTime()
            val paint = Paint()
            val computed = EmojiSupport.compute(raw) { PaintCompat.hasGlyph(paint, it) }
            store.edit().putString(KEY_SUPPORT_FOR, key).putString(KEY_SUPPORT, computed.encode()).apply()
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "glyph check: ${computed.missing.size} hidden, ${computed.noSkins.size} without tones, ${(System.nanoTime() - started) / 1_000_000} ms")
            }
            computed
        }
        return support.filter(raw)
    }

    fun attach(context: Context, keyboardView: KeyboardView): EmojiPanelView {
        keyboard = keyboardView
        val view = EmojiPanelView(context)
        view.visibility = View.GONE
        view.onPick = { text, _ -> pick(text) }
        view.onSearch = {
            onFeedback()
            openSearch()
        }
        view.onBackspace = {
            onBackspace()
            onFeedback()
        }
        view.onAbc = { hide() }
        view.onSkinChosen = { _, _ -> store.edit().putString(KEY_SKINS, skins.encode()).apply() }
        panel = view
        render()
        return view
    }

    /** The search strip for [view]'s root; hidden until the panel's search button. */
    fun attachSearch(context: Context): EmojiSearchView {
        val view = EmojiSearchView(context)
        view.visibility = View.GONE
        view.onClose = {
            onFeedback()
            hide()
        }
        view.onPick = ::pick
        searchView = view
        return view
    }

    fun detach() {
        closeSearch()
        searchView = null
        panel?.dismissPopups()
        panel = null
        keyboard = null
    }

    fun applyTheme(theme: KeyboardTheme) {
        panel?.applyTheme(theme)
        searchView?.applyTheme(theme)
    }

    fun toggle() {
        if (isOpen || isSearching) {
            hide()
            return
        }
        start()
        render()
        val view = keyboard ?: return
        // A phone without a toolbar has no place to give the search field: the keyboard grows by it.
        // A tablet's panel covers all of its (tall) keyboard already.
        val extra = PanelMetrics.emojiExtraHeightPx(
            view.screenClass, view.toolbarHeight, view.resources.displayMetrics.density,
        )
        view.extraHeight = extra
        val height = view.height + extra
        val params = panel?.layoutParams as? FrameLayout.LayoutParams
        if (params != null && height > 0) {
            params.topMargin = 0
            params.height = height
            params.gravity = Gravity.TOP
            panel?.layoutParams = params
        }
        val (left, right) = view.plateInsets
        panel?.setPlate(left, right, view.screenClass)
        panel?.visibility = View.VISIBLE
        panel?.resetScroll()
        view.keysCovered = true
        view.activeKeyType = KeyType.EMOJI_PICKER
    }

    fun hide() {
        closeSearch()
        panel?.dismissPopups()
        panel?.visibility = View.GONE
        keyboard?.keysCovered = false
        keyboard?.extraHeight = 0
        keyboard?.activeKeyType = null
    }

    private fun pick(text: String) {
        onText(text)
        onFeedback()
        recents.use(text)
        store.edit().putString(KEY_RECENTS, recents.encode()).apply()
    }

    // region search

    private fun openSearch() {
        val view = keyboard ?: return
        val strip = searchView ?: return
        hide()
        view.cancelGestures()
        isSearching = true
        onSearchChanged(true)
        val height = view.openSearch(strip.wantedHeight)
        (strip.layoutParams as? FrameLayout.LayoutParams)?.let {
            it.height = height
            it.gravity = Gravity.TOP
            strip.layoutParams = it
        }
        val (left, right) = view.plateInsets
        strip.setPadding(left, 0, right, 0)
        strip.visibility = View.VISIBLE
        loadIndex()
        showResults()
    }

    private fun closeSearch() {
        if (!isSearching) return
        isSearching = false
        query.clear()
        results = emptyList()
        searchView?.visibility = View.GONE
        keyboard?.closeSearch()
        onSearchChanged(false)
    }

    fun type(text: String) {
        query.type(text)
        showResults()
    }

    fun backspace() {
        query.backspace()
        showResults()
    }

    fun clearQuery() {
        query.clear()
        showResults()
    }

    /** Enter types the first match; with nothing typed or found it does nothing. */
    fun pickFirst() {
        if (query.text.isNotBlank()) results.firstOrNull()?.let(::pick)
    }

    /** Reads the search words once, on a worker thread, the first time the search is opened. */
    private fun loadIndex() {
        val shown = data?.flat ?: return
        if (index != null || indexLoading) return
        indexLoading = true
        Thread({
            val result = runCatching {
                appContext.assets.open(SEARCH_ASSET).bufferedReader().use { EmojiSearch.parse(it.readLines().asSequence(), shown) }
            }.getOrNull()
            main.post {
                indexLoading = false
                index = result
                if (isSearching) showResults()
            }
        }, "emoji-search-load").start()
    }

    /** With nothing typed yet the recent emoji are offered. */
    private fun showResults() {
        val search = index
        results = if (query.text.isBlank()) {
            recents.list.toList()
        } else {
            search?.search(query.text, searchLanguage())?.map { emoji ->
                emoji.skins.getOrNull(skins.toneOf(emoji.text)) ?: emoji.text
            }.orEmpty()
        }
        val note = when {
            query.text.isBlank() -> null
            search == null -> R.string.emoji_loading
            results.isEmpty() -> R.string.emoji_search_empty
            else -> null
        }
        searchView?.show(query.text, results, note)
    }

    // endregion

    private fun render() {
        panel?.setContent(data, recents.list, skins)
    }

    private companion object {
        const val TAG = "UzEmoji"
        const val ASSET = "emoji.txt"
        const val SEARCH_ASSET = "emoji_search.txt"
        const val FILE = "emoji_state"
        const val KEY_RECENTS = "recents"
        const val KEY_SKINS = "skins"
        const val KEY_SUPPORT = "support"
        const val KEY_SUPPORT_FOR = "support_for"
    }
}
