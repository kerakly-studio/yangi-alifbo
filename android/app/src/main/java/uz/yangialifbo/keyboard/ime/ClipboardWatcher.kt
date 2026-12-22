package uz.yangialifbo.keyboard.ime

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.InputType
import android.view.inputmethod.EditorInfo
import uz.yangialifbo.keyboard.clipboard.ClipboardStore

/**
 * Watches the system clipboard while the keyboard is on screen and records text
 * clippings into [ClipboardStore].
 *
 * Only plain text is kept, and nothing copied out of a password field ever is — a
 * keyboard that silently archives passwords would be a liability, not a feature.
 */
class ClipboardWatcher(context: Context, private val store: ClipboardStore) {

    private val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    /** The editor currently being typed into, consulted for the password check. */
    var editorInfo: EditorInfo? = null

    private val listener = ClipboardManager.OnPrimaryClipChangedListener { capture() }

    fun start() {
        manager?.addPrimaryClipChangedListener(listener)
    }

    fun stop() {
        manager?.removePrimaryClipChangedListener(listener)
    }

    private fun capture() {
        if (isPasswordField()) return
        val clip = manager?.primaryClip ?: return
        if (clip.itemCount == 0) return
        if (isMarkedSensitive(clip)) return
        val text = clip.getItemAt(0)?.text?.toString() ?: return
        store.add(text)
    }

    /**
     * True when the app that wrote the clip flagged it as sensitive, as password
     * managers and banking apps do. The flag lives in the clip's extras; the key is
     * spelled out because `ClipDescription.EXTRA_IS_SENSITIVE` only exists on API 33+
     * while this app supports API 24.
     */
    private fun isMarkedSensitive(clip: ClipData): Boolean =
        clip.description?.extras?.getBoolean(EXTRA_IS_SENSITIVE, false) == true

    /** True when the focused editor hides what it holds. */
    private fun isPasswordField(): Boolean {
        val type = editorInfo?.inputType ?: return false
        val variation = type and InputType.TYPE_MASK_VARIATION
        val isText = type and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_TEXT
        val isNumber = type and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_NUMBER
        return when {
            isText -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            isNumber -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
    }

    private companion object {
        /** Same value as `ClipDescription.EXTRA_IS_SENSITIVE` (API 33+). */
        const val EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"
    }
}
