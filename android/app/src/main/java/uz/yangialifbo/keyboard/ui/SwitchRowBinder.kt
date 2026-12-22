package uz.yangialifbo.keyboard.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import uz.yangialifbo.keyboard.databinding.ItemSwitchRowBinding

/** One on/off line of a settings group; a tap anywhere on the line flips the switch. */
object SwitchRowBinder {

    /** Alpha of the icon and title while the switch cannot be used. */
    private const val DISABLED_ALPHA = 0.38f

    /** Shows [checked] without calling [onChange]; later flips by the user call it. */
    fun bind(
        binding: ItemSwitchRowBinding,
        @DrawableRes iconRes: Int,
        @StringRes titleRes: Int,
        checked: Boolean,
        onChange: (Boolean) -> Unit,
    ) {
        binding.rowIcon.setImageResource(iconRes)
        binding.rowTitle.setText(titleRes)
        binding.rowSwitch.contentDescription = binding.rowTitle.text
        binding.rowSwitch.setOnCheckedChangeListener(null)
        binding.rowSwitch.isChecked = checked
        binding.rowSwitch.setOnCheckedChangeListener { _, isChecked -> onChange(isChecked) }
        binding.root.setOnClickListener { binding.rowSwitch.toggle() }
    }

    /** Greys the line out and stops both the line and the switch from reacting. */
    fun setAvailable(binding: ItemSwitchRowBinding, available: Boolean) {
        binding.root.isEnabled = available
        binding.rowSwitch.isEnabled = available
        val alpha = if (available) 1f else DISABLED_ALPHA
        binding.rowIcon.alpha = alpha
        binding.rowTitle.alpha = alpha
    }
}
