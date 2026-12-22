package uz.yangialifbo.keyboard.ui

import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.databinding.ViewQuickSettingsBinding
import uz.yangialifbo.keyboard.settings.KeyboardPrefs

/** The "Sezish" group: the three everyday toggles that need no explanation and no sheet. */
object QuickSettingsBinder {

    fun bind(binding: ViewQuickSettingsBinding, prefs: KeyboardPrefs) {
        SwitchRowBinder.bind(binding.hapticsRow, R.drawable.ic_setting_vibration, R.string.settings_haptics, prefs.hapticsEnabled) {
            prefs.hapticsEnabled = it
        }
        SwitchRowBinder.bind(binding.soundRow, R.drawable.ic_setting_volume_up, R.string.settings_sound, prefs.soundEnabled) {
            prefs.soundEnabled = it
        }
        SwitchRowBinder.bind(binding.numberRowRow, R.drawable.ic_setting_pin, R.string.settings_number_row, prefs.numberRowEnabled) {
            prefs.numberRowEnabled = it
        }
    }
}
