package uz.yangialifbo.keyboard.ime

import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import uz.yangialifbo.keyboard.model.KeyType
import uz.yangialifbo.keyboard.model.LayerState
import kotlin.math.abs
import kotlin.math.hypot

/**
 * The gesture state machine of the keyboard: press, long press, slide-to-select inside
 * the long-press palette, accelerating backspace, swipe-left word delete and the
 * space bar caret drag. Lives apart from the view so the drawing code stays declarative.
 */
class KeyTouchHandler(private val host: Host, var metrics: KeyboardMetrics) {

    /** Everything the handler needs from its hosting view. */
    interface Host {
        val actionListener: KeyboardActionListener?
        val popup: KeyPopup
        val anchorView: android.view.View
        val shiftState: uz.yangialifbo.keyboard.model.ShiftState

        /** Shift was pressed by hand and waits for its key: two-symbol keys type their upper symbol. */
        val upperSymbols: Boolean

        /** A drag straight down on a key types its upper symbol (tablets). */
        val flickEnabled: Boolean

        /** The page mounted right now. */
        val layer: LayerState
        fun keyAt(x: Float, y: Float): PlacedKey?
        fun setPressedKey(key: PlacedKey?)

        /** The key being flicked and how far along it is (0 to 1); null ends the animation. */
        fun setFlickProgress(key: PlacedKey?, progress: Float)
        fun previewLabel(key: PlacedKey): String
        fun variantsFor(key: PlacedKey): List<String>

        /** The key's own letter in the casing the keyboard is in (it is part of a letter's palette). */
        fun baseFor(key: PlacedKey): String
        fun performKeyFeedback()

        /** A tap on [key] was just handed to the action listener (debug statistics). */
        fun onTapCommitted(key: PlacedKey)
    }

    private val handler = Handler(Looper.getMainLooper())
    private var downKey: PlacedKey? = null
    private var downX = 0f
    private var downY = 0f
    private var lastGestureX = 0f
    private var longPressFired = false
    private var gestureConsumed = false
    private val paletteDrag = PaletteDrag()
    private val flick = FlickDetector()
    private var flickSymbol: String? = null
    private var flickIntent = false
    private val symbolPeek = SymbolPeek()

    private val longPressTask = Runnable { onLongPress() }
    private val repeatTask = object : Runnable {
        override fun run() {
            host.actionListener?.onBackspace()
            host.performKeyFeedback()
            handler.postDelayed(this, REPEAT_INTERVAL_MS)
        }
    }

    /** Every finger on the keyboard, and which one drives the gesture state below. */
    private val tracker = TouchTracker<PlacedKey>()
    private var ownerId = NO_POINTER
    private val secondary = HashMap<Int, PlacedKey>()

    /** Fingers whose key was already typed (early), or that only closed a palette: their lift does nothing. */
    private val detached = HashSet<Int>()

    /**
     * Feeds a motion event through the state machine. Always consumes the stream.
     *
     * Several fingers are tracked by pointer id: the first one (or, once it is done, the newest)
     * drives the gesture logic (palette, caret drag, backspace repeat); fingers that land while
     * it is busy are plain presses, and a plain key is typed the moment another finger lands.
     */
    fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> onPointerDown(event.getPointerId(0), event.getX(0), event.getY(0))
            MotionEvent.ACTION_POINTER_DOWN -> {
                val index = event.actionIndex
                onPointerDown(event.getPointerId(index), event.getX(index), event.getY(index))
            }
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(ownerId)
                if (index >= 0) onMove(event.getX(index), event.getY(index))
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val index = event.actionIndex
                onPointerUp(event.getPointerId(index), event.getX(index), event.getY(index))
            }
            MotionEvent.ACTION_UP -> onPointerUp(event.getPointerId(0), event.getX(0), event.getY(0))
            MotionEvent.ACTION_CANCEL -> cancel()
        }
        return true
    }

    private fun onPointerDown(id: Int, x: Float, y: Float) {
        // A pinned palette takes its own touches, so a press that reaches this view is
        // outside it: it only closes the palette and types nothing.
        if (host.popup.isPinned) {
            host.popup.dismissPinned()
            detached += id
            return
        }
        val placed = host.keyAt(x, y)
        val type = placed?.key?.type
        if (ownerId != NO_POINTER && ownerIsBusy()) tracker.markSpecial(ownerId)
        val commits = tracker.began(
            id = id,
            key = placed,
            early = type != null && commitsEarly(type),
            special = type == KeyType.BACKSPACE || type?.isGlobeLike() == true,
        )
        run(commits)
        val driving = type == KeyType.BACKSPACE || type?.isGlobeLike() == true
        if (placed != null && ownerId == NO_POINTER && (!tracker.hasSpecial || driving)) {
            ownerId = id
            beginOwner(placed, x, y)
        } else if (placed != null) {
            // Another finger is busy: a plain press.
            secondary[id] = placed
            host.setPressedKey(placed)
            host.performKeyFeedback()
            if (placed.key.showsPreview) host.popup.showPreview(host.anchorView, placed, host.previewLabel(placed))
        }
    }

    private fun onPointerUp(id: Int, x: Float, y: Float) {
        when {
            id == ownerId -> {
                ownerId = NO_POINTER
                tracker.ended(id)
                onUp(x, y)
            }
            detached.remove(id) -> tracker.ended(id)
            secondary.containsKey(id) -> {
                secondary.remove(id)
                host.setPressedKey(downKey)
                host.popup.hidePreview()
                run(tracker.ended(id))
                detached.remove(id)
            }
            else -> tracker.ended(id)
        }
    }

    /** Types what the tracker released, and lets go of those fingers. */
    private fun run(commits: List<TouchTracker.Commit<PlacedKey>>) {
        for (commit in commits) {
            dispatchTap(commit.key)
            if (commit.id == ownerId) {
                ownerId = NO_POINTER
                releaseOwner()
            } else if (secondary.remove(commit.id) != null) {
                host.setPressedKey(downKey)
                host.popup.hidePreview()
            }
            detached += commit.id
        }
    }

    private fun commitsEarly(type: KeyType): Boolean =
        type == KeyType.LETTER || type == KeyType.SHIFT || type == KeyType.SPACE || type == KeyType.ENTER

    /** The owner finger is doing something of its own, which another finger must not cut short. */
    private fun ownerIsBusy(): Boolean {
        val key = downKey ?: return false
        if (host.popup.isVariantsVisible || symbolPeek.isPeeking || symbolPeek.isCandidate) return true
        if (longPressFired || gestureConsumed) return true
        return when (key.key.type) {
            KeyType.BACKSPACE, KeyType.GLOBE, KeyType.LANGUAGE, KeyType.EMOJI_PICKER, KeyType.CLIPBOARD, KeyType.VARIANT, KeyType.SYMBOLS -> true
            else -> false
        }
    }

    /** The owner's key was typed early: forget the rest of that gesture. */
    private fun releaseOwner() {
        handler.removeCallbacks(longPressTask)
        handler.removeCallbacks(repeatTask)
        host.setPressedKey(null)
        host.popup.hidePreview()
        flick.reset()
        flickIntent = false
        flickSymbol = null
        host.setFlickProgress(null, 0f)
        downKey = null
        longPressFired = false
        gestureConsumed = false
    }

    /** Aborts any in-flight gesture, e.g. when the input view is hidden. */
    fun cancel() {
        // A peek at the symbol page is only for this gesture: put the letters back.
        if (symbolPeek.cancel()) host.actionListener?.onLayer(LayerState.LETTERS)
        handler.removeCallbacks(longPressTask)
        handler.removeCallbacks(repeatTask)
        host.popup.dismissAll()
        host.setPressedKey(null)
        downKey = null
        longPressFired = false
        gestureConsumed = false
        tracker.reset()
        ownerId = NO_POINTER
        secondary.clear()
        detached.clear()
    }

    private fun beginOwner(placed: PlacedKey, x: Float, y: Float) {
        downKey = placed
        downX = x
        downY = y
        lastGestureX = x
        longPressFired = false
        gestureConsumed = false
        flick.reset()
        flickIntent = false
        flickSymbol = if (host.flickEnabled) placed.key.flickSymbol(true, host.upperSymbols) else null
        host.setPressedKey(placed)
        host.performKeyFeedback()
        symbolPeek.begin(isLetterLayerSymbolsKey(placed))
        if (placed.key.showsPreview) {
            host.popup.showPreview(host.anchorView, placed, host.previewLabel(placed))
        }
        if (placed.key.type == KeyType.BACKSPACE) {
            host.actionListener?.onBackspace()
            handler.postDelayed(repeatTask, REPEAT_DELAY_MS)
        }
        if (placed.key.longPress.isNotEmpty() || placed.key.type.isGlobeLike() || placed.key.voiceHold) {
            handler.postDelayed(longPressTask, LONG_PRESS_MS)
        }
    }

    private fun onMove(x: Float, y: Float) {
        val placed = downKey ?: return
        if (host.popup.isVariantsVisible) {
            trackVariantSelection(x, y)
            return
        }
        if (handleSymbolPeekMove(x, y, placed)) return
        if (handleFlickMove(x, y, placed)) return
        when (placed.key.type) {
            KeyType.SPACE -> handleSpaceDrag(x)
            KeyType.BACKSPACE -> handleBackspaceDrag(x)
            else -> handleSlideOff(x, y, placed)
        }
    }

    /**
     * A drag straight down on a key with a flick symbol arms the flick: the symbol shows in the preview and
     * is typed on release. While it is armed the finger does not slide onto the key below. Returns true when
     * the move belongs to the flick and the other gestures must not see it.
     */
    private fun handleFlickMove(x: Float, y: Float, placed: PlacedKey): Boolean {
        if (flickSymbol == null) return false
        val wasArmed = flick.armed
        val minAbs = metrics.density * TouchTuning.FLICK_MIN_DISTANCE_ABS_DP
        val armed = flick.update(x - downX, y - downY, placed.height, minAbs)
        // A flick in the making cancels the key's long press, so a slow drag does not open a palette under the finger.
        val progress = flick.progress(x - downX, y - downY, placed.height, minAbs)
        host.setFlickProgress(placed, progress)
        val intent = progress >= TouchTuning.FLICK_INTENT_FRACTION
        if (intent && !flickIntent) {
            flickIntent = true
            handler.removeCallbacks(longPressTask)
        } else if (!intent && flickIntent && !armed) {
            flickIntent = false
            if (placed.key.longPress.isNotEmpty() && !longPressFired) handler.postDelayed(longPressTask, LONG_PRESS_MS)
        }
        if (armed && !wasArmed) handler.removeCallbacks(longPressTask)
        return armed
    }

    /** True for the `?123` key of the letter layer, the only one that can start a peek. */
    private fun isLetterLayerSymbolsKey(placed: PlacedKey): Boolean =
        host.layer == LayerState.LETTERS &&
            placed.key.type == KeyType.SYMBOLS &&
            placed.key.output == LayerState.SYMBOLS1.id

    /**
     * Press `?123`, slide onto a symbol: the symbol page shows while the finger is down
     * and the key under it is highlighted like a letter press. Returns true when the
     * move belongs to the peek and the normal gestures must not see it.
     */
    private fun handleSymbolPeekMove(x: Float, y: Float, placed: PlacedKey): Boolean {
        if (symbolPeek.isCandidate) {
            val travelled = maxOf(abs(x - downX), abs(y - downY))
            val over = host.keyAt(x, y)
            val opens = symbolPeek.onMove(travelled, metrics.rowHeight * PEEK_MIN_TRAVEL, over != null && over !== placed)
            if (!opens) return false
            host.actionListener?.onLayer(LayerState.SYMBOLS1)
        } else if (!symbolPeek.isPeeking) {
            return false
        }
        val under = host.keyAt(x, y)
        val symbol = under?.takeIf { it.key.type == KeyType.LETTER }
        host.setPressedKey(symbol)
        if (symbol != null) {
            host.popup.showPreview(host.anchorView, symbol, host.previewLabel(symbol))
        } else {
            host.popup.hidePreview()
        }
        return true
    }

    private fun handleSpaceDrag(x: Float) {
        var delta = 0
        while (x - lastGestureX >= metrics.cursorStep) {
            lastGestureX += metrics.cursorStep
            delta++
        }
        while (lastGestureX - x >= metrics.cursorStep) {
            lastGestureX -= metrics.cursorStep
            delta--
        }
        if (delta != 0) {
            gestureConsumed = true
            handler.removeCallbacks(longPressTask)
            host.popup.hidePreview()
            host.actionListener?.onCursorMove(delta)
        }
    }

    private fun handleBackspaceDrag(x: Float) {
        while (lastGestureX - x >= metrics.wordDeleteStep) {
            lastGestureX -= metrics.wordDeleteStep
            gestureConsumed = true
            handler.removeCallbacks(repeatTask)
            handler.removeCallbacks(longPressTask)
            host.actionListener?.onDeleteWord()
            host.performKeyFeedback()
        }
    }

    /**
     * Lets the finger glide onto a neighbouring letter, Gboard style: only after [slideDistance] of
     * travel, and only once it is inside that key's drawn shape. A tap rolls a little as the finger
     * lifts and must not type the neighbour (the iOS typing log showed `i` → `j`, `x` → `c`).
     */
    private fun handleSlideOff(x: Float, y: Float, placed: PlacedKey) {
        if (hypot(x - downX, y - downY) < slideDistance) return
        val moved = host.keyAt(x, y) ?: return
        if (moved === placed || moved.key.isFunctional) return
        if (!slidesOnto(moved, x, y)) return
        handler.removeCallbacks(longPressTask)
        downKey = moved
        downX = x
        downY = y
        // A new key under the finger: its own flick starts here.
        flick.reset()
        flickIntent = false
        host.setFlickProgress(null, 0f)
        flickSymbol = if (host.flickEnabled) moved.key.flickSymbol(true, host.upperSymbols) else null
        tracker.moved(ownerId, moved, commitsEarly(moved.key.type))
        host.setPressedKey(moved)
        if (moved.key.showsPreview) {
            host.popup.showPreview(host.anchorView, moved, host.previewLabel(moved))
        } else {
            host.popup.hidePreview()
        }
        if (moved.key.longPress.isNotEmpty()) handler.postDelayed(longPressTask, LONG_PRESS_MS)
    }

    /** How far the finger must travel before it may slide onto another letter. */
    private val slideDistance: Float get() = maxOf(metrics.keyGap * 2f, metrics.rowHeight / 3f)

    private fun slidesOnto(key: PlacedKey, x: Float, y: Float): Boolean =
        x >= key.left && x <= key.right && y >= key.top && y <= key.bottom

    private fun onLongPress() {
        val placed = downKey ?: return
        longPressFired = true
        if (placed.key.voiceHold) {
            host.performKeyFeedback()
            host.actionListener?.onVariantKey()
            cancel()
            return
        }
        if (placed.key.type.isGlobeLike()) {
            if (placed.key.type == KeyType.LANGUAGE) host.actionListener?.onLanguageList() else host.actionListener?.onGlobeLongPress()
            cancel()
            return
        }
        paletteDrag.start(downX, downY)
        val palette = LongPressPalette.of(placed.key, host.variantsFor(placed), host.baseFor(placed))
        host.popup.showVariants(host.anchorView, placed, palette.entries, fingerX = downX, anchorIndex = palette.anchor)
    }

    /**
     * Moves the palette selection, but only once the finger has actually travelled.
     * A still finger keeps the entry that was above it when the palette opened.
     */
    private fun trackVariantSelection(x: Float, y: Float) {
        if (!paletteDrag.update(x, y, metrics.keyGap)) return
        host.popup.updateVariantSelection(host.anchorView, x, y)
    }

    private fun onUp(x: Float, y: Float) {
        handler.removeCallbacks(longPressTask)
        handler.removeCallbacks(repeatTask)
        val placed = downKey
        val symbolUnderFinger = host.keyAt(x, y)?.takeIf { it.key.type == KeyType.LETTER }
        when (symbolPeek.onRelease(overSymbol = symbolUnderFinger != null)) {
            SymbolPeek.Release.NONE -> Unit
            SymbolPeek.Release.TYPE_AND_RETURN, SymbolPeek.Release.RETURN -> {
                host.setPressedKey(null)
                host.popup.hidePreview()
                if (symbolUnderFinger != null) {
                    host.actionListener?.onText(symbolUnderFinger.key.resolvedOutput(host.shiftState, host.upperSymbols))
                }
                host.actionListener?.onLayer(LayerState.LETTERS)
                downKey = null
                longPressFired = false
                gestureConsumed = false
                return
            }
        }
        host.setPressedKey(null)
        host.popup.hidePreview()
        if (host.popup.isVariantsVisible) {
            trackVariantSelection(x, y)
            val pinnable = placed?.key?.type == KeyType.EMOJI_PICKER
            if (paletteDrag.releaseAction(pinnable) == PaletteDrag.Release.PIN) {
                // Held on the emoji key without sliding: behave like a tap, keep it open.
                host.popup.pinVariants(host.anchorView, ::onPalettePick)
                downKey = null
                return
            }
            val chosen = host.popup.dismissVariants(commit = true)
            if (chosen != null) host.actionListener?.onText(chosen)
            downKey = null
            return
        }
        if (placed != null && !longPressFired && !gestureConsumed) {
            val flicked = flickSymbol
            // A flick is not a tap on a letter: it is typed without teaching the adaptive touch anything.
            if (flick.armed && flicked != null) host.actionListener?.onText(flicked) else dispatchTap(placed)
        }
        flick.reset()
        flickIntent = false
        flickSymbol = null
        host.setFlickProgress(null, 0f)
        downKey = null
        longPressFired = false
        gestureConsumed = false
    }

    /** An entry picked from the emoji palette. */
    private fun onPalettePick(text: String) {
        host.actionListener?.onText(text)
        host.performKeyFeedback()
    }

    private fun dispatchTap(placed: PlacedKey) {
        val listener = host.actionListener ?: return
        when (placed.key.type) {
            KeyType.SHIFT -> listener.onShift()
            KeyType.BACKSPACE -> Unit // already deleted on ACTION_DOWN
            KeyType.SPACE -> listener.onSpace()
            KeyType.ENTER -> listener.onEnter()
            KeyType.GLOBE -> listener.onGlobe()
            KeyType.LANGUAGE -> listener.onLanguage()
            KeyType.TAB -> listener.onTab()
            KeyType.CAPS_LOCK -> listener.onCapsLock()
            KeyType.HIDE_KEYBOARD -> listener.onHideKeyboard()
            KeyType.CLIPBOARD -> listener.onClipboard()
            KeyType.EMOJI_PICKER -> listener.onEmoji()
            KeyType.VARIANT -> listener.onVariantKey()
            KeyType.SPACER -> Unit
            KeyType.SUGGESTION -> listener.onSuggestion(placed.key.output.toInt())
            KeyType.SYMBOLS -> listener.onLayer(LayerState.fromId(placed.key.output))
            else -> listener.onText(placed.key.resolvedOutput(host.shiftState, host.upperSymbols))
        }
        host.onTapCommitted(placed)
    }

    /** The keys that act on a tap and open a list on a long press: the system globe and the language key. */
    private fun KeyType.isGlobeLike(): Boolean = this == KeyType.GLOBE || this == KeyType.LANGUAGE

    private companion object {
        const val NO_POINTER = -1

        /** Finger travel, in key rows, before `?123` turns into a peek at the symbols. */
        const val PEEK_MIN_TRAVEL = 0.5f

        /** Time a key must be held before its palette opens. */
        const val LONG_PRESS_MS = 320L

        /** Spec: backspace starts repeating after 500 ms, then every 50 ms. */
        const val REPEAT_DELAY_MS = 500L
        const val REPEAT_INTERVAL_MS = 50L
    }
}
