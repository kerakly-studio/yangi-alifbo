package uz.yangialifbo.keyboard.ui

import android.view.View
import androidx.annotation.StringRes
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.adaptive.KeyboardFiles
import uz.yangialifbo.keyboard.clipboard.ClipboardStore
import uz.yangialifbo.keyboard.databinding.ViewDataSettingsBinding
import uz.yangialifbo.keyboard.settings.KeyboardPrefs
import java.io.File

/** The "Ma'lumotlar" group: forgetting the learned words and the clipboard history, after a confirmation. */
object DataSettingsBinder {

    fun bind(binding: ViewDataSettingsBinding, prefs: KeyboardPrefs) {
        val context = binding.root.context
        SummaryRowBinder.bind(
            binding = binding.clearWordsRow,
            iconRes = R.drawable.ic_setting_cleaning_services,
            titleRes = R.string.typing_clear_words,
            value = null,
            opensScreen = false,
        ) {
            confirm(binding.root, R.string.clear_words_confirm_title, R.string.clear_words_confirm_body, R.string.typing_words_cleared) {
                File(context.filesDir, KeyboardFiles.WORDS).delete()
                File(context.filesDir, KeyboardFiles.PAIRS).delete()
                // A running keyboard holds the words in memory and must drop them too.
                prefs.requestClearLearnedWords()
            }
        }
        SummaryRowBinder.bind(
            binding = binding.clearClipboardRow,
            iconRes = R.drawable.ic_setting_content_paste,
            titleRes = R.string.clipboard_clear,
            value = context.getString(R.string.clipboard_settings_summary),
            opensScreen = false,
        ) {
            confirm(binding.root, R.string.clear_clipboard_confirm_title, R.string.clear_clipboard_confirm_body, R.string.clipboard_cleared) {
                ClipboardStore.shared(File(context.filesDir, ClipboardStore.FILE_NAME)).clear()
            }
        }
    }

    /** Asks first, since neither can be undone; a short [doneRes] note follows once [clear] has run. */
    private fun confirm(
        anchor: View,
        @StringRes titleRes: Int,
        @StringRes bodyRes: Int,
        @StringRes doneRes: Int,
        clear: () -> Unit,
    ) {
        MaterialAlertDialogBuilder(anchor.context)
            .setTitle(titleRes)
            .setMessage(bodyRes)
            .setNegativeButton(R.string.clear_confirm_cancel, null)
            .setPositiveButton(R.string.clear_confirm_action) { _, _ ->
                clear()
                Snackbar.make(anchor, doneRes, Snackbar.LENGTH_SHORT).show()
            }
            .show()
    }
}
