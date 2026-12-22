package uz.yangialifbo.keyboard.ui

import android.view.LayoutInflater
import android.widget.LinearLayout
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.databinding.ItemLayoutVariantBinding
import uz.yangialifbo.keyboard.ime.KeyboardTheme
import uz.yangialifbo.keyboard.model.LayoutVariant

/**
 * Builds the layout picker: one selectable card per [LayoutVariant], each carrying a
 * miniature [LayoutPreviewView] of the rows it actually types.
 */
object LayoutVariantBinder {

    /**
     * Fills [container] with one card per variant, in declaration order.
     *
     * @param selected the variant currently stored in `layout_variant`.
     * @param theme palette the previews are drawn with.
     * @param onSelected invoked with the tapped variant; the caller persists it and
     *   re-binds so the selection marker follows.
     */
    fun bind(
        container: LinearLayout,
        selected: LayoutVariant,
        theme: KeyboardTheme,
        onSelected: (LayoutVariant) -> Unit,
    ) {
        container.removeAllViews()
        val inflater = LayoutInflater.from(container.context)
        for (variant in LayoutVariant.entries) {
            val item = ItemLayoutVariantBinding.inflate(inflater, container, false)
            val hintRes = if (variant.hasWc) R.string.variant_hint_wc else R.string.variant_hint_no_wc
            item.variantTitle.setText(variant.titleRes)
            item.variantDescription.text = container.context.getString(variant.descriptionRes) +
                System.lineSeparator() + container.context.getString(hintRes)
            item.variantPreview.theme = theme
            item.variantPreview.variant = variant
            val isSelected = variant == selected
            item.variantRadio.isChecked = isSelected
            item.variantCard.isChecked = isSelected
            item.variantCard.setOnClickListener { onSelected(variant) }
            container.addView(item.root)
        }
    }
}
