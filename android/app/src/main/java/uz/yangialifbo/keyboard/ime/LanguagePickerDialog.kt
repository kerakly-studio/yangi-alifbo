package uz.yangialifbo.keyboard.ime

import android.app.Dialog
import android.content.Context
import android.view.View
import android.view.WindowManager
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.view.ContextThemeWrapper
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.model.KeyboardLanguage

/**
 * The list the globe key opens on a long press: the languages the user enabled, plus a
 * last entry handing over to the system's own keyboard picker.
 *
 * An input method has no activity, so the dialog is attached to the input view's window
 * token — the same trick AOSP's own keyboard uses.
 */
object LanguagePickerDialog {

    /**
     * @param anchor the input view, whose window token the dialog is attached to.
     * @param enabled languages shown, in the user's own order.
     * @param active pre-selected row.
     * @param onLanguage invoked with the chosen language.
     * @param onSystemPicker invoked for the "other keyboard" row.
     * @return the shown dialog, so the caller can dismiss it when input ends.
     */
    fun show(
        context: Context,
        anchor: View,
        enabled: List<KeyboardLanguage>,
        active: KeyboardLanguage,
        onLanguage: (KeyboardLanguage) -> Unit,
        onSystemPicker: () -> Unit,
    ): Dialog? {
        val token = anchor.windowToken ?: return null
        val themed = ContextThemeWrapper(context, R.style.Theme_YangiAlifbo_Dialog)
        val labels = enabled.map { context.getString(it.titleRes) } +
            context.getString(R.string.language_other_keyboard)
        val checked = enabled.indexOf(active)

        val dialog = AlertDialog.Builder(themed)
            .setTitle(R.string.language_picker_title)
            .setSingleChoiceItems(labels.toTypedArray(), checked) { shown, which ->
                shown.dismiss()
                if (which in enabled.indices) onLanguage(enabled[which]) else onSystemPicker()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .create()

        val window = dialog.window ?: return null
        window.attributes = window.attributes.apply {
            this.token = token
            type = WindowManager.LayoutParams.TYPE_APPLICATION_ATTACHED_DIALOG
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
        dialog.show()
        return dialog
    }
}
