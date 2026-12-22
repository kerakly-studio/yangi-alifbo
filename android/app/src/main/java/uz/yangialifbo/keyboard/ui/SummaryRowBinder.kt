package uz.yangialifbo.keyboard.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import uz.yangialifbo.keyboard.databinding.ItemSummaryRowBinding

/**
 * One tappable line of a settings group: icon, title, the choice in force under it, and a
 * chevron when the tap opens a screen of its own. The whole section behind it collapses
 * into this line, so the home screen stays short no matter how many options exist.
 */
object SummaryRowBinder {

    /**
     * @param value the choice in force; null hides the second line.
     * @param opensScreen false for a line that acts in place: no chevron.
     */
    fun bind(
        binding: ItemSummaryRowBinding,
        @DrawableRes iconRes: Int,
        @StringRes titleRes: Int,
        value: String?,
        opensScreen: Boolean = true,
        onClick: () -> Unit,
    ) {
        binding.rowIcon.setImageResource(iconRes)
        binding.rowTitle.setText(titleRes)
        binding.rowValue.text = value
        binding.rowValue.isVisible = !value.isNullOrEmpty()
        binding.rowChevron.isVisible = opensScreen
        binding.root.setOnClickListener { onClick() }
    }
}
