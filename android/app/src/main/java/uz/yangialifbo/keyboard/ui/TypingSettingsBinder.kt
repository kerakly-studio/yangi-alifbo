package uz.yangialifbo.keyboard.ui

import androidx.core.view.isVisible
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.databinding.ViewTypingSettingsBinding
import uz.yangialifbo.keyboard.settings.KeyboardPrefs
import uz.yangialifbo.keyboard.voice.VoicePrefs
import uz.yangialifbo.keyboard.voice.VoiceSettingsActivity

/** The "Yozish" group: suggestions and automatic replacement. The arrangement is picked in [LayoutActivity]. */
object TypingSettingsBinder {

    fun bind(binding: ViewTypingSettingsBinding, prefs: KeyboardPrefs) {
        SwitchRowBinder.bind(
            binding.suggestionsRow, R.drawable.ic_setting_auto_awesome, R.string.typing_suggestions,
            prefs.suggestionsEnabled,
        ) { checked ->
            prefs.suggestionsEnabled = checked
            showAutoCorrectAvailability(binding, checked)
        }
        SwitchRowBinder.bind(
            binding.autoCorrectRow, R.drawable.ic_setting_autorenew, R.string.typing_autocorrect,
            prefs.autoCorrectEnabled,
        ) { checked -> prefs.autoCorrectEnabled = checked }
        binding.autoCorrectRow.rowSummary.setText(R.string.typing_autocorrect_needs_suggestions)
        showAutoCorrectAvailability(binding, prefs.suggestionsEnabled)
        val context = binding.root.context
        val count = uz.yangialifbo.keyboard.suggest.AbbreviationStore.shared(context).also { it.reloadIfChanged() }.size
        SummaryRowBinder.bind(
            binding = binding.abbreviationsRow,
            iconRes = R.drawable.ic_setting_edit_note,
            titleRes = R.string.typing_abbreviations,
            value = count.toString(),
        ) { context.startActivity(android.content.Intent(context, AbbreviationsActivity::class.java)) }
        SummaryRowBinder.bind(
            binding = binding.voiceRow,
            iconRes = R.drawable.ic_setting_mic,
            titleRes = R.string.voice_row_title,
            value = context.getString(if (VoicePrefs.micKeyAvailable(context)) R.string.voice_row_on else R.string.voice_row_off),
        ) { context.startActivity(android.content.Intent(context, VoiceSettingsActivity::class.java)) }
    }

    private fun showAutoCorrectAvailability(binding: ViewTypingSettingsBinding, available: Boolean) {
        SwitchRowBinder.setAvailable(binding.autoCorrectRow, available)
        binding.autoCorrectRow.rowSummary.isVisible = !available
    }
}
