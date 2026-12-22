package uz.yangialifbo.keyboard.ui

import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.databinding.ItemLanguageBinding
import uz.yangialifbo.keyboard.model.KeyboardLanguage
import uz.yangialifbo.keyboard.model.Languages

/**
 * The language list: the enabled ones first, in the order the globe key rotates through
 * them, then the whole catalogue. A search box keeps a list of this length usable, and
 * every row carries the language's own name in its own script.
 *
 * The last enabled language cannot be switched off; a keyboard with no language is not
 * a state the user can recover from while typing.
 */
object LanguageSectionBinder {

    /**
     * @param query filters by either name; blank shows everything.
     * @param onChanged receives the new ordered enabled list.
     * @param onRejected called when the user tries to disable the last language.
     */
    fun bind(
        container: LinearLayout,
        enabled: List<KeyboardLanguage>,
        query: String = "",
        onChanged: (List<KeyboardLanguage>) -> Unit,
        onRejected: () -> Unit,
    ) {
        container.removeAllViews()
        val inflater = LayoutInflater.from(container.context)
        val needle = query.trim().lowercase()
        val matches = { language: KeyboardLanguage ->
            needle.isEmpty() ||
                language.nativeName.lowercase().contains(needle) ||
                localized(container, language).lowercase().contains(needle) ||
                language.id.contains(needle)
        }
        val shownEnabled = enabled.filter(matches)
        val rest = Languages.ALL.filterNot { it in enabled }.filter(matches)
            .sortedBy { localized(container, it) }

        if (shownEnabled.isEmpty() && rest.isEmpty()) {
            container.addView(heading(container, R.string.language_none_found))
            return
        }
        if (shownEnabled.isNotEmpty()) {
            container.addView(heading(container, R.string.language_section_enabled))
            for (language in shownEnabled) {
                container.addView(row(container, inflater, language, enabled, onChanged, onRejected))
            }
        }
        if (rest.isNotEmpty()) {
            container.addView(heading(container, R.string.language_section_all))
            for (language in rest) {
                container.addView(row(container, inflater, language, enabled, onChanged, onRejected))
            }
        }
    }

    private fun row(
        container: LinearLayout,
        inflater: LayoutInflater,
        language: KeyboardLanguage,
        enabled: List<KeyboardLanguage>,
        onChanged: (List<KeyboardLanguage>) -> Unit,
        onRejected: () -> Unit,
    ): View {
        val item = ItemLanguageBinding.inflate(inflater, container, false)
        val index = enabled.indexOf(language)
        val isEnabled = index >= 0
        val title = localized(container, language)
        item.languageTitle.text = title
        item.languageNative.text = language.nativeName
        item.languageNative.visibility = if (title == language.nativeName) View.GONE else View.VISIBLE
        item.languageSwitch.setOnCheckedChangeListener(null)
        item.languageSwitch.isChecked = isEnabled
        item.languageUp.visibility = arrowVisibility(isEnabled && index > 0)
        item.languageDown.visibility = arrowVisibility(isEnabled && index < enabled.lastIndex)

        item.languageSwitch.setOnCheckedChangeListener { _, checked ->
            when {
                checked -> onChanged(enabled + language)
                enabled.size > 1 -> onChanged(enabled - language)
                else -> {
                    item.languageSwitch.isChecked = true
                    onRejected()
                }
            }
        }
        item.languageUp.setOnClickListener { onChanged(enabled.swapped(index, index - 1)) }
        item.languageDown.setOnClickListener { onChanged(enabled.swapped(index, index + 1)) }
        return item.root
    }

    /** The app's own name for a language, or its endonym when it ships none. */
    private fun localized(container: LinearLayout, language: KeyboardLanguage): String =
        if (language.titleRes != 0) container.context.getString(language.titleRes) else language.nativeName

    private fun heading(container: LinearLayout, textRes: Int): TextView =
        TextView(container.context).apply {
            setText(textRes)
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleSmall)
            setPadding(0, container.resources.displayMetrics.density.toInt() * HEADING_TOP_DP, 0, 0)
        }

    /** Arrows keep their slot when unusable, so the rows never jump sideways. */
    private fun arrowVisibility(usable: Boolean) = if (usable) View.VISIBLE else View.INVISIBLE

    private fun List<KeyboardLanguage>.swapped(from: Int, to: Int): List<KeyboardLanguage> {
        if (from !in indices || to !in indices) return this
        return toMutableList().apply {
            val moved = removeAt(from)
            add(to, moved)
        }
    }

    private const val HEADING_TOP_DP = 12
}
