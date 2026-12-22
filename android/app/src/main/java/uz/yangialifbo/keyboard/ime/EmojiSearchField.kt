package uz.yangialifbo.keyboard.ime

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import uz.yangialifbo.keyboard.R

/**
 * The rounded field with a magnifying glass: the way into the emoji search at the top of the
 * panel, and what shows the query once the search is open. One look, so it stays in place.
 */
object EmojiSearchField {

    private const val MARGIN_DP = 3
    private const val PADDING_DP = 12
    private const val ICON_DP = 18
    private const val TEXT_SP = 16f

    fun create(context: Context): TextView = TextView(context).apply {
        val density = resources.displayMetrics.density
        gravity = Gravity.CENTER_VERTICAL
        setSingleLine()
        // The end of a long query is what is being typed.
        ellipsize = TextUtils.TruncateAt.START
        textSize = TEXT_SP
        setPadding((PADDING_DP * density).toInt(), 0, (PADDING_DP * density).toInt(), 0)
        val icon = context.getDrawable(R.drawable.ic_search)?.mutate()
        val size = (ICON_DP * density).toInt()
        icon?.setBounds(0, 0, size, size)
        setCompoundDrawablesRelative(icon, null, null, null)
        compoundDrawablePadding = (PADDING_DP * density / 2).toInt()
    }

    /** [params] with the field's height and margins, in a row [PanelMetrics.EMOJI_FIELD_DP] tall. */
    fun params(context: Context, params: LinearLayout.LayoutParams, startDp: Int, endDp: Int): LinearLayout.LayoutParams {
        val density = context.resources.displayMetrics.density
        val vertical = (MARGIN_DP * density).toInt()
        params.height = ((PanelMetrics.EMOJI_FIELD_DP - 2 * MARGIN_DP) * density).toInt()
        params.setMargins((startDp * density).toInt(), vertical, (endDp * density).toInt(), vertical)
        return params
    }

    fun paint(field: TextView, theme: KeyboardTheme) {
        field.background = GradientDrawable().apply {
            cornerRadius = 10 * field.resources.displayMetrics.density
            setColor(theme.functionalSurface)
        }
        field.compoundDrawablesRelative[0]?.setTint(theme.hint)
    }
}
