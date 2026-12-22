package uz.yangialifbo.keyboard.ui

import android.os.Bundle
import androidx.core.widget.doAfterTextChanged
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.color.DynamicColors
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.databinding.ActivityLanguagesBinding
import uz.yangialifbo.keyboard.settings.KeyboardPrefs

/** Full screen for enabling, disabling and ordering the keyboard's languages. */
class LanguagesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLanguagesBinding
    private lateinit var prefs: KeyboardPrefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DynamicColors.applyToActivityIfAvailable(this)
        prefs = KeyboardPrefs(this)
        binding = ActivityLanguagesBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.languagesSection.searchField.doAfterTextChanged { render() }
        binding.subtypeHintButton.setOnClickListener {
            val intent = KeyboardStatus.subtypeSettingsIntent(this)
            try {
                startActivity(intent)
            } catch (_: android.content.ActivityNotFoundException) {
                startActivity(android.content.Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
        }
        render()
    }

    /** The user comes back from the system screen: the note disappears once both subtypes are on. */
    override fun onResume() {
        super.onResume()
        val both = uz.yangialifbo.keyboard.ime.SubtypeVisibility.bothEnabled(KeyboardStatus.enabledSubtypeExtras(this))
        binding.subtypeHint.visibility = if (both || !KeyboardStatus.isEnabled(this)) android.view.View.GONE else android.view.View.VISIBLE
    }

    private fun render() {
        LanguageSectionBinder.bind(
            container = binding.languagesSection.languageContainer,
            enabled = prefs.enabledLanguages,
            query = binding.languagesSection.searchField.text?.toString().orEmpty(),
            onChanged = { languages ->
                prefs.enabledLanguages = languages
                render()
            },
            onRejected = { Toast.makeText(this, R.string.language_min_one, Toast.LENGTH_SHORT).show() },
        )
    }
}
