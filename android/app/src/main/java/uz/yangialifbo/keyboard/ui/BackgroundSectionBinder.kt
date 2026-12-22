package uz.yangialifbo.keyboard.ui

import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.LinearLayout
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.databinding.ViewBackgroundBinding
import uz.yangialifbo.keyboard.ime.AppearanceResolver
import uz.yangialifbo.keyboard.ime.KeyboardBackground
import uz.yangialifbo.keyboard.settings.BackgroundMode
import uz.yangialifbo.keyboard.settings.KeyStyle
import uz.yangialifbo.keyboard.settings.KeyboardPrefs
import java.io.File

/**
 * The background controls. Every setting states its current value on the spot — the
 * chosen colour is ringed, the chosen photo is shown as a thumbnail, and each slider
 * carries its own reading — so nobody has to remember what they picked.
 */
object BackgroundSectionBinder {

    /** Preset swatches; a full colour wheel is noise for a keyboard background. */
    private val SWATCHES = listOf(
        0xFF2E6BE6, 0xFF1B1C1F, 0xFF0F766E, 0xFF7C3AED,
        0xFFB91C1C, 0xFFD97706, 0xFF155E75, 0xFFECEFF4,
    ).map { it.toInt() }

    private const val SWATCH_SIZE_DP = 40
    private const val SWATCH_MARGIN_DP = 6
    private const val SELECTED_STROKE_DP = 3
    private const val THUMB_SAMPLE = 4

    /** One painter reused across re-binds, so a slider never re-decodes the photo. */
    private var painter: KeyboardBackground? = null

    /** Drops the cached painter so the next render re-reads the photo from disk. */
    fun invalidatePreview() {
        painter?.recycle()
        painter = null
    }

    fun bind(
        binding: ViewBackgroundBinding,
        prefs: KeyboardPrefs,
        preview: LayoutPreviewView,
        onPickImage: () -> Unit,
        onChanged: () -> Unit,
    ) {
        bindMode(binding, prefs, onChanged)
        buildSwatches(binding.colorSwatches, prefs, onChanged)
        bindPhoto(binding, prefs, onPickImage, onChanged)
        bindSliders(binding, prefs, onChanged)
        bindKeyStyle(binding, prefs, onChanged)
        binding.resetBackgroundButton.setOnClickListener {
            BackgroundStore.clear(binding.root.context)
            prefs.resetBackground()
            invalidatePreview()
            onChanged()
        }
        toggleControls(binding, prefs)
        renderPreview(binding, prefs, preview)
    }

    private fun bindMode(binding: ViewBackgroundBinding, prefs: KeyboardPrefs, onChanged: () -> Unit) {
        binding.bgModeGroup.setOnCheckedChangeListener(null)
        binding.bgModeGroup.check(
            when (prefs.backgroundMode) {
                BackgroundMode.THEME -> R.id.bgModeTheme
                BackgroundMode.COLOR -> R.id.bgModeColor
                BackgroundMode.IMAGE -> R.id.bgModeImage
            },
        )
        binding.bgModeGroup.setOnCheckedChangeListener { _, checkedId ->
            prefs.backgroundMode = when (checkedId) {
                R.id.bgModeColor -> BackgroundMode.COLOR
                R.id.bgModeImage -> BackgroundMode.IMAGE
                else -> BackgroundMode.THEME
            }
            onChanged()
        }
    }

    /** Shows the photo in use, with change and remove beside it. */
    private fun bindPhoto(
        binding: ViewBackgroundBinding,
        prefs: KeyboardPrefs,
        onPickImage: () -> Unit,
        onChanged: () -> Unit,
    ) {
        val path = prefs.backgroundImagePath?.takeIf { File(it).isFile }
        binding.pickImageButton.setOnClickListener { onPickImage() }
        binding.changeImageButton.setOnClickListener { onPickImage() }
        binding.removeImageButton.setOnClickListener {
            BackgroundStore.clear(binding.root.context)
            prefs.backgroundImagePath = null
            prefs.backgroundMode = BackgroundMode.THEME
            invalidatePreview()
            onChanged()
        }
        if (path == null) {
            binding.imageThumb.setImageDrawable(null)
            return
        }
        val options = BitmapFactory.Options().apply { inSampleSize = THUMB_SAMPLE }
        binding.imageThumb.setImageBitmap(runCatching { BitmapFactory.decodeFile(path, options) }.getOrNull())
    }

    private fun bindSliders(binding: ViewBackgroundBinding, prefs: KeyboardPrefs, onChanged: () -> Unit) {
        val context = binding.root.context
        binding.dimLabel.text = labelled(binding, R.string.bg_dim_label, prefs.backgroundDim)
        binding.dimSlider.clearOnChangeListeners()
        binding.dimSlider.value = prefs.backgroundDim.toFloat()
        binding.dimSlider.addOnChangeListener { _, value, fromUser ->
            binding.dimLabel.text = labelled(binding, R.string.bg_dim_label, value.toInt())
            if (!fromUser) return@addOnChangeListener
            prefs.backgroundDim = value.toInt()
            onChanged()
        }

        binding.opacityLabel.text = labelled(binding, R.string.bg_opacity_label, prefs.keyOpacity)
        binding.opacitySlider.clearOnChangeListeners()
        binding.opacitySlider.value = prefs.keyOpacity.toFloat()
            .coerceIn(binding.opacitySlider.valueFrom, binding.opacitySlider.valueTo)
        binding.opacitySlider.addOnChangeListener { _, value, fromUser ->
            binding.opacityLabel.text = labelled(binding, R.string.bg_opacity_label, value.toInt())
            if (!fromUser) return@addOnChangeListener
            prefs.keyOpacity = value.toInt()
            onChanged()
        }
        binding.keyStyleLabel.text = context.getString(
            R.string.labelled_value,
            context.getString(R.string.key_style_label),
            context.getString(prefs.keyStyle.titleRes),
        )
    }

    private fun labelled(binding: ViewBackgroundBinding, labelRes: Int, percent: Int): String {
        val context = binding.root.context
        return context.getString(
            R.string.labelled_value,
            context.getString(labelRes),
            context.getString(R.string.value_percent, percent),
        )
    }

    private fun bindKeyStyle(binding: ViewBackgroundBinding, prefs: KeyboardPrefs, onChanged: () -> Unit) {
        binding.keyStyleGroup.setOnCheckedChangeListener(null)
        binding.keyStyleGroup.check(
            when (prefs.keyStyle) {
                KeyStyle.LIGHT -> R.id.keyStyleLight
                KeyStyle.DARK -> R.id.keyStyleDark
                KeyStyle.AUTO -> R.id.keyStyleAuto
            },
        )
        binding.keyStyleGroup.setOnCheckedChangeListener { _, checkedId ->
            prefs.keyStyle = when (checkedId) {
                R.id.keyStyleLight -> KeyStyle.LIGHT
                R.id.keyStyleDark -> KeyStyle.DARK
                else -> KeyStyle.AUTO
            }
            onChanged()
        }
    }

    /** Only the controls that mean something for the chosen mode are on screen. */
    private fun toggleControls(binding: ViewBackgroundBinding, prefs: KeyboardPrefs) {
        val mode = prefs.backgroundMode
        val custom = mode != BackgroundMode.THEME
        val isPhoto = mode == BackgroundMode.IMAGE
        val hasPhoto = isPhoto && prefs.backgroundImagePath?.let { File(it).isFile } == true
        binding.colorSwatches.visibility = visibility(mode == BackgroundMode.COLOR)
        binding.pickImageButton.visibility = visibility(isPhoto && !hasPhoto)
        binding.imageRow.visibility = visibility(hasPhoto)
        binding.dimLabel.visibility = visibility(hasPhoto)
        binding.dimSlider.visibility = visibility(hasPhoto)
        binding.opacityLabel.visibility = visibility(custom)
        binding.opacitySlider.visibility = visibility(custom)
        binding.keyStyleLabel.visibility = visibility(custom)
        binding.keyStyleGroup.visibility = visibility(custom)
    }

    private fun renderPreview(binding: ViewBackgroundBinding, prefs: KeyboardPrefs, preview: LayoutPreviewView) {
        val painter = painter ?: KeyboardBackground().also { this.painter = it }
        val theme = AppearanceResolver.resolve(binding.root.context, prefs, painter)
        preview.background = painter
        preview.theme = theme
        preview.variant = prefs.layoutVariant
        preview.invalidate()
    }

    private fun buildSwatches(container: LinearLayout, prefs: KeyboardPrefs, onChanged: () -> Unit) {
        container.removeAllViews()
        val density = container.resources.displayMetrics.density
        val size = (SWATCH_SIZE_DP * density).toInt()
        val margin = (SWATCH_MARGIN_DP * density).toInt()
        for (color in SWATCHES) {
            val swatch = View(container.context)
            swatch.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
                if (color == prefs.backgroundColor) {
                    setStroke((SELECTED_STROKE_DP * density).toInt(), Color.WHITE)
                }
            }
            swatch.setOnClickListener {
                prefs.backgroundColor = color
                prefs.backgroundMode = BackgroundMode.COLOR
                onChanged()
            }
            container.addView(
                swatch,
                LinearLayout.LayoutParams(size, size).apply { rightMargin = margin },
            )
        }
    }

    private fun visibility(visible: Boolean) = if (visible) View.VISIBLE else View.GONE
}
