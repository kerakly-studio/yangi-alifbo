package uz.yangialifbo.keyboard.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.color.DynamicColors
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.databinding.ActivityChangelogBinding

/** "Nima yangi": reachable only from the About screen. */
class ChangelogActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DynamicColors.applyToActivityIfAvailable(this)
        val binding = ActivityChangelogBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.version.text = AppLinks.versionText
        binding.body.text = listOf(
            R.string.changelog_1, R.string.changelog_2, R.string.changelog_3,
            R.string.changelog_4, R.string.changelog_5,
        ).joinToString("\n\n") { "•  " + getString(it) }
    }
}
