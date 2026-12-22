package uz.yangialifbo.keyboard.ui

import android.content.Context
import android.provider.Settings
import android.view.inputmethod.InputMethodManager

/** Reads whether the IME is enabled in system settings and whether it is the active one. */
object KeyboardStatus {

    /** True once the user ticked "Yangi alifbo" in the system input method list. */
    fun isEnabled(context: Context): Boolean {
        val manager = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            ?: return false
        return manager.enabledInputMethodList.any { it.packageName == context.packageName }
    }

    /** True when our IME is the one currently selected for input. */
    fun isActive(context: Context): Boolean {
        val current = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.DEFAULT_INPUT_METHOD,
        )
        return current?.startsWith(context.packageName) == true
    }

    /** The extra values of our subtypes the user turned on in the system settings. */
    fun enabledSubtypeExtras(context: Context): List<String?> {
        val manager = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager ?: return emptyList()
        val info = manager.enabledInputMethodList.firstOrNull { it.packageName == context.packageName } ?: return emptyList()
        return manager.getEnabledInputMethodSubtypeList(info, false).map { it.extraValue }
    }

    /** The system screen where the keyboard's subtypes are ticked, falling back to the keyboard list. */
    fun subtypeSettingsIntent(context: Context): android.content.Intent {
        val manager = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val id = manager?.inputMethodList?.firstOrNull { it.packageName == context.packageName }?.id
        return android.content.Intent(Settings.ACTION_INPUT_METHOD_SUBTYPE_SETTINGS)
            .putExtra(Settings.EXTRA_INPUT_METHOD_ID, id)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
