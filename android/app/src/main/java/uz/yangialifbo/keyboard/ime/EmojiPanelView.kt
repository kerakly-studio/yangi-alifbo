package uz.yangialifbo.keyboard.ime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.model.Emoji
import uz.yangialifbo.keyboard.model.EmojiCategory
import uz.yangialifbo.keyboard.model.EmojiData
import uz.yangialifbo.keyboard.model.SkinChoices
import kotlin.math.abs

/**
 * The emoji panel, shown in place of the whole keyboard: the search field on top, a
 * scrolling grid of every emoji by category and, along the bottom, `ABC`, one button per
 * category and backspace. Only the cells on screen exist (a [RecyclerView]); tapping types the
 * emoji and leaves the panel open.
 */
class EmojiPanelView(context: Context) : LinearLayout(context) {

    /** An emoji was picked: the text to type and the plain emoji it stands for. */
    var onPick: ((text: String, base: String) -> Unit)? = null
    var onBackspace: (() -> Unit)? = null
    var onAbc: (() -> Unit)? = null
    var onSearch: (() -> Unit)? = null

    /** Called when a skin tone was chosen, so the choice can be saved. */
    var onSkinChosen: ((base: String, tone: Int) -> Unit)? = null

    private val density = resources.displayMetrics.density
    private val handler = Handler(Looper.getMainLooper())
    private val skinPopup = EmojiSkinPopup(context)
    private val adapter = GridAdapter()
    private val layoutManager = GridLayoutManager(context, DEFAULT_COLUMNS)
    private val grid = RecyclerView(context)
    private val bar = LinearLayout(context)
    private val categoryButtons = LinkedHashMap<EmojiCategory, TextView>()
    private val abcButton = TextView(context)
    private val backspaceButton = ImageView(context)
    private val searchField = EmojiSearchField.create(context)
    private var theme: KeyboardTheme = KeyboardTheme.resolve(context, uz.yangialifbo.keyboard.settings.ThemeMode.SYSTEM)
    private var skins = SkinChoices()
    private var activeCategory: EmojiCategory? = null

    init {
        orientation = VERTICAL
        // The toolbar lies under the panel: no touch may reach it.
        isClickable = true
        searchField.text = context.getString(R.string.emoji_search)
        searchField.setOnClickListener { onSearch?.invoke() }
        addView(searchField, EmojiSearchField.params(context, LayoutParams(LayoutParams.MATCH_PARENT, 0), 8, 8))
        layoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int): Int = if (adapter.isFullRow(position)) layoutManager.spanCount else 1
        }
        grid.layoutManager = layoutManager
        grid.adapter = adapter
        grid.setHasFixedSize(true)
        grid.itemAnimator = null
        grid.overScrollMode = OVER_SCROLL_NEVER
        grid.setItemViewCacheSize(8)
        grid.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                if (dy != 0) skinPopup.dismiss()
                updateActiveCategory()
            }
        })
        addView(grid, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))

        bar.orientation = HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        abcButton.apply {
            text = context.getString(R.string.emoji_abc)
            setTypeface(Typeface.DEFAULT_BOLD)
            textSize = ABC_SP
            gravity = Gravity.CENTER
            setOnClickListener { onAbc?.invoke() }
        }
        bar.addView(abcButton, LayoutParams(0, LayoutParams.MATCH_PARENT, ABC_WEIGHT))
        for (category in EmojiCategory.entries) {
            val button = TextView(context).apply {
                text = categoryGlyph(category)
                textSize = CATEGORY_SP
                gravity = Gravity.CENTER
                contentDescription = context.getString(categoryTitle(category))
                setOnClickListener { jumpTo(category) }
            }
            categoryButtons[category] = button
            bar.addView(button, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        }
        backspaceButton.apply {
            setImageResource(R.drawable.ic_key_backspace)
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = context.getString(R.string.emoji_backspace)
            setOnTouchListener(::onBackspaceTouch)
        }
        bar.addView(backspaceButton, LayoutParams(0, LayoutParams.MATCH_PARENT, ABC_WEIGHT))
        addView(bar, LayoutParams(LayoutParams.MATCH_PARENT, (BAR_DP * density).toInt()))
        skinPopup.onTap = { index -> chooseSkin(index) }
    }

    fun applyTheme(theme: KeyboardTheme) {
        this.theme = theme
        setBackgroundColor(theme.background)
        abcButton.setTextColor(theme.text)
        backspaceButton.setColorFilter(theme.text)
        EmojiSearchField.paint(searchField, theme)
        searchField.setTextColor(theme.hint)
        skinPopup.applyTheme(theme)
        adapter.notifyDataSetChanged()
        paintCategoryButtons()
    }

    /** Replaces what the grid shows. Cheap to call: only the visible cells are bound. */
    fun setContent(data: EmojiData?, recents: List<String>, skins: SkinChoices) {
        this.skins = skins
        adapter.setContent(data, recents)
        for ((category, button) in categoryButtons) {
            button.visibility = if (category == EmojiCategory.RECENTS || data?.categories?.containsKey(category) == true) VISIBLE else GONE
        }
        activeCategory = null
        updateActiveCategory()
    }

    /** Scrolls back to the top (the panel is opened at its first category). */
    fun resetScroll() {
        skinPopup.dismiss()
        // With nothing used yet the empty "recent" section is skipped: open on the faces.
        val start = if (adapter.hasRecents) 0 else adapter.positionOf(EmojiCategory.FACES).coerceAtLeast(0)
        layoutManager.scrollToPositionWithOffset(start, 0)
        activeCategory = null
        updateActiveCategory()
    }

    fun dismissPopups() = skinPopup.dismiss()

    private var screen = uz.yangialifbo.keyboard.model.ScreenClass.PHONE

    /**
     * Keeps the panel inside the keyboard's plate and sizes the cells for the screen. Called every time
     * the panel opens; a phone passes zero insets and [ScreenClass.PHONE], which changes nothing.
     */
    fun setPlate(left: Int, right: Int, screen: uz.yangialifbo.keyboard.model.ScreenClass) {
        this.screen = screen
        setPadding(left, 0, right, 0)
        updateColumns(width)
        adapter.notifyDataSetChanged()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateColumns(w)
    }

    private fun updateColumns(w: Int) {
        val cell = PanelMetrics.emojiCellDp(screen) * density
        val columns = PanelMetrics.emojiColumns(w - paddingLeft - paddingRight, cell, MIN_COLUMNS)
        if (columns != layoutManager.spanCount) layoutManager.spanCount = columns
    }

    private fun jumpTo(category: EmojiCategory) {
        val position = adapter.positionOf(category)
        if (position < 0) return
        skinPopup.dismiss()
        layoutManager.scrollToPositionWithOffset(position, 0)
        activeCategory = category
        paintCategoryButtons()
    }

    private fun updateActiveCategory() {
        val first = layoutManager.findFirstVisibleItemPosition().coerceAtLeast(0)
        val category = adapter.categoryAt(first)
        if (category != activeCategory) {
            activeCategory = category
            paintCategoryButtons()
        }
    }

    private fun paintCategoryButtons() {
        for ((category, button) in categoryButtons) {
            button.background = if (category == activeCategory) {
                GradientDrawable().apply {
                    cornerRadius = 10 * density
                    setColor(theme.functionalSurface)
                }
            } else {
                null
            }
            button.alpha = if (category == activeCategory) 1f else INACTIVE_ALPHA
        }
    }

    // region backspace

    private var repeating = false
    private val repeatTask = object : Runnable {
        override fun run() {
            if (!repeating) return
            onBackspace?.invoke()
            handler.postDelayed(this, REPEAT_INTERVAL_MS)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun onBackspaceTouch(view: View, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                skinPopup.dismiss()
                view.isPressed = true
                onBackspace?.invoke()
                repeating = true
                handler.postDelayed(repeatTask, REPEAT_DELAY_MS)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                view.isPressed = false
                repeating = false
                handler.removeCallbacks(repeatTask)
            }
        }
        return true
    }

    // endregion

    // region skin tones

    private var skinTarget: Emoji? = null

    private fun openSkins(anchor: View, emoji: Emoji) {
        skinTarget = emoji
        skinPopup.show(anchor, listOf(emoji.text) + emoji.skins, skins.toneOf(emoji.text) + 1)
    }

    private fun chooseSkin(index: Int) {
        val emoji = skinTarget ?: return
        skinPopup.dismiss()
        val tone = index - 1
        skins.choose(emoji.text, tone)
        onSkinChosen?.invoke(emoji.text, tone)
        adapter.notifyDataSetChanged()
        val text = if (tone >= 0) emoji.skins[tone] else emoji.text
        onPick?.invoke(text, emoji.text)
    }

    // endregion

    private fun categoryGlyph(category: EmojiCategory): String = when (category) {
        EmojiCategory.RECENTS -> "🕒"
        EmojiCategory.FACES -> "😀"
        EmojiCategory.PEOPLE -> "👋"
        EmojiCategory.ANIMALS -> "🐻"
        EmojiCategory.FOOD -> "🍔"
        EmojiCategory.TRAVEL -> "🚗"
        EmojiCategory.ACTIVITIES -> "⚽"
        EmojiCategory.OBJECTS -> "💡"
        EmojiCategory.SYMBOLS -> "❤️"
        EmojiCategory.FLAGS -> "🏁"
    }

    private fun categoryTitle(category: EmojiCategory): Int = when (category) {
        EmojiCategory.RECENTS -> R.string.emoji_cat_recents
        EmojiCategory.FACES -> R.string.emoji_cat_faces
        EmojiCategory.PEOPLE -> R.string.emoji_cat_people
        EmojiCategory.ANIMALS -> R.string.emoji_cat_animals
        EmojiCategory.FOOD -> R.string.emoji_cat_food
        EmojiCategory.TRAVEL -> R.string.emoji_cat_travel
        EmojiCategory.ACTIVITIES -> R.string.emoji_cat_activities
        EmojiCategory.OBJECTS -> R.string.emoji_cat_objects
        EmojiCategory.SYMBOLS -> R.string.emoji_cat_symbols
        EmojiCategory.FLAGS -> R.string.emoji_cat_flags
    }

    // region grid

    /** One row of the grid: a section title, a note for an empty section, or an emoji. */
    private class Item(val category: EmojiCategory, val emoji: Emoji?, val kind: Int)

    private inner class GridAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        private var items: List<Item> = emptyList()
        private val starts = HashMap<EmojiCategory, Int>()

        fun setContent(data: EmojiData?, recents: List<String>) {
            val list = ArrayList<Item>()
            starts.clear()
            starts[EmojiCategory.RECENTS] = 0
            list.add(Item(EmojiCategory.RECENTS, null, HEADER))
            if (recents.isEmpty()) list.add(Item(EmojiCategory.RECENTS, null, NOTE))
            for (text in recents) list.add(Item(EmojiCategory.RECENTS, Emoji(text, 0f), CELL_RECENT))
            if (data == null) {
                list.add(Item(EmojiCategory.RECENTS, null, NOTE_LOADING))
            } else {
                for ((category, emojis) in data.categories) {
                    starts[category] = list.size
                    list.add(Item(category, null, HEADER))
                    for (emoji in emojis) list.add(Item(category, emoji, CELL))
                }
            }
            items = list
            notifyDataSetChanged()
        }

        val hasRecents: Boolean get() = items.any { it.kind == CELL_RECENT }

        fun positionOf(category: EmojiCategory): Int = starts[category] ?: -1

        fun categoryAt(position: Int): EmojiCategory? = items.getOrNull(position)?.category

        fun isFullRow(position: Int): Boolean = items.getOrNull(position)?.kind.let { it != CELL && it != CELL_RECENT }

        override fun getItemCount(): Int = items.size

        override fun getItemViewType(position: Int): Int = items[position].kind

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val text = TextView(parent.context)
            return when (viewType) {
                HEADER, NOTE, NOTE_LOADING -> {
                    text.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (HEADER_DP * density).toInt())
                    text.gravity = Gravity.CENTER_VERTICAL
                    text.setPadding((10 * density).toInt(), 0, 0, 0)
                    text.textSize = HEADER_SP
                    object : RecyclerView.ViewHolder(text) {}
                }
                else -> CellHolder(text)
            }
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val item = items[position]
            when (item.kind) {
                HEADER -> (holder.itemView as TextView).apply {
                    text = context.getString(categoryTitle(item.category))
                    setTextColor(theme.hint)
                    setTypeface(Typeface.DEFAULT_BOLD)
                }
                NOTE, NOTE_LOADING -> (holder.itemView as TextView).apply {
                    text = context.getString(if (item.kind == NOTE) R.string.emoji_recents_empty else R.string.emoji_loading)
                    setTextColor(theme.hint)
                    setTypeface(Typeface.DEFAULT)
                }
                else -> (holder as CellHolder).bind(item)
            }
        }
    }

    private inner class CellHolder(private val label: TextView) : RecyclerView.ViewHolder(label) {
        private var item: Item? = null
        private var downX = 0f
        private var downY = 0f
        private var longPressed = false
        private var slid = false
        private var cancelled = false
        private var appliedSize = 0f
        private val slop = (SLOP_DP * density)
        private val longPress = Runnable {
            val emoji = item?.emoji ?: return@Runnable
            if (emoji.skins.isEmpty()) return@Runnable
            longPressed = true
            label.parent?.requestDisallowInterceptTouchEvent(true)
            openSkins(label, emoji)
        }

        init {
            label.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (PanelMetrics.emojiCellHeightDp(uz.yangialifbo.keyboard.model.ScreenClass.PHONE) * density).toInt())
            label.gravity = Gravity.CENTER
            label.textSize = PanelMetrics.emojiSizeSp(uz.yangialifbo.keyboard.model.ScreenClass.PHONE)
            label.setOnTouchListener(::onTouch)
        }

        fun bind(item: Item) {
            this.item = item
            val emoji = item.emoji ?: return
            val height = (PanelMetrics.emojiCellHeightDp(screen) * density).toInt()
            if (label.layoutParams.height != height) label.layoutParams.height = height
            val size = PanelMetrics.emojiSizeSp(screen)
            if (appliedSize != size) {
                appliedSize = size
                label.textSize = size
            }
            val tone = if (item.kind == CELL) skins.toneOf(emoji.text) else -1
            label.text = if (tone in emoji.skins.indices) emoji.skins[tone] else emoji.text
        }

        @SuppressLint("ClickableViewAccessibility")
        private fun onTouch(view: View, event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    skinPopup.dismiss()
                    downX = event.rawX
                    downY = event.rawY
                    longPressed = false
                    slid = false
                    cancelled = false
                    view.isPressed = true
                    handler.postDelayed(longPress, LONG_PRESS_MS)
                }
                MotionEvent.ACTION_MOVE -> {
                    if (longPressed) {
                        if (abs(event.rawX - downX) > slop) slid = true
                        if (slid) skinPopup.track(event.rawX)
                    } else if (abs(event.rawX - downX) > slop || abs(event.rawY - downY) > slop) {
                        cancelled = true
                        view.isPressed = false
                        handler.removeCallbacks(longPress)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    handler.removeCallbacks(longPress)
                    view.isPressed = false
                    val emoji = item?.emoji
                    if (longPressed) {
                        if (slid) chooseSkin(skinPopup.current)
                        // A finger that never slid leaves the row open for a tap.
                    } else if (!cancelled && emoji != null) {
                        val tone = if (item?.kind == CELL) skins.toneOf(emoji.text) else -1
                        val text = if (tone in emoji.skins.indices) emoji.skins[tone] else emoji.text
                        onPick?.invoke(text, emoji.text)
                    }
                }
                MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPress)
                    view.isPressed = false
                    if (longPressed && !slid) Unit else skinPopup.dismiss()
                }
            }
            return true
        }
    }

    // endregion

    private companion object {
        const val DEFAULT_COLUMNS = 8
        const val MIN_COLUMNS = 6
        const val HEADER_DP = 30
        const val BAR_DP = 44
        const val HEADER_SP = 13f
        const val CATEGORY_SP = 17f
        const val ABC_SP = 15f
        const val ABC_WEIGHT = 1.5f
        const val INACTIVE_ALPHA = 0.55f
        const val SLOP_DP = 8
        const val LONG_PRESS_MS = 350L
        const val REPEAT_DELAY_MS = 450L
        const val REPEAT_INTERVAL_MS = 50L

        const val HEADER = 0
        const val CELL = 1
        const val CELL_RECENT = 2
        const val NOTE = 3
        const val NOTE_LOADING = 4
    }
}
