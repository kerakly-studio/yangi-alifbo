package uz.yangialifbo.keyboard.ime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.media.AudioManager
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import uz.yangialifbo.keyboard.BuildConfig
import uz.yangialifbo.keyboard.adaptive.AdaptiveStats
import uz.yangialifbo.keyboard.model.FieldKind
import uz.yangialifbo.keyboard.model.Key
import uz.yangialifbo.keyboard.model.KeyType
import uz.yangialifbo.keyboard.model.KeyboardLanguage
import uz.yangialifbo.keyboard.model.Languages
import uz.yangialifbo.keyboard.model.KeyboardLayout
import uz.yangialifbo.keyboard.model.KeyboardLayouts
import uz.yangialifbo.keyboard.model.LayerState
import uz.yangialifbo.keyboard.model.LayoutVariant
import uz.yangialifbo.keyboard.model.ScreenClass
import uz.yangialifbo.keyboard.model.ShiftState
import uz.yangialifbo.keyboard.settings.KeyboardHeight
import uz.yangialifbo.keyboard.suggest.SuggestionBar

/**
 * The keyboard itself: a plain custom [View] that paints its keys with [KeyboardRenderer]
 * and routes touches through [KeyTouchHandler]. Deliberately not Compose — an
 * `InputMethodService` window has no `ViewTreeLifecycleOwner`, and the drawing here is a
 * single pass over a flat list of rectangles.
 */
class KeyboardView(context: Context) : View(context), KeyTouchHandler.Host {

    private var metrics = KeyboardMetrics(context, KeyboardHeight.DEFAULT)
    private val renderer = KeyboardRenderer(context, metrics)
    private val touchHandler = KeyTouchHandler(this, metrics)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private var placedKeys: List<PlacedKey> = emptyList()
    private var fullHitTester = newHitTester(emptyList())

    /** What is drawn and hit-tested: every key, or only the toolbar while [keysCovered]. */
    private var drawnKeys: List<PlacedKey> = emptyList()
    private var hitTester = fullHitTester
    private var pressedKey: PlacedKey? = null

    override val popup = KeyPopup(context, metrics)
    override val anchorView: View get() = this
    override var actionListener: KeyboardActionListener? = null

    /** Layer currently mounted. */
    override var layer: LayerState = LayerState.LETTERS
        private set

    /** Language currently mounted; drives the letter rows and the space bar label. */
    var language: KeyboardLanguage = Languages.DEFAULT
        private set

    /** Shift was pressed by hand and waits for its key: two-symbol keys show and type their upper symbol. */
    override var upperSymbols: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    /** A drag straight down on a key types its upper symbol: tablets only. */
    override val flickEnabled: Boolean get() = screenClass != ScreenClass.PHONE

    /** Phone, or one of the two tablet families; decided from the width the view is measured at. */
    var screenClass: ScreenClass = ScreenClass.PHONE
        private set

    /** Several languages are enabled: a tablet layout then has a language key instead of Caps Lock. */
    var multiLanguage: Boolean = false

    /** A tablet layout shows its system-keyboard globe; false when there is no other keyboard to go to. */
    var showGlobe: Boolean = true
        private set

    /** The mounted page has a language key, so its globe is the system one only. */
    val hasLanguageKey: Boolean
        get() = layout.rows.any { row -> row.keys.any { it.type == KeyType.LANGUAGE } }

    /** Capitalisation state used for both labels and committed text. */
    override var shiftState: ShiftState = ShiftState.OFF
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    /** Honours the `number_row_enabled` preference. */
    var numberRowEnabled: Boolean = false
        private set

    /** Honours the `layout_variant` preference (Uzbek-new only). */
    var layoutVariant: LayoutVariant = LayoutVariant.DEFAULT
        private set

    /** Honours the `keyboard_height` preference. */
    var keyboardHeight: KeyboardHeight = KeyboardHeight.DEFAULT
        private set

    /** Label drawn on the enter key; `null` falls back to the newline icon. */
    /** The enter key is drawn in the accent colour (Go / Search / Send / Done). */
    var enterAccent: Boolean
        get() = renderer.enterAccent
        set(value) {
            if (renderer.enterAccent == value) return
            renderer.enterAccent = value
            invalidate()
        }

    var enterLabel: String? = null
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    /**
     * True while another panel (the clipboard history) sits on top of the keys. Only the
     * toolbar is then drawn and touchable, so it stays usable above the panel.
     */
    var keysCovered: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            // The suggestions leave the toolbar while a panel is open over the keys.
            if (!suggestions.isEmpty) refreshToolbar()
            refreshVisibleKeys()
            invalidate()
        }

    /**
     * Height the emoji search takes at the top, in pixels; 0 when it is closed. The key rows
     * then start below it and the strips above them are neither drawn nor touched.
     */
    private var searchTop = 0f

    /** Makes room for the emoji search, at least [wanted] pixels, and returns what it got. */
    fun openSearch(wanted: Int): Int {
        searchTop = maxOf(stripsBottom, wanted.toFloat())
        refreshVisibleKeys()
        invalidate()
        return searchTop.toInt()
    }

    fun closeSearch() {
        if (searchTop == 0f) return
        searchTop = 0f
        refreshVisibleKeys()
        invalidate()
    }

    /** Pixels added under the keys while a panel needs more room than they take (the emoji panel). */
    var extraHeight: Int = 0
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
        }

    /** Type of the toolbar key drawn as pressed (the clipboard key while its panel is open). */
    var activeKeyType: KeyType? = null
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    /**
     * Live loudness, 0..1, of a tool that is listening (the debug voice dictation); null when none is.
     * While set, the variant key is accent coloured and swells with it and the banner draws a wave. The
     * frames are drawn by a loop that exists only while this is set, at most [ACTIVITY_FRAME_MS] apart,
     * and only the strips' area is redrawn.
     */
    var activityLevel: Float? = null
        set(value) {
            if (field == value) return
            val wasOn = field != null
            field = value
            renderer.activityOn = value != null
            if (value != null) {
                if (!wasOn) {
                    renderer.resetActivity()
                    lastActivityFrame = 0L
                    postOnAnimation(activityTick)
                }
            } else {
                removeCallbacks(activityTick)
                invalidate()
            }
        }
    private var lastActivityFrame = 0L
    private val activityTick = object : Runnable {
        override fun run() {
            val target = activityLevel ?: return
            val now = android.os.SystemClock.uptimeMillis()
            if (now - lastActivityFrame >= ACTIVITY_FRAME_MS) {
                lastActivityFrame = now
                renderer.stepActivity(target)
                invalidate(0, 0, width, stripsBottom.toInt().coerceAtLeast(1))
            }
            postOnAnimation(this)
        }
    }

    /** One short vibration (a tool finished), if haptics are on. */
    fun vibrateOnce() {
        if (!hapticsEnabled) return
        performHapticFeedback(
            if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS,
        )
    }

    /**
     * Height from the top edge that stays in sight above a panel, in pixels: a phone's strips (the
     * suggestions, the toolbar), 0 without any. A tablet's suggestion strip alone does not count: its
     * panels cover the whole keyboard.
     */
    val toolbarHeight: Int
        get() {
            val covered = layout.toolbarRows.isEmpty() || (layout.toolbar == null && screenClass != ScreenClass.PHONE)
            return if (covered) 0 else stripsBottom.toInt()
        }

    /** Where the strips above the keys end, in pixels from the top edge; 0 without any. */
    private val stripsBottom: Float
        get() {
            val rows = layout.toolbarRows
            if (rows.isEmpty()) return 0f
            return metrics.verticalPadding + metrics.rowHeight * rows.sumOf { it.heightFactor.toDouble() }.toFloat()
        }

    /** Light vibration on every press. */
    var hapticsEnabled: Boolean = true

    /** Audible click on every press. */
    var soundEnabled: Boolean = false

    /** The kind of editor in focus; decides what the bottom row's punctuation key is. */
    var fieldKind: FieldKind = FieldKind.TEXT
        private set

    /** The word suggestions in the strip above the toolbar; a layout without one shows none. Declared above [layout], which is built from it. */
    var suggestions: SuggestionBar = SuggestionBar.EMPTY
        set(value) {
            if (field == value) return
            field = value
            refreshToolbar()
        }

    /** Honours the `suggestions_enabled` preference: a phone then has a strip for them above the toolbar. */
    var suggestionsEnabled: Boolean = false
        private set

    /** The voice dictation is switched on and ready: the layout carries the microphone (see [KeyboardLayouts.of]). */
    var micKey: Boolean = false
        private set

    private var layout: KeyboardLayout = buildLayout()

    private fun buildLayout(): KeyboardLayout = KeyboardLayouts.of(
        layer, language, layoutVariant, numberRowEnabled, fieldKind, screenClass, multiLanguage, showGlobe,
        if (keysCovered) SuggestionBar.EMPTY else suggestions,
        suggestionsEnabled,
        if (keysCovered) null else banner,
        micKey,
    )

    /**
     * One line of status across the suggestions' strip (it opens the strip when the suggestions are off),
     * or null for the suggestions. A variant's tool shows its progress here.
     */
    var banner: String? = null
        set(value) {
            if (field == value) return
            val stripChanged = (field == null) != (value == null) && !suggestionsEnabled
            field = value
            if (stripChanged) {
                layout = buildLayout()
                remeasureKeys()
                requestLayout()
                invalidate()
            } else {
                refreshToolbar()
            }
        }

    /**
     * Rebuilds the toolbar alone. The letter keys keep their very objects, so a finger that is
     * down on one is not disturbed while the suggestions change under it.
     */
    private fun refreshToolbar() {
        if (layout.toolbarRows.isEmpty()) return
        layout = buildLayout()
        if (placedKeys.isNotEmpty()) {
            val toolbar = KeyGeometry.measure(layout, width, metrics, sideInset).filter { it.inToolbar }
            placedKeys = toolbar + placedKeys.filterNot { it.inToolbar }
            fullHitTester = newHitTester(placedKeys)
            refreshVisibleKeys()
        }
        invalidate()
    }

    private var sideInset = 0f

    init {
        isHapticFeedbackEnabled = true
    }

    /**
     * Mounts a page. Every argument mirrors a preference, so a preference change simply
     * calls this again and the keyboard rebuilds in place.
     */
    fun setLayer(
        target: LayerState,
        language: KeyboardLanguage = this.language,
        variant: LayoutVariant = layoutVariant,
        numberRow: Boolean = numberRowEnabled,
        fieldKind: FieldKind = this.fieldKind,
        multiLanguage: Boolean = this.multiLanguage,
        showGlobe: Boolean = this.showGlobe,
        suggestionsEnabled: Boolean = this.suggestionsEnabled,
        micKey: Boolean = this.micKey,
    ) {
        val unchanged = layer == target &&
            this.multiLanguage == multiLanguage &&
            this.showGlobe == showGlobe &&
            this.language == language &&
            layoutVariant == variant &&
            numberRowEnabled == numberRow &&
            this.fieldKind == fieldKind &&
            this.suggestionsEnabled == suggestionsEnabled &&
            this.micKey == micKey &&
            placedKeys.isNotEmpty()
        if (unchanged) return
        layer = target
        this.language = language
        layoutVariant = variant
        numberRowEnabled = numberRow
        this.fieldKind = fieldKind
        this.multiLanguage = multiLanguage
        this.showGlobe = showGlobe
        this.suggestionsEnabled = suggestionsEnabled
        this.micKey = micKey
        layout = buildLayout()
        remeasureKeys()
        requestLayout()
        invalidate()
    }

    /** Applies the `keyboard_height` preset, rebuilding every size that depends on it. */
    fun applyHeight(height: KeyboardHeight) {
        if (keyboardHeight == height && placedKeys.isNotEmpty()) return
        keyboardHeight = height
        rebuildMetrics()
        remeasureKeys()
        requestLayout()
        invalidate()
    }

    /** The sizes follow the preset and, on a tablet, the system keyboard's for the screen class. */
    private fun rebuildMetrics() {
        metrics = KeyboardMetrics(context, keyboardHeight, screenClass)
        renderer.metrics = metrics
        touchHandler.metrics = metrics
        popup.metrics = metrics
    }

    /** Applies the resolved palette. The surface behind the keys is the root's job. */
    fun applyAppearance(theme: KeyboardTheme) {
        renderer.theme = theme
        popup.theme = theme
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val measuredWidth = MeasureSpec.getSize(widthMeasureSpec)
        updateScreenClass(measuredWidth)
        setMeasuredDimension(measuredWidth, metrics.heightFor(layout) + extraHeight)
    }

    /** A tablet's keyboard has other rows than a phone's: when the width puts the view in another class, rebuild. */
    private fun updateScreenClass(widthPx: Int) {
        val target = LargeScreen.classOfPx(
            widthPx.toFloat(),
            metrics.density,
            resources.configuration.smallestScreenWidthDp.toFloat(),
        )
        if (target == screenClass) return
        screenClass = target
        renderer.screenClass = target
        popup.previewEnabled = target == ScreenClass.PHONE
        rebuildMetrics()
        layout = buildLayout()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        remeasureKeys()
    }

    override fun onDraw(canvas: Canvas) {
        renderer.draw(canvas, drawnKeys, shiftState, pressedKey, enterLabel, activeKeyType, upperSymbols)
        if (BuildConfig.DEBUG && zonesVisible) drawZones(canvas)
    }

    /** Left and right edge of the keyboard plate: the whole view on a phone, centred and narrower on a tablet. */
    /** Empty space left and right of the centred plate, in pixels; the panels over the keys stay inside it. */
    val plateInsets: Pair<Int, Int>
        get() = PanelMetrics.sideInsetPx(width, plateLeft, plateRight)

    private var plateLeft = 0f
    private var plateRight = 0f

    private fun newHitTester(keys: List<PlacedKey>, top: Float? = null) = KeyHitTester(
        keys = keys,
        viewWidth = width.toFloat(),
        horizontalShift = TouchTuning.HORIZONTAL_SHIFT,
        verticalShift = TouchTuning.VERTICAL_SHIFT,
        centerRamp = TouchTuning.CENTER_RAMP,
        toolbarSlop = metrics.keyGap,
        // No keys yet while the view is constructed, and no [layout] to ask either.
        stripsBottom = if (keys.isEmpty()) 0f else top ?: stripsBottom,
        plateLeft = plateLeft,
        plateRight = plateRight,
    )

    private val movedZonePaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = 0xFF2E6BE6.toInt()
    }

    private val zonePaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = 0xAAE5322D.toInt()
    }

    /** Debug only: the hit zones (row seams and the shifted key boundaries) over the keys. */
    private fun drawZones(canvas: Canvas) {
        if (keysCovered) return
        val bias = if (layer == LayerState.LETTERS) languageBias else null
        for (row in hitTester.zones(bias)) {
            val top = row.minY.coerceIn(0f, height.toFloat())
            val bottom = row.maxY.coerceIn(0f, height.toFloat())
            canvas.drawLine(0f, top, width.toFloat(), top, zonePaint)
            canvas.drawLine(0f, bottom, width.toFloat(), bottom, zonePaint)
            for (x in row.boundaries) canvas.drawLine(x, top, x, bottom, zonePaint)
            // Where the language has moved a boundary: the moved line, in blue.
            for (k in row.adjusted.indices) {
                if (row.adjusted[k] != row.boundaries[k]) canvas.drawLine(row.adjusted[k], top, row.adjusted[k], bottom, movedZonePaint)
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean = touchHandler.onTouchEvent(event)

    override fun onDetachedFromWindow() {
        removeCallbacks(activityTick)
        touchHandler.cancel()
        super.onDetachedFromWindow()
    }

    /**
     * Extra space to keep free on each edge, on top of [KeyboardMetrics.sidePadding]:
     * the display cutout and system gesture insets, so a notch or an edge-swipe zone
     * never sits on top of a key.
     */
    var edgeInset: Float = 0f
        set(value) {
            if (field == value) return
            field = value
            remeasureKeys()
            invalidate()
        }

    /**
     * Combines a display cutout with a nudge away from the gesture strip, capped so no
     * inset can shrink the keys into uselessness.
     */
    fun clampEdgeInset(cutout: Float, gesture: Float): Float =
        (cutout + minOf(gesture, metrics.gestureNudge)).coerceIn(0f, metrics.maxEdgeInset)

    /** Cancels any in-flight gesture; called when the input view is hidden. */
    fun cancelGestures() = touchHandler.cancel()

    /** Width of a single-unit key in pixels — used by the debug size report. */
    fun unitKeyWidth(): Float = placedKeys.firstOrNull { it.key.weight == Key.WEIGHT_NORMAL }?.width ?: 0f

    /** The language's opinion on the boundaries between letter keys; null when "Aqlli bosish" is off here. */
    var languageBias: BoundaryBias? = null

    /** Debug: counts of the presses on the unclear lines, see [AdaptiveStats]. */
    var touchStats: AdaptiveStats? = null

    /** Debug: draw the touch zones, the language's moved boundaries in blue. */
    var zonesVisible: Boolean = false

    private var lastTapKey: PlacedKey? = null
    private var lastTapAmbiguous = false
    private var lastTapChanged = false

    /** The bias is only for letters, never on a symbol page or under a panel. */
    override fun keyAt(x: Float, y: Float): PlacedKey? {
        val bias = if (layer == LayerState.LETTERS && !keysCovered && searchTop == 0f) languageBias else null
        val key = hitTester.resolve(x, y, bias)
        if (bias != null && touchStats != null) {
            lastTapKey = key
            lastTapAmbiguous = hitTester.lastBiasInfo.ambiguous
            lastTapChanged = hitTester.lastBiasInfo.changed
        }
        return key
    }

    override fun onTapCommitted(key: PlacedKey) {
        val stats = touchStats?.takeIf { searchTop == 0f } ?: return
        if (key.key.type == KeyType.LETTER && key === lastTapKey) stats.onLetter(lastTapAmbiguous, lastTapChanged) else stats.onOtherInput()
    }

    /** The word changed: the debug zones move with it. */
    fun refreshZones() {
        if (zonesVisible) invalidate()
    }

    override fun setFlickProgress(key: PlacedKey?, progress: Float) {
        if (renderer.flickKey === key && renderer.flickProgress == progress) return
        val previous = renderer.flickKey
        renderer.flickKey = key
        renderer.flickProgress = progress
        // Only the key (or keys) involved is redrawn, and nothing is allocated.
        invalidateKey(previous)
        if (key !== previous) invalidateKey(key)
    }

    private fun invalidateKey(k: PlacedKey?) {
        if (k != null) invalidate(k.left.toInt(), k.top.toInt(), k.right.toInt(), k.bottom.toInt())
    }

    override fun setPressedKey(key: PlacedKey?) {
        if (pressedKey === key) return
        pressedKey = key
        invalidate()
    }

    override fun previewLabel(key: PlacedKey): String =
        if (upperSymbols && key.key.top != null) key.key.top!! else key.key.displayLabel(shiftState)

    /**
     * Long-press options in the casing the keyboard is currently in, so `Ç` offers `C`
     * and `V` offers `W` while shift or caps lock is engaged.
     */
    override fun variantsFor(key: PlacedKey): List<String> {
        val options = key.key.longPress
        if (options.isEmpty() || !shiftState.isUpper || key.key.type != KeyType.LETTER) return options
        return options.map { it.uppercase(Key.UZ_LOCALE) }
    }

    override fun baseFor(key: PlacedKey): String =
        if (shiftState.isUpper) key.key.label.uppercase(Key.UZ_LOCALE) else key.key.label

    override fun performKeyFeedback() {
        if (hapticsEnabled) {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        if (soundEnabled) {
            audioManager?.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, SOUND_VOLUME)
        }
    }

    private fun remeasureKeys() {
        val plateWidth = LargeScreen.plateWidthPx(
            widthPx = width.toFloat(),
            density = metrics.density,
            shortestDp = resources.configuration.smallestScreenWidthDp.toFloat(),
        )
        plateLeft = (width - plateWidth) / 2f
        plateRight = plateLeft + plateWidth
        // On a tablet the keys move in with the plate; the cutout inset only matters when the plate fills the view.
        sideInset = maxOf(metrics.sidePadding + edgeInset, plateLeft + metrics.sidePadding)
        placedKeys = KeyGeometry.measure(layout, width, metrics, sideInset)
        fullHitTester = newHitTester(placedKeys)
        refreshVisibleKeys()
        if (BuildConfig.DEBUG) logKeySize()
    }

    private fun refreshVisibleKeys() {
        if (searchTop > 0f) {
            val height = metrics.heightFor(layout).toFloat()
            drawnKeys = SearchGeometry.below(placedKeys, stripsBottom, height, searchTop)
            hitTester = newHitTester(drawnKeys, searchTop)
            return
        }
        drawnKeys = if (keysCovered) placedKeys.filter { it.inToolbar } else placedKeys
        hitTester = if (keysCovered) newHitTester(placedKeys.filter { it.inToolbar }) else fullHitTester
    }

    /** Debug-only size report, used to check the comfort budget on a real screen. */
    private fun logKeySize() {
        val key = placedKeys.firstOrNull { it.key.weight == Key.WEIGHT_NORMAL } ?: return
        val density = metrics.density
        Log.d(
            TAG,
            "layout=${layoutVariant.id} lang=${language.id} rows=${layout.rowCount} " +
                "screen=${(width / density).toInt()}dp key=${"%.1f".format(key.width / density)}dp " +
                "row=${"%.1f".format(metrics.rowHeight / density)}dp " +
                "side=${"%.1f".format((metrics.sidePadding + edgeInset) / density)}dp " +
                "total=${(metrics.heightFor(layout) / density).toInt()}dp",
        )
    }

    private companion object {
        /** About 30 frames a second for the live wave: smooth enough, light on the main thread. */
        const val ACTIVITY_FRAME_MS = 33L

        const val TAG = "UzKeyboardView"

        /** Relative volume of the optional key click. */
        const val SOUND_VOLUME = 0.4f
    }
}
