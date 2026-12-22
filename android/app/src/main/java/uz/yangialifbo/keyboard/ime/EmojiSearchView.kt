package uz.yangialifbo.keyboard.ime

import android.content.Context
import android.content.res.Configuration
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import uz.yangialifbo.keyboard.R

/**
 * The emoji search strip above the letter keys: a close button, what is being typed and
 * one scrolling row of results. It only shows; [EmojiController] holds the query.
 * In landscape, where height is scarce, everything shares one line.
 */
class EmojiSearchView(context: Context) : LinearLayout(context) {

    var onClose: (() -> Unit)? = null
    var onPick: ((String) -> Unit)? = null

    private val density = resources.displayMetrics.density
    private val oneLine = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    private val closeButton = ImageView(context)
    private val field = EmojiSearchField.create(context)
    private val note = TextView(context)
    private val list = RecyclerView(context)
    private val adapter = ResultsAdapter()
    private var theme: KeyboardTheme = KeyboardTheme.resolve(context, uz.yangialifbo.keyboard.settings.ThemeMode.SYSTEM)

    /** The height the strip asks the keyboard for, in pixels. */
    val wantedHeight: Int = dp(if (oneLine) ONE_LINE_DP else FIELD_DP + RESULTS_DP)

    init {
        orientation = if (oneLine) HORIZONTAL else VERTICAL
        // Touches between the parts must not reach the hidden toolbar keys.
        isClickable = true

        closeButton.apply {
            setImageResource(R.drawable.ic_search_close)
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = context.getString(R.string.emoji_search_close)
            setOnClickListener { onClose?.invoke() }
        }
        val top = LinearLayout(context)
        top.addView(closeButton, LayoutParams(dp(CLOSE_DP), LayoutParams.MATCH_PARENT))
        // As tall as the line it shares with the close button (in landscape that is the whole strip).
        val fieldParams = EmojiSearchField.params(context, LayoutParams(0, 0, 1f), 0, 8)
        fieldParams.height = LayoutParams.MATCH_PARENT
        top.addView(field, fieldParams)

        list.layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
        list.adapter = adapter
        list.itemAnimator = null
        list.overScrollMode = OVER_SCROLL_NEVER
        note.apply {
            gravity = Gravity.CENTER
            textSize = NOTE_SP
        }
        val results = FrameLayout(context)
        results.addView(list, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        results.addView(note, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        if (oneLine) {
            addView(top, LayoutParams(0, LayoutParams.MATCH_PARENT, 2f))
            addView(results, LayoutParams(0, LayoutParams.MATCH_PARENT, 3f))
        } else {
            addView(top, LayoutParams(LayoutParams.MATCH_PARENT, dp(FIELD_DP)))
            addView(results, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        }
        applyTheme(theme)
    }

    fun applyTheme(theme: KeyboardTheme) {
        this.theme = theme
        closeButton.setColorFilter(theme.text)
        note.setTextColor(theme.hint)
        EmojiSearchField.paint(field, theme)
        adapter.notifyDataSetChanged()
    }

    /** [noteRes], when given, is written over the (empty) results. */
    fun show(query: String, results: List<String>, noteRes: Int?) {
        if (query.isEmpty()) {
            field.setTextColor(theme.hint)
            field.text = context.getString(R.string.emoji_search)
        } else {
            field.setTextColor(theme.text)
            // A thin bar for the caret.
            field.text = "${query.lowercase()}|"
        }
        note.visibility = if (noteRes == null) GONE else VISIBLE
        noteRes?.let { note.setText(it) }
        adapter.items = results
        adapter.notifyDataSetChanged()
        list.scrollToPosition(0)
    }

    private fun dp(value: Int): Int = (value * density).toInt()

    private inner class ResultsAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        var items: List<String> = emptyList()

        override fun getItemCount(): Int = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val label = TextView(parent.context).apply {
                layoutParams = ViewGroup.LayoutParams(dp(CELL_DP), ViewGroup.LayoutParams.MATCH_PARENT)
                gravity = Gravity.CENTER
                textSize = EMOJI_SP
                setTextColor(theme.text)
            }
            val holder = object : RecyclerView.ViewHolder(label) {}
            label.setOnClickListener { items.getOrNull(holder.adapterPosition)?.let { onPick?.invoke(it) } }
            return holder
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            (holder.itemView as TextView).text = items[position]
        }
    }

    private companion object {
        const val FIELD_DP = PanelMetrics.EMOJI_FIELD_DP
        const val RESULTS_DP = 46
        const val ONE_LINE_DP = 44
        const val CLOSE_DP = 48
        const val CELL_DP = 46
        const val NOTE_SP = 14f
        const val EMOJI_SP = 26f
    }
}
