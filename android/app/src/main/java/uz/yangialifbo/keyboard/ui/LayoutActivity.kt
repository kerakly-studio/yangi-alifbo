package uz.yangialifbo.keyboard.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.color.DynamicColors
import uz.yangialifbo.keyboard.databinding.ActivityLayoutBinding
import uz.yangialifbo.keyboard.ime.KeyboardTheme
import uz.yangialifbo.keyboard.model.LayoutVariant
import uz.yangialifbo.keyboard.settings.KeyboardPrefs

/** Full screen for picking one of the arrangements, each with a live preview. */
class LayoutActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLayoutBinding
    private lateinit var prefs: KeyboardPrefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DynamicColors.applyToActivityIfAvailable(this)
        prefs = KeyboardPrefs(this)
        binding = ActivityLayoutBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }
        render()
    }

    private fun render() {
        LayoutVariantBinder.bind(
            container = binding.variantsSection.variantContainer,
            selected = prefs.layoutVariant,
            theme = KeyboardTheme.resolve(this, prefs.themeMode),
        ) { variant: LayoutVariant ->
            prefs.layoutVariant = variant
            render()
        }
    }
}
