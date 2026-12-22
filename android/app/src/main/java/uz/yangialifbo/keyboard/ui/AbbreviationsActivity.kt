package uz.yangialifbo.keyboard.ui

import android.os.Bundle
import android.view.LayoutInflater
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.google.android.material.color.DynamicColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.divider.MaterialDivider
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.databinding.ActivityAbbreviationsBinding
import uz.yangialifbo.keyboard.databinding.DialogAbbreviationBinding
import uz.yangialifbo.keyboard.databinding.ItemAbbreviationBinding
import uz.yangialifbo.keyboard.suggest.Abbreviation
import uz.yangialifbo.keyboard.suggest.AbbreviationStore
import uz.yangialifbo.keyboard.suggest.AbbreviationStore.Companion.Problem

/** The user's shortcuts: a list, a button to add one, a tap to edit, a long press to delete (after asking). */
class AbbreviationsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAbbreviationsBinding
    private lateinit var store: AbbreviationStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DynamicColors.applyToActivityIfAvailable(this)
        store = AbbreviationStore.shared(this)
        binding = ActivityAbbreviationsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.addButton.setOnClickListener { edit(null) }
        render()
    }

    private fun render() {
        store.reloadIfChanged()
        val items = store.all()
        binding.emptyState.isVisible = items.isEmpty()
        binding.listCard.isVisible = items.isNotEmpty()
        binding.hint.isVisible = items.isNotEmpty()
        binding.list.removeAllViews()
        items.forEachIndexed { index, entry ->
            if (index > 0) binding.list.addView(MaterialDivider(this))
            val row = ItemAbbreviationBinding.inflate(LayoutInflater.from(this), binding.list, false)
            row.shortcut.text = entry.shortcut
            row.phrase.text = entry.phrase
            row.root.setOnClickListener { edit(entry) }
            row.root.setOnLongClickListener {
                confirmDelete(entry)
                true
            }
            binding.list.addView(row.root)
        }
    }

    private fun confirmDelete(entry: Abbreviation) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.abbreviation_delete_title)
            .setMessage("${entry.shortcut} → ${entry.phrase}")
            .setNegativeButton(R.string.clear_confirm_cancel, null)
            .setPositiveButton(R.string.abbreviation_delete) { _, _ ->
                store.remove(entry.shortcut)
                render()
            }
            .show()
    }

    /** One dialog for adding ([existing] null) and editing; a bad value stays in the dialog with a note. */
    private fun edit(existing: Abbreviation?) {
        val form = DialogAbbreviationBinding.inflate(layoutInflater)
        form.shortcutField.setText(existing?.shortcut)
        form.phraseField.setText(existing?.phrase)
        val builder = MaterialAlertDialogBuilder(this)
            .setTitle(if (existing == null) R.string.abbreviation_new_title else R.string.abbreviation_edit_title)
            .setView(form.root)
            .setNegativeButton(R.string.clear_confirm_cancel, null)
            .setPositiveButton(R.string.abbreviation_save, null)
        if (existing != null) {
            builder.setNeutralButton(R.string.abbreviation_delete) { _, _ -> confirmDelete(existing) }
        }
        val dialog = builder.create()
        dialog.setOnShowListener {
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val shortcut = form.shortcutField.text?.toString().orEmpty().trim()
                val phrase = form.phraseField.text?.toString().orEmpty()
                val shortcutError = when (AbbreviationStore.shortcutProblem(shortcut)) {
                    Problem.LENGTH -> R.string.abbreviation_error_length
                    Problem.CHARACTERS -> R.string.abbreviation_error_characters
                    else -> {
                        val same = store.find(shortcut)
                        if (same != null && !(existing != null && AbbreviationStore.key(existing.shortcut) == AbbreviationStore.key(shortcut))) {
                            R.string.abbreviation_error_duplicate
                        } else {
                            null
                        }
                    }
                }
                val phraseError = if (AbbreviationStore.phraseProblem(phrase) != null) R.string.abbreviation_error_phrase else null
                form.shortcutLayout.error = shortcutError?.let(::getString)
                form.phraseLayout.error = phraseError?.let(::getString)
                if (shortcutError == null && phraseError == null) {
                    store.put(Abbreviation(shortcut, phrase), replacing = existing?.shortcut)
                    render()
                    dialog.dismiss()
                }
            }
        }
        dialog.show()
    }
}
