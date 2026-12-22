package uz.yangialifbo.keyboard.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.model.Key
import uz.yangialifbo.keyboard.model.LargeLayouts
import uz.yangialifbo.keyboard.model.KeyType
import uz.yangialifbo.keyboard.model.ScreenClass
import uz.yangialifbo.keyboard.model.ShiftState

/**
 * Draws the keyboard onto a [Canvas]. Holds every [Paint] and [Drawable] it needs so
 * `onDraw` performs no allocation at all.
 */
class KeyboardRenderer(private val context: Context, var metrics: KeyboardMetrics) {

    private val surfacePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.RIGHT }
    private val iconCache = HashMap<Int, Drawable>()

    /** The key being flicked and how far along the flick is, 0 to 1; its symbols slide as the finger drags (no allocation). */
    var flickKey: PlacedKey? = null
    var flickProgress: Float = 0f

    /** On a tablet the function keys keep their glyph in a bottom corner, like the system keyboard's; the phone centres it. */
    var screenClass: ScreenClass = ScreenClass.PHONE

    /** A tool is listening: the variant key is accent coloured and swells, the banner draws [waveHistory]. */
    var activityOn: Boolean = false

    /** Smoothed loudness 0..1 and the last [WAVE_BARS] values of it, oldest first. */
    private var shown = 0f
    private val waveHistory = FloatArray(WAVE_BARS)
    private var waveFrame = 0

    fun resetActivity() {
        shown = 0f
        waveHistory.fill(0f)
        waveFrame = 0
    }

    /** One frame (about every 33 ms): the loudness follows [target], quickly up and slowly down. */
    fun stepActivity(target: Float) {
        shown += (target - shown) * (if (target > shown) ATTACK else RELEASE)
        if (++waveFrame % 2 == 0) {
            System.arraycopy(waveHistory, 1, waveHistory, 0, WAVE_BARS - 1)
            waveHistory[WAVE_BARS - 1] = shown
        }
    }

    /** Palette in use; swapped when the theme or the preference changes. */
    /** True when the enter key performs Go / Search / Send / Done: the only time it is blue. */
    var enterAccent: Boolean = false

    var theme: KeyboardTheme = KeyboardTheme.resolve(context, uz.yangialifbo.keyboard.settings.ThemeMode.SYSTEM)

    /** Paints every key of [keys]; the surface behind them belongs to the host view. */
    fun draw(
        canvas: Canvas,
        keys: List<PlacedKey>,
        shiftState: ShiftState,
        pressed: PlacedKey?,
        enterLabel: String?,
        activeType: KeyType? = null,
        upperSymbols: Boolean = false,
    ) {
        // Find mergeWithBelow Enter pairs: upper Enter spans visually to the lower Enter's bottom.
        val mergedUpper = HashMap<PlacedKey, PlacedKey>()
        val mergedLower = HashSet<PlacedKey>()
        for (placed in keys) {
            if (placed.key.mergeWithBelow && placed.key.type == KeyType.ENTER) {
                val lower = keys.firstOrNull { other ->
                    other !== placed &&
                    other.key.type == KeyType.ENTER &&
                    !other.key.mergeWithBelow &&
                    other.top > placed.top &&
                    kotlin.math.abs(other.right - placed.right) < 2f
                }
                if (lower != null) {
                    mergedUpper[placed] = lower
                    mergedLower += lower
                }
            }
        }

        for (placed in keys) {
            if (placed in mergedLower) continue  // drawn as part of the merged pair above
            // A live variant key is drawn accent coloured instead of pressed.
            val isActive = placed.key.flat && placed.key.type == activeType &&
                !(activityOn && placed.key.type == KeyType.VARIANT)
            val lower = mergedUpper[placed]
            val isPressed = placed === pressed || isActive ||
                (lower != null && lower === pressed)
            if (lower != null) {
                drawMergedEnter(canvas, placed, lower, isPressed, enterLabel)
            } else {
                drawKey(canvas, placed, shiftState, isPressed, enterLabel, upperSymbols)
            }
        }
    }

    /**
     * Draws the L-shaped Enter that spans [upper] (narrow, left part) and [lower] (wider).
     * Right edges are aligned; lower extends further left than upper.
     * When widths are equal this degenerates to a plain tall rounded rect.
     */
    private fun drawMergedEnter(
        canvas: Canvas,
        upper: PlacedKey,
        lower: PlacedKey,
        isPressed: Boolean,
        enterLabel: String?,
    ) {
        surfacePaint.color = when {
            isPressed -> theme.pressedSurface
            enterAccent -> theme.accent
            else -> theme.keySurface
        }

        val r = metrics.keyRadius
        val uL = upper.left; val uT = upper.top; val uR = upper.right
        val lL = lower.left; val lT = lower.top;  val lB = lower.bottom

        if (kotlin.math.abs(uL - lL) < 1f) {
            // Same width: draw a simple tall rounded rect
            canvas.drawRoundRect(uL, uT, uR, lB, r, r, surfacePaint)
        } else {
            // L-shape: lower extends further left; right edges aligned (uR ≈ lR = lower.right)
            val path = android.graphics.Path()
            path.moveTo(uL + r, uT)
            path.lineTo(uR - r, uT)
            path.quadTo(uR, uT, uR, uT + r)        // TR outer
            path.lineTo(uR, lB - r)
            path.quadTo(uR, lB, uR - r, lB)        // BR outer
            path.lineTo(lL + r, lB)
            path.quadTo(lL, lB, lL, lB - r)        // BL outer
            path.lineTo(lL, lT + r)
            path.quadTo(lL, lT, lL + r, lT)        // inner concave top-left
            path.lineTo(uL - r, lT)
            path.quadTo(uL, lT, uL, lT - r)        // inner concave top-right
            path.lineTo(uL, uT + r)
            path.quadTo(uL, uT, uL + r, uT)        // TL outer
            path.close()
            canvas.drawPath(path, surfacePaint)
        }

        // Icon centred in the lower (taller) part
        val iconHost = lower.copy(top = lT)
        val label = enterLabel.orEmpty()
        val iconRes = if (label.isNotEmpty()) 0 else upper.key.iconRes
        if (iconRes != 0) {
            drawIcon(canvas, iconHost, iconRes, theme.text, canvas.width)
        } else if (label.isNotEmpty()) {
            drawCornerLabel(canvas, iconHost, label, theme.text, canvas.width)
        }
    }

    private fun drawKey(
        canvas: Canvas,
        placed: PlacedKey,
        shiftState: ShiftState,
        isPressed: Boolean,
        enterLabel: String?,
        upperSymbols: Boolean,
    ) {
        val key = placed.key
        // Toolbar icons float on the background; only a press gives them a surface.
        if (!key.flat || isPressed) drawSurface(canvas, placed, isPressed)
        if (key.type == KeyType.SUGGESTION) {
            drawSuggestion(canvas, placed)
            return
        }

        val foreground = when {
            key.type == KeyType.ENTER && enterAccent -> theme.onAccent
            key.type == KeyType.CAPS_LOCK && shiftState == ShiftState.CAPS_LOCKED -> theme.accent
            key.type == KeyType.VARIANT && activityOn -> theme.accent
            else -> theme.text
        }
        val label = resolveLabel(key.type, placed, shiftState, enterLabel)
        val iconRes = resolveIcon(key.type, key.iconRes, shiftState, label)
        val flick = if (placed === flickKey) flickProgress else 0f

        if (key.top != null) {
            drawTwoSymbols(canvas, placed, key.label, key.top, upperSymbols, LargeLayouts.isNumberRowKey(key), foreground, flick)
        } else if (iconRes != 0) {
            if (key.type == KeyType.VARIANT && activityOn) {
                // Swells from 1.0x to 1.25x with the loudness.
                val scale = 1f + MIC_SWELL * shown.coerceIn(0f, 1f)
                canvas.save()
                canvas.scale(scale, scale, placed.centerX, placed.centerY)
                drawIcon(canvas, placed, iconRes, foreground, canvas.width)
                canvas.restore()
            } else {
                drawIcon(canvas, placed, iconRes, foreground, canvas.width)
            }
        } else if (label.isNotEmpty() && cornered(key.type)) {
            drawCornerLabel(canvas, placed, label, foreground, canvas.width)
        } else if (label.isNotEmpty()) {
            // A letter whose corner symbol is being flicked fades and sinks as the symbol arrives.
            labelPaint.color = if (flick > 0f && key.hint != null) withAlpha(foreground, 1f - flick) else foreground
            val baseSize = if (label.length > 1 || key.isFunctional) metrics.functionalLabelSize else metrics.labelSize
            labelPaint.textSize = fitTextSize(label, baseSize, placed.width)
            // The main label is always vertically centred; the hint sits at the top of the key.
            val baseline = placed.centerY - (labelPaint.descent() + labelPaint.ascent()) / 2f
            canvas.drawText(label, placed.centerX, baseline + flick * placed.height * FLICK_SINK, labelPaint)
        }

        key.hint?.let { hint ->
            hintPaint.textSize = if (hint in GlyphKinds.MARKS) metrics.hintSize * MARK_SCALE else metrics.hintSize
            hintPaint.color = theme.hint
            // A letter hint (`ö` on the `o` key) follows shift; digit hints have no case.
            val shown = if (key.type == KeyType.LETTER && shiftState.isUpper) hint.uppercase(Key.UZ_LOCALE) else hint
            // Tucked into the top right corner, so it stays clear of a capital letter
            // in the middle of the key even on the shorter keys.
            val centred = screenClass != ScreenClass.PHONE && key.type != KeyType.SPACE
            hintPaint.textAlign = if (centred) Paint.Align.CENTER else Paint.Align.RIGHT
            var x = if (centred) placed.centerX else placed.right - metrics.density * HINT_INSET_DP
            // On the space key (tablets) the language code sits in the bottom right corner instead.
            var baseline = if (key.type == KeyType.SPACE) {
                placed.bottom - metrics.density * HINT_TOP_DP * 1.5f
            } else if (hint in GlyphKinds.MARKS) {
                // An apostrophe hangs from the top of its box: hang it from the key's top margin.
                hintPaint.getTextBounds(shown, 0, shown.length, markBounds)
                placed.top + metrics.density * HINT_TOP_DP - markBounds.top
            } else if (centred) {
                // The 11 inch system keyboard draws the digit in the middle above the letter, 14.5 from the key's top.
                placed.top + metrics.density * HINT_CENTER_FROM_TOP_DP + metrics.hintSize * HINT_GLYPH_HEIGHT / 2f
            } else {
                placed.top + metrics.density * HINT_TOP_DP + metrics.hintSize * HINT_GLYPH_HEIGHT
            }
            if (flick > 0f && key.type == KeyType.LETTER) {
                // The corner symbol slides to the middle of the key and grows to a letter's size.
                val size = lerp(hintPaint.textSize, metrics.labelSize, flick)
                hintPaint.textSize = size
                val centreBaseline = placed.centerY - (hintPaint.descent() + hintPaint.ascent()) / 2f
                x = lerp(x, if (centred) placed.centerX else placed.centerX + hintPaint.measureText(shown) / 2f, flick)
                baseline = lerp(baseline, centreBaseline, flick)
                hintPaint.color = withAlpha(lerpColor(theme.hint, foreground, flick), 1f)
            }
            canvas.drawText(shown, x, baseline, hintPaint)
            hintPaint.textAlign = Paint.Align.RIGHT
        }
        if (key.hintIconRes != 0) drawHintIcon(canvas, placed, key.hintIconRes)
    }

    /** A small icon in the key's top right corner, where a text hint would sit. */
    private fun drawHintIcon(canvas: Canvas, placed: PlacedKey, iconRes: Int) {
        val drawable = iconCache.getOrPut(iconRes) {
            requireNotNull(ContextCompat.getDrawable(context, iconRes)) { "missing icon $iconRes" }.mutate()
        }
        drawable.colorFilter = PorterDuffColorFilter(theme.hint, PorterDuff.Mode.SRC_IN)
        val size = (metrics.hintSize * HINT_ICON_SCALE).toInt()
        val right = (placed.right - metrics.density * HINT_INSET_DP).toInt()
        val top = (placed.top + metrics.density * HINT_TOP_DP).toInt()
        drawable.setBounds(right - size, top, right, top + size)
        drawable.draw(canvas)
    }

    /**
     * A word in the toolbar, with a thin line in front of the second and third slot. A word too
     * long for its slot is made smaller, then narrower, and only then cut.
     */
    private fun drawSuggestion(canvas: Canvas, placed: PlacedKey) {
        val key = placed.key
        // The banner while a tool listens (the only suggestion key then): a thin wave beside the text.
        if (activityOn && key.output == "0" && key.weight >= BANNER_MIN_WEIGHT) {
            drawWaveBanner(canvas, placed)
            return
        }
        if (key.output != "0") {
            surfacePaint.color = withAlpha(theme.hint, SEPARATOR_ALPHA)
            val half = placed.height * SEPARATOR_HEIGHT / 2f
            val x = placed.left - metrics.keyGap / 2f
            canvas.drawRect(x - metrics.density / 2f, placed.centerY - half, x + metrics.density / 2f, placed.centerY + half, surfacePaint)
        }
        val available = (placed.width - metrics.keyGap).coerceAtLeast(1f)
        labelPaint.color = theme.text
        labelPaint.isFakeBoldText = key.emphasis
        var size = metrics.labelSize * SUGGESTION_SIZE
        labelPaint.textSize = size
        var width = labelPaint.measureText(key.label)
        if (width > available) {
            size *= maxOf(available / width, SUGGESTION_MIN_SIZE)
            labelPaint.textSize = size
            width = labelPaint.measureText(key.label)
        }
        var label = key.label
        if (width > available) {
            labelPaint.textScaleX = maxOf(available / width, SUGGESTION_MIN_SCALE)
            if (labelPaint.measureText(label) > available) {
                // The end of a long word is what tells two suggestions apart: cut the front.
                val room = available - labelPaint.measureText(ELLIPSIS)
                label = ELLIPSIS + label.takeLast(labelPaint.breakText(label, false, room, null))
            }
        }
        val baseline = placed.centerY - (labelPaint.descent() + labelPaint.ascent()) / 2f
        canvas.drawText(label, placed.centerX, baseline, labelPaint)
        labelPaint.textScaleX = 1f
        labelPaint.isFakeBoldText = false
    }

    /** The wave (accent coloured bars, the newest next to the text) and the banner's text, centred together. */
    private fun drawWaveBanner(canvas: Canvas, placed: PlacedKey) {
        val d = metrics.density
        val barW = 2.5f * d
        val gap = 2f * d
        labelPaint.color = theme.text
        labelPaint.isFakeBoldText = false
        labelPaint.textScaleX = 1f
        labelPaint.textSize = metrics.labelSize * SUGGESTION_SIZE
        val text = placed.key.label
        val textW = labelPaint.measureText(text)
        val wavesW = WAVE_BARS * barW + (WAVE_BARS - 1) * gap
        val spacing = 12f * d
        val left = placed.centerX - (wavesW + spacing + textW) / 2f
        val cy = placed.centerY
        val minH = 2.5f * d
        val maxH = placed.height * WAVE_MAX_HEIGHT
        for (i in 0 until WAVE_BARS) {
            surfacePaint.color = withAlpha(theme.accent, 0.3f + 0.7f * i / (WAVE_BARS - 1))
            val h = minH + (maxH - minH) * waveHistory[i].coerceIn(0f, 1f)
            val x = left + i * (barW + gap)
            canvas.drawRoundRect(x, cy - h / 2f, x + barW, cy + h / 2f, barW / 2f, barW / 2f, surfacePaint)
        }
        val baseline = cy - (labelPaint.descent() + labelPaint.ascent()) / 2f
        canvas.drawText(text, left + wavesW + spacing + textW / 2f, baseline, labelPaint)
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    /** [color] with its alpha scaled by [factor]; integer arithmetic, so nothing is allocated. */
    private fun withAlpha(color: Int, factor: Float): Int {
        val alpha = ((color ushr 24) * factor.coerceIn(0f, 1f)).toInt()
        return (color and 0x00FFFFFF) or (alpha shl 24)
    }

    /** The colour [t] of the way from [from] to [to], channel by channel (no allocation). */
    private fun lerpColor(from: Int, to: Int, t: Float): Int {
        fun channel(shift: Int) = (((from ushr shift) and 0xFF) + ((((to ushr shift) and 0xFF) - ((from ushr shift) and 0xFF)) * t)).toInt() and 0xFF
        return (channel(24) shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }

    /**
     * A two-symbol key of a tablet layout: the [top] symbol above the [bottom] one. The one a tap types
     * is the large one: the bottom symbol, or the top one while Shift waits ([upperSymbols]).
     */
    private fun drawTwoSymbols(canvas: Canvas, placed: PlacedKey, bottom: String, top: String, upperSymbols: Boolean, numberRow: Boolean, color: Int, flick: Float) {
        // Both symbols are drawn the same size, like the system's: smaller in the number row.
        val size = if (numberRow) metrics.numberSymbolSize else metrics.twoSymbolSize
        val bottomIsMark = bottom in GlyphKinds.MARKS
        val topIsMark = top in GlyphKinds.MARKS
        var topSize = size
        var bottomSize = size
        // An apostrophe is a tiny glyph high in its box: draw it larger and in line with the letters.
        if (bottomIsMark) bottomSize *= MARK_SCALE
        if (topIsMark) topSize *= MARK_SCALE
        var topAt = TWO_SYMBOL_TOP_AT
        var bottomAt = TWO_SYMBOL_BOTTOM_AT
        // At rest both are in full colour; a manual Shift dims the lower one.
        var topColor = color
        var bottomColor = if (upperSymbols) theme.hint else color
        if (flick > 0f) {
            // The symbol a flick types slides to the middle of the key; the other fades away from it. Both follow
            // the finger's distance, so dragging back up plays it in reverse.
            if (!upperSymbols) {
                topAt = lerp(TWO_SYMBOL_TOP_AT, 0.5f, flick)
                bottomAt = TWO_SYMBOL_BOTTOM_AT + flick * FLICK_SINK
                bottomColor = withAlpha(bottomColor, 1f - flick)
            } else {
                bottomAt = lerp(TWO_SYMBOL_BOTTOM_AT, 0.5f, flick)
                bottomColor = color
                topAt = TWO_SYMBOL_TOP_AT - flick * FLICK_SINK
                topColor = withAlpha(topColor, 1f - flick)
            }
        }
        labelPaint.isFakeBoldText = topIsMark
        labelPaint.color = topColor
        labelPaint.textSize = topSize
        canvas.drawText(top, placed.centerX, symbolBaseline(top, placed.top + placed.height * topAt, topSize, topIsMark), labelPaint)
        labelPaint.isFakeBoldText = bottomIsMark
        labelPaint.color = bottomColor
        labelPaint.textSize = bottomSize
        canvas.drawText(bottom, placed.centerX, symbolBaseline(bottom, placed.top + placed.height * bottomAt, bottomSize, bottomIsMark), labelPaint)
        labelPaint.isFakeBoldText = false
    }

    private val markBounds = android.graphics.Rect()

    /** Baseline for a symbol centred at [centerY]; an apostrophe hangs from the top of the capital height instead. */
    private fun symbolBaseline(text: String, centerY: Float, size: Float, mark: Boolean): Float {
        if (!mark) return centerY + size * 0.35f
        labelPaint.getTextBounds(text, 0, text.length, markBounds)
        return centerY - size * 0.35f - markBounds.top
    }

    /** Every key has the same colour; only a pressed key and an action enter differ; shift is told apart by its icon. */
    private fun drawSurface(canvas: Canvas, placed: PlacedKey, isPressed: Boolean) {
        val key = placed.key
        surfacePaint.color = when {
            isPressed -> theme.pressedSurface
            key.type == KeyType.ENTER && enterAccent -> theme.accent
            else -> theme.keySurface
        }
        canvas.drawRoundRect(
            placed.left,
            placed.top,
            placed.right,
            placed.bottom,
            metrics.keyRadius,
            metrics.keyRadius,
            surfacePaint,
        )
    }

    /**
     * Resolves the label's draw size via [TextFitter], measuring with [labelPaint]
     * itself (mutated and reused — no allocation per frame) so a long IME action word
     * never spills onto a neighbouring key.
     */
    private fun fitTextSize(label: String, startSize: Float, availableWidth: Float): Float {
        val maxWidth = (availableWidth - metrics.keyGap * LABEL_WIDTH_PADDING).coerceAtLeast(1f)
        val size = TextFitter.fit(
            label = label,
            startSize = startSize,
            availableWidth = maxWidth,
            minSize = MIN_LABEL_SIZE,
            step = LABEL_SIZE_STEP,
        ) { text, candidateSize ->
            labelPaint.textSize = candidateSize
            labelPaint.measureText(text)
        }
        labelPaint.textSize = size
        return size
    }

    private fun resolveLabel(
        type: KeyType,
        placed: PlacedKey,
        shiftState: ShiftState,
        enterLabel: String?,
    ): String = when (type) {
        KeyType.ENTER -> enterLabel.orEmpty()
        KeyType.SPACE -> placed.key.label
        else -> placed.key.displayLabel(shiftState)
    }

    private fun resolveIcon(type: KeyType, declared: Int, shiftState: ShiftState, label: String): Int = when {
        type == KeyType.SHIFT -> when (shiftState) {
            ShiftState.OFF -> R.drawable.ic_key_shift
            ShiftState.SHIFTED -> R.drawable.ic_key_shift_active
            ShiftState.CAPS_LOCKED -> R.drawable.ic_key_caps_lock
        }
        type == KeyType.ENTER && label.isNotEmpty() -> 0
        else -> declared
    }

    private fun cornered(type: KeyType): Boolean = screenClass != ScreenClass.PHONE && when (type) {
        KeyType.TAB, KeyType.CAPS_LOCK, KeyType.LANGUAGE, KeyType.SHIFT, KeyType.BACKSPACE, KeyType.ENTER,
        KeyType.HIDE_KEYBOARD, KeyType.GLOBE, KeyType.SYMBOLS, KeyType.EMOJI_PICKER, KeyType.CLIPBOARD, KeyType.VARIANT -> true
        else -> false
    }

    /** Distance from the side edge of the cap to the glyph and from the bottom edge to its centre (dp), measured on the system keyboard. */
    private fun cornerInset(): Float = metrics.density * if (screenClass == ScreenClass.LARGE) 14f else 7.5f
    private fun cornerBottom(): Float = metrics.density * if (screenClass == ScreenClass.LARGE) 18.5f else 13f

    /** A short title (`UZ`, `?123`, `Go`) in the bottom corner nearest the edge of the keyboard. */
    private fun drawCornerLabel(canvas: Canvas, placed: PlacedKey, label: String, color: Int, canvasWidth: Int) {
        val onLeft = placed.centerX < canvasWidth / 2f
        labelPaint.color = color
        labelPaint.textSize = fitTextSize(label, metrics.functionalLabelSize, placed.width - cornerInset())
        labelPaint.textAlign = if (onLeft) Paint.Align.LEFT else Paint.Align.RIGHT
        val x = if (onLeft) placed.left + cornerInset() else placed.right - cornerInset()
        val baseline = placed.bottom - cornerBottom() - (labelPaint.descent() + labelPaint.ascent()) / 2f
        canvas.drawText(label, x, baseline, labelPaint)
        labelPaint.textAlign = Paint.Align.CENTER
    }

    private fun drawIcon(canvas: Canvas, placed: PlacedKey, iconRes: Int, tint: Int, canvasWidth: Int) {
        val drawable = iconCache.getOrPut(iconRes) {
            requireNotNull(ContextCompat.getDrawable(context, iconRes)) { "missing icon $iconRes" }.mutate()
        }
        drawable.colorFilter = PorterDuffColorFilter(tint, PorterDuff.Mode.SRC_IN)
        val half = (metrics.iconSize / 2f).toInt()
        var cx = placed.centerX.toInt()
        var cy = placed.centerY.toInt()
        if (cornered(placed.key.type)) {
            cx = (if (placed.centerX < canvasWidth / 2f) placed.left + cornerInset() + half else placed.right - cornerInset() - half).toInt()
            cy = (placed.bottom - cornerBottom()).toInt()
        }
        drawable.setBounds(cx - half, cy - half, cx + half, cy + half)
        drawable.draw(canvas)
    }

    private companion object {
        const val MARK_SCALE = 1.7f

        /** The listening wave and the variant key's swell. */
        const val WAVE_BARS = 24
        const val WAVE_MAX_HEIGHT = 0.62f
        const val MIC_SWELL = 0.25f
        const val ATTACK = 0.55f
        const val RELEASE = 0.25f
        const val BANNER_MIN_WEIGHT = 9f

        /** A suggestion's text size and how far it may shrink and narrow, as shares. */
        const val SUGGESTION_SIZE = 0.8f
        const val SUGGESTION_MIN_SIZE = 0.75f
        const val SUGGESTION_MIN_SCALE = 0.8f
        const val SEPARATOR_HEIGHT = 0.5f
        const val SEPARATOR_ALPHA = 0.5f
        const val ELLIPSIS = "…"

        /** Where the middle of the top and of the bottom symbol sit, as shares of the key height. */
        const val TWO_SYMBOL_TOP_AT = 0.3f
        const val TWO_SYMBOL_BOTTOM_AT = 0.7f

        /** How far (as a share of the key height) the symbol that a flick leaves behind sinks while it fades. */
        const val FLICK_SINK = 0.25f

        /** Space between the superscript hint and the key's right and top edges, in dp. */
        const val HINT_INSET_DP = 4f

        /** The microphone hint on the comma, as a share of the hint text size. */
        const val HINT_ICON_SCALE = 1.15f
        const val HINT_TOP_DP = 3.5f

        /** Centre of the digit over a letter of the 11 inch layout, from the key's top (dp). */
        const val HINT_CENTER_FROM_TOP_DP = 14.5f

        /** Height of a digit or capital in the hint, as a share of its text size. */
        const val HINT_GLYPH_HEIGHT = 0.72f

        /** Horizontal breathing room (in key-gap units) reserved on each side of a label. */
        const val LABEL_WIDTH_PADDING = 2f

        /** Never shrink a label below this, in sp — it would stop being legible. */
        const val MIN_LABEL_SIZE = 9f

        /** How much the label shrinks per fitting iteration, in sp. */
        const val LABEL_SIZE_STEP = 0.5f
    }
}
