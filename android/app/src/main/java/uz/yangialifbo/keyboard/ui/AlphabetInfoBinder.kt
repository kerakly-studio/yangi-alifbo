package uz.yangialifbo.keyboard.ui

import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.model.UzAlphabet

/**
 * Fills the "about the new alphabet" card straight from [UzAlphabet], so the host app
 * can never drift from the table the keyboard actually types.
 */
object AlphabetInfoBinder {

    /** Writes the alphabet line and the old -> new rows into the given views. */
    fun bind(lettersText: TextView, mappingContainer: LinearLayout) {
        lettersText.text = buildString {
            append(UzAlphabet.LETTERS.joinToString(separator = " ") { it.uppercase() })
            append("  ")
            append(UzAlphabet.TUTUQ)
        }
        mappingContainer.removeAllViews()
        val context = mappingContainer.context
        for ((old, new) in UzAlphabet.OLD_TO_NEW) {
            val row = TextView(context).apply {
                text = context.getString(R.string.alphabet_mapping_row, old, new)
                textSize = ROW_TEXT_SP
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
            }
            mappingContainer.addView(row)
        }
    }

    private const val ROW_TEXT_SP = 16f
}
