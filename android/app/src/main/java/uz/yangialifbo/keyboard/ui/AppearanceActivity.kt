package uz.yangialifbo.keyboard.ui

import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.color.DynamicColors
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.databinding.ActivityAppearanceBinding
import uz.yangialifbo.keyboard.settings.BackgroundMode
import uz.yangialifbo.keyboard.settings.KeyboardHeight
import uz.yangialifbo.keyboard.settings.KeyboardPrefs
import uz.yangialifbo.keyboard.settings.ThemeMode

/** Full screen for the background, the keyboard height and the palette. */
class AppearanceActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAppearanceBinding
    private lateinit var prefs: KeyboardPrefs

    private val pickImage = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@registerForActivityResult
        BackgroundStore.saveAsync(this, uri) { path ->
            if (path == null) {
                Toast.makeText(this, R.string.bg_image_failed, Toast.LENGTH_SHORT).show()
                return@saveAsync
            }
            prefs.backgroundImagePath = path
            prefs.backgroundMode = BackgroundMode.IMAGE
            BackgroundSectionBinder.invalidatePreview()
            render()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DynamicColors.applyToActivityIfAvailable(this)
        prefs = KeyboardPrefs(this)
        binding = ActivityAppearanceBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }
        render()
    }

    private fun render() {
        BackgroundSectionBinder.bind(
            binding = binding.backgroundSection,
            prefs = prefs,
            preview = binding.backgroundSection.backgroundPreview,
            onPickImage = {
                pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onChanged = { render() },
        )
        bindHeight()
        bindTheme()
    }

    private fun bindHeight() {
        binding.heightValue.setText(prefs.keyboardHeight.titleRes)
        binding.heightGroup.setOnCheckedChangeListener(null)
        binding.heightGroup.check(
            when (prefs.keyboardHeight) {
                KeyboardHeight.COMPACT -> R.id.heightCompact
                KeyboardHeight.NORMAL -> R.id.heightNormal
                KeyboardHeight.TALL -> R.id.heightTall
                KeyboardHeight.XTALL -> R.id.heightXtall
            },
        )
        binding.heightGroup.setOnCheckedChangeListener { _, checkedId ->
            prefs.keyboardHeight = when (checkedId) {
                R.id.heightCompact -> KeyboardHeight.COMPACT
                R.id.heightTall -> KeyboardHeight.TALL
                R.id.heightXtall -> KeyboardHeight.XTALL
                else -> KeyboardHeight.NORMAL
            }
            binding.heightValue.setText(prefs.keyboardHeight.titleRes)
        }
    }

    private fun bindTheme() {
        binding.themeValue.setText(themeLabel(prefs.themeMode))
        binding.themeGroup.setOnCheckedChangeListener(null)
        binding.themeGroup.check(
            when (prefs.themeMode) {
                ThemeMode.SYSTEM -> R.id.themeSystem
                ThemeMode.LIGHT -> R.id.themeLight
                ThemeMode.DARK -> R.id.themeDark
            },
        )
        binding.themeGroup.setOnCheckedChangeListener { _, checkedId ->
            val mode = when (checkedId) {
                R.id.themeLight -> ThemeMode.LIGHT
                R.id.themeDark -> ThemeMode.DARK
                else -> ThemeMode.SYSTEM
            }
            prefs.themeMode = mode
            AppCompatDelegate.setDefaultNightMode(
                when (mode) {
                    ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                    ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                    ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
                },
            )
        }
    }

    private fun themeLabel(mode: ThemeMode) = when (mode) {
        ThemeMode.SYSTEM -> R.string.settings_theme_system
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
    }
}
