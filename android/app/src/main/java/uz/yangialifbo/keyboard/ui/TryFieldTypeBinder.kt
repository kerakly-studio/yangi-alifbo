package uz.yangialifbo.keyboard.ui

import android.content.Context
import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.appcompat.widget.PopupMenu
import androidx.annotation.StringRes
import uz.yangialifbo.keyboard.R

/**
 * Test aid on the try field: a small button opening a menu that switches the field's input type and
 * editor action, so every keyboard mode (period and URL keys, e-mail `@`, the number
 * pads, the blue action enter, no auto-capitals in a password) can be tried on one
 * screen. Shown in debug builds only.
 */
object TryFieldTypeBinder {

    /** One entry of the menu: what the field asks of the keyboard. */
    enum class FieldType(@StringRes val label: Int, val inputType: Int, val imeOptions: Int) {
        TEXT(
            R.string.try_type_text,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE,
            EditorInfo.IME_ACTION_DONE,
        ),
        MESSAGE(
            R.string.try_type_message,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE,
            EditorInfo.IME_ACTION_SEND,
        ),
        SEARCH(
            R.string.try_type_search,
            InputType.TYPE_CLASS_TEXT,
            EditorInfo.IME_ACTION_SEARCH,
        ),
        URL(
            R.string.try_type_url,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI,
            EditorInfo.IME_ACTION_GO,
        ),
        EMAIL(
            R.string.try_type_email,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            EditorInfo.IME_ACTION_NEXT,
        ),
        PASSWORD(
            R.string.try_type_password,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            EditorInfo.IME_ACTION_DONE,
        ),
        NUMBER(
            R.string.try_type_number,
            InputType.TYPE_CLASS_NUMBER,
            EditorInfo.IME_ACTION_DONE,
        ),
        DECIMAL(
            R.string.try_type_decimal,
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED,
            EditorInfo.IME_ACTION_DONE,
        ),
        PHONE(
            R.string.try_type_phone,
            InputType.TYPE_CLASS_PHONE,
            EditorInfo.IME_ACTION_DONE,
        ),
        ;

        val isMultiLine: Boolean get() = inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE != 0
    }

    /**
     * @param button the small button at the end of the field; hidden unless [enabled].
     * @param enabled debug builds only: a release build has just the plain text field.
     */
    fun bind(button: View, field: EditText, enabled: Boolean) {
        button.visibility = if (enabled) View.VISIBLE else View.GONE
        if (!enabled) return
        var current = FieldType.TEXT
        // The XML already describes the plain text field; only the placeholder names the type.
        showType(field, current)
        button.setOnClickListener {
            val menu = PopupMenu(button.context, button)
            FieldType.entries.forEachIndexed { index, type ->
                menu.menu.add(GROUP, index, index, type.label).isChecked = type == current
            }
            menu.menu.setGroupCheckable(GROUP, true, true)
            menu.setOnMenuItemClickListener { item ->
                current = FieldType.entries[item.itemId]
                apply(field, current)
                true
            }
            menu.show()
        }
    }

    /** The placeholder carries the type in force: "Shu yerda yozib ko'ring · Matn". */
    private fun showType(field: EditText, type: FieldType) {
        val context = field.context
        field.hint = context.getString(R.string.try_hint_typed, context.getString(R.string.try_hint), context.getString(type.label))
    }

    /** Re-types [field] and restarts the keyboard on it, so it shows the new mode at once. */
    private fun apply(field: EditText, type: FieldType) {
        field.text?.clear()
        field.inputType = type.inputType
        field.imeOptions = type.imeOptions
        field.maxLines = if (type.isMultiLine) MULTI_LINE_MAX else 1
        showType(field, type)
        field.requestFocus()
        val imm = field.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.restartInput(field)
        imm?.showSoftInput(field, InputMethodManager.SHOW_IMPLICIT)
    }

    /** The plain text field wraps to this many lines, as in `view_try.xml`. */
    private const val MULTI_LINE_MAX = 2
    private const val GROUP = 1
}
