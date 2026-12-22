package uz.yangialifbo.keyboard.ime

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import uz.yangialifbo.keyboard.model.KeyType
import android.view.inputmethod.EditorInfo
import uz.yangialifbo.keyboard.clipboard.ClipboardStore
import java.io.File

/**
 * Owns the clipboard history: the watcher that records clippings, the store that keeps
 * them and the panel that shows them.
 *
 * The panel replaces the keys, not the toolbar: it is pinned under the toolbar and
 * fills the rest of the keyboard's height, so opening it never resizes the window and
 * the toolbar (with the clipboard key shown as pressed) stays usable above it.
 */
class ClipboardController(context: Context, private val onPaste: (String) -> Unit) {

    private val store = ClipboardStore.shared(File(context.filesDir, ClipboardStore.FILE_NAME))
    private val watcher = ClipboardWatcher(context, store)
    private var panel: ClipboardPanelView? = null
    private var keyboard: KeyboardView? = null

    /** True while the history is covering the keys. */
    val isOpen: Boolean get() = panel?.visibility == View.VISIBLE

    fun start() = watcher.start()

    fun stop() = watcher.stop()

    /** The editor in focus, so clippings from password fields are never recorded. */
    fun onEditorChanged(info: EditorInfo?) {
        watcher.editorInfo = info
    }

    /** Builds the panel and keeps a handle on the keys it will cover. */
    fun attach(context: Context, keyboardView: KeyboardView): ClipboardPanelView {
        keyboard = keyboardView
        val view = ClipboardPanelView(context)
        view.visibility = View.GONE
        view.onClose = { hide() }
        view.onPaste = { text ->
            onPaste(text)
            hide()
        }
        view.onTogglePin = { entry ->
            store.setPinned(entry.text, !entry.pinned)
            refresh()
        }
        view.onDelete = { entry ->
            store.remove(entry.text)
            refresh()
        }
        panel = view
        return view
    }

    fun detach() {
        panel = null
        keyboard = null
    }

    fun applyTheme(theme: KeyboardTheme) {
        panel?.applyTheme(theme)
    }

    /**
     * Opens the history, or closes it when it is already open.
     *
     * The panel's top margin and height are pinned in pixels (the toolbar's height and
     * the keyboard's height below it) before it is shown, rather than trusted to a
     * `MATCH_PARENT` resolved by the host `FrameLayout`'s two-pass measurement. That
     * keeps the panel exactly as tall as the keys it replaces, with no dependency on
     * measurement timing.
     */
    fun toggle() {
        if (isOpen) {
            hide()
            return
        }
        refresh()
        val view = keyboard ?: return
        val top = view.toolbarHeight
        val height = view.height - top
        val params = panel?.layoutParams as? FrameLayout.LayoutParams
        if (params != null && height > 0) {
            params.topMargin = top
            params.height = height
            params.gravity = Gravity.TOP
            panel?.layoutParams = params
        }
        val (left, right) = view.plateInsets
        panel?.setPlate(left, right, view.screenClass)
        refresh()
        panel?.visibility = View.VISIBLE
        view.keysCovered = true
        view.activeKeyType = KeyType.CLIPBOARD
    }

    fun hide() {
        panel?.visibility = View.GONE
        keyboard?.keysCovered = false
        keyboard?.activeKeyType = null
    }

    /** Wipes the history — the privacy escape hatch offered in the host app. */
    fun clearAll() {
        store.clear()
        refresh()
    }

    private fun refresh() {
        panel?.render(store.entries())
    }
}
