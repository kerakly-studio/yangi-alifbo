package uz.yangialifbo.keyboard.ime

import android.content.Context
import android.util.TypedValue
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.model.KeyboardLayout
import uz.yangialifbo.keyboard.model.ScreenClass
import uz.yangialifbo.keyboard.settings.KeyboardHeight

/**
 * All density independent sizes of the keyboard, resolved once per configuration and
 * per [KeyboardHeight] preset. Every preset has `-land` and `-sw600dp` overrides, so
 * rows shrink where vertical room is scarce.
 */
class KeyboardMetrics(
    context: Context,
    height: KeyboardHeight = KeyboardHeight.DEFAULT,
    screen: ScreenClass = ScreenClass.PHONE,
) {

    private val res = context.resources
    private val tablet: TabletSizing? = TabletSizing.of(screen)
    private val dp = res.displayMetrics.density
    private fun sp(value: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, res.displayMetrics)

    /**
     * Height of a single key row (the pitch from one row to the next), from the chosen preset. On a tablet it
     * is the system keyboard's key height plus the gap, scaled by the preset against its normal one.
     */
    val rowHeight: Float = tablet?.let {
        (it.keyHeight + it.rowGap) * dp * res.getDimension(height.dimenRes) / res.getDimension(R.dimen.kb_row_height_normal)
    } ?: res.getDimension(height.dimenRes)

    /** Gap between two neighbouring keys of a row, split evenly on both sides. */
    val keyGap: Float = tablet?.let { it.keyGap * dp } ?: res.getDimension(R.dimen.kb_key_gap)

    /**
     * Gap between two key rows, split evenly above and below each key. Wider than
     * [keyGap] so the keys are not tall bars. The toolbar, a lower row, keeps [keyGap].
     */
    val rowGap: Float = tablet?.let { it.rowGap * dp } ?: res.getDimension(R.dimen.kb_row_gap)

    /** Corner radius of a key. */
    val keyRadius: Float = res.getDimension(R.dimen.kb_key_radius)

    /**
     * Horizontal inset of the key rows. On a curved screen the outermost column used to
     * sit on the bevel where a finger cannot reach it; the keys move in, while their
     * touch areas keep running out to the edge.
     */
    val sidePadding: Float = tablet?.let { it.sidePadding * dp } ?: res.getDimension(R.dimen.kb_side_padding)

    /** How much of the system gesture strip the keys step aside for. */
    val gestureNudge: Float = res.getDimension(R.dimen.kb_gesture_nudge)

    /** Ceiling on the cutout / gesture inset, so an odd device cannot crush the keys. */
    val maxEdgeInset: Float = res.getDimension(R.dimen.kb_max_edge_inset)

    /** Vertical padding above the first and below the last row. */
    val verticalPadding: Float = tablet?.let { it.verticalPadding * dp } ?: res.getDimension(R.dimen.kb_vertical_padding)

    /** Letter label size. */
    val labelSize: Float = tablet?.let { sp(it.letterFont) } ?: res.getDimension(R.dimen.kb_label_size)

    /** Label size of the multi-character functional keys (`?123`, `ABC`, `UZ`). */
    val functionalLabelSize: Float = tablet?.let { sp(it.functionalFont) } ?: res.getDimension(R.dimen.kb_functional_label_size)

    /** Superscript digit hint size. */
    val hintSize: Float = tablet?.let { sp(it.hintFont) } ?: res.getDimension(R.dimen.kb_hint_size)

    /** Size of both symbols of a number row key, and of a letter row's two-symbol key (tablets). */
    val numberSymbolSize: Float = sp(TabletSizing.of(ScreenClass.LARGE)!!.numberFont)
    val twoSymbolSize: Float = sp(TabletSizing.of(ScreenClass.LARGE)!!.symbolFont)

    /** Side of the square a key icon is drawn into. */
    val iconSize: Float = res.getDimension(R.dimen.kb_icon_size)

    /** Horizontal travel on the space bar that moves the caret by one character. */
    val cursorStep: Float = res.getDimension(R.dimen.kb_cursor_step)

    /** Horizontal travel on the backspace key that deletes one word. */
    val wordDeleteStep: Float = res.getDimension(R.dimen.kb_word_delete_step)

    /** Widest a cell of a long-press palette gets; only a tablet's wide keys reach it. */
    val popupCellMax: Float = res.getDimension(R.dimen.kb_popup_cell_max)

    /** Screen density, used by the gesture handler for its own slop values. */
    val density: Float = res.displayMetrics.density

    /** Total height needed to draw [layout], toolbar included. */
    fun heightFor(layout: KeyboardLayout): Int = (layout.heightUnits * rowHeight + verticalPadding * 2).toInt()
}
