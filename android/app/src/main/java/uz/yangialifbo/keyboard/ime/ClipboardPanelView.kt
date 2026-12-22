package uz.yangialifbo.keyboard.ime

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.clipboard.ClipEntry

/**
 * The clipboard history, shown in place of the keys at exactly the keyboard's height so
 * nothing below it moves. Tapping a clipping pastes it; a long press pins or deletes it.
 */
class ClipboardPanelView(context: Context) : LinearLayout(context) {

    /** Called with the clipping the user picked. */
    var onPaste: ((String) -> Unit)? = null

    /** Called to pin or unpin a clipping. */
    var onTogglePin: ((ClipEntry) -> Unit)? = null

    /** Called to forget a clipping. */
    var onDelete: ((ClipEntry) -> Unit)? = null

    /** Called when the user closes the panel. */
    var onClose: (() -> Unit)? = null

    private val header = TextView(context)
    private val closeButton = TextView(context)
    private val list = LinearLayout(context).apply { orientation = VERTICAL }
    private val scroll = ScrollView(context).apply { isFillViewport = true }
    private var columns = 1
    private var entries: List<ClipEntry> = emptyList()
    private var theme: KeyboardTheme = KeyboardTheme.resolve(context, uz.yangialifbo.keyboard.settings.ThemeMode.SYSTEM)

    init {
        orientation = VERTICAL
        val bar = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        header.apply {
            text = context.getString(R.string.clipboard_title)
            setTypeface(Typeface.DEFAULT_BOLD)
            textSize = TITLE_SP
        }
        closeButton.apply {
            text = context.getString(R.string.clipboard_close)
            textSize = TITLE_SP
            setPadding(PADDING, PADDING, PADDING, PADDING)
            setOnClickListener { onClose?.invoke() }
        }
        bar.addView(header, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        bar.addView(closeButton, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        bar.setPadding(PADDING, PADDING, PADDING, 0)
        addView(bar, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        scroll.addView(list, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
    }

    /** Applies the keyboard's palette so the panel never looks like a foreign surface. */
    fun applyTheme(theme: KeyboardTheme) {
        this.theme = theme
        setBackgroundColor(theme.background)
        header.setTextColor(theme.text)
        closeButton.setTextColor(theme.accent)
    }

    /** Keeps the panel inside the keyboard's plate; a tablet shows the clippings in two columns. */
    fun setPlate(left: Int, right: Int, screen: uz.yangialifbo.keyboard.model.ScreenClass) {
        setPadding(left, 0, right, 0)
        columns = PanelMetrics.clipboardColumns(screen)
    }

    /** Rebuilds the list; an empty history explains itself rather than showing nothing. */
    fun render(entries: List<ClipEntry>) {
        this.entries = entries
        list.removeAllViews()
        if (entries.isEmpty()) {
            list.addView(emptyLabel())
            return
        }
        if (columns <= 1) {
            for (entry in entries) {
                list.addView(itemView(entry), LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            }
            return
        }
        for (chunk in entries.chunked(columns)) {
            val row = LinearLayout(context).apply { orientation = HORIZONTAL }
            for (entry in chunk) {
                val item = itemView(entry)
                (item.layoutParams as LayoutParams).width = 0
                (item.layoutParams as LayoutParams).weight = 1f
                row.addView(item)
            }
            // The last row may be short: the spare cells keep its entries as wide as the others.
            repeat(columns - chunk.size) { row.addView(android.view.View(context), LayoutParams(0, 0, 1f)) }
            list.addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
    }

    private fun emptyLabel(): TextView = TextView(context).apply {
        text = context.getString(R.string.clipboard_empty)
        setTextColor(theme.hint)
        gravity = Gravity.CENTER
        setPadding(PADDING, PADDING * 3, PADDING, PADDING)
    }

    private fun itemView(entry: ClipEntry): TextView = TextView(context).apply {
        text = entry.text.lineSequence().firstOrNull()?.take(PREVIEW_CHARS).orEmpty()
        maxLines = 2
        setTextColor(theme.text)
        textSize = ITEM_SP
        setPadding(PADDING, PADDING, PADDING, PADDING)
        background = GradientDrawable().apply {
            cornerRadius = CORNER_RADIUS
            setColor(if (entry.pinned) theme.functionalSurface else theme.keySurface)
        }
        val params = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        params.setMargins(PADDING, PADDING / 2, PADDING, PADDING / 2)
        layoutParams = params
        setOnClickListener { onPaste?.invoke(entry.text) }
        setOnLongClickListener {
            showActions(entry)
            true
        }
    }

    /** Long press offers exactly the two things a clipping can need. */
    private fun showActions(entry: ClipEntry) {
        val popup = android.widget.PopupMenu(context, this)
        val pinTitle = if (entry.pinned) R.string.clipboard_unpin else R.string.clipboard_pin
        popup.menu.add(0, ACTION_PIN, 0, pinTitle)
        popup.menu.add(0, ACTION_DELETE, 1, R.string.clipboard_delete)
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                ACTION_PIN -> onTogglePin?.invoke(entry)
                ACTION_DELETE -> onDelete?.invoke(entry)
            }
            true
        }
        popup.show()
    }

    private companion object {
        const val PADDING = 24
        const val CORNER_RADIUS = 16f
        const val TITLE_SP = 15f
        const val ITEM_SP = 15f
        const val PREVIEW_CHARS = 120
        const val ACTION_PIN = 1
        const val ACTION_DELETE = 2
    }
}
