package uz.yangialifbo.keyboard.voice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.google.android.material.color.DynamicColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.databinding.ActivityVoiceSettingsBinding
import uz.yangialifbo.keyboard.ui.SwitchRowBinder

/**
 * "Ovozli yozish (Beta)": the switch (off by default), the model's state and its download.
 * The download runs in [VoiceDownloadWorker], so it goes on when this screen is closed.
 */
class VoiceSettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityVoiceSettingsBinding
    private var info: WorkInfo? = null

    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) VoicePrefs.setEnabled(this, true) else {
            VoicePrefs.setEnabled(this, false)
            showMicDenied()
        }
        render()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DynamicColors.applyToActivityIfAvailable(this)
        binding = ActivityVoiceSettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.downloadButton.setOnClickListener { onDownload() }
        binding.cancelButton.setOnClickListener { VoiceDownloadWorker.cancel(this) }
        binding.deleteButton.setOnClickListener { confirmDelete() }
        binding.creditLink.setOnClickListener {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/kerakly-studio/tinyasr")))
        }
        WorkManager.getInstance(this).getWorkInfosForUniqueWorkLiveData(VoiceDownloadWorker.UNIQUE_NAME).observe(this) { list ->
            info = list.firstOrNull()
            render()
        }
        render()
    }

    override fun onResume() {
        super.onResume()
        // The permission may have been changed in the system settings.
        if (VoicePrefs.enabled(this) && !hasMic()) VoicePrefs.setEnabled(this, false)
        render()
    }

    private fun hasMic() = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun mb(bytes: Long) = getString(R.string.voice_size_mb, ((bytes + 524_288) / 1_048_576).toInt())

    private fun running() = info?.state == WorkInfo.State.RUNNING || info?.state == WorkInfo.State.ENQUEUED || info?.state == WorkInfo.State.BLOCKED

    private fun renderUnsupported() {
        SwitchRowBinder.bind(binding.switchRow, R.drawable.ic_setting_mic, R.string.voice_switch_title, false) { }
        SwitchRowBinder.setAvailable(binding.switchRow, false)
        binding.modelState.setText(R.string.voice_unsupported)
        binding.modelProgress.visibility = View.GONE
        binding.downloadButton.visibility = View.GONE
        binding.cancelButton.visibility = View.GONE
        binding.deleteButton.visibility = View.GONE
    }

    private fun render() {
        if (!VoicePrefs.supported()) { renderUnsupported(); return }
        val ready = VoiceModelStore.isReady(filesDir)
        val busy = running()
        SwitchRowBinder.bind(binding.switchRow, R.drawable.ic_setting_mic, R.string.voice_switch_title, VoicePrefs.enabled(this)) { on -> onSwitch(on) }
        val state = info?.state
        binding.modelState.text = when {
            ready -> getString(R.string.voice_state_ready, mb(VoiceModelConfig.TOTAL_BYTES))
            state == WorkInfo.State.RUNNING -> {
                val done = info!!.progress.getLong(VoiceDownloadWorker.KEY_DONE, 0)
                getString(R.string.voice_state_downloading, (done * 100 / VoiceModelConfig.TOTAL_BYTES).toInt().coerceIn(0, 100))
            }
            busy -> getString(R.string.voice_state_waiting)
            state == WorkInfo.State.FAILED -> {
                val err = info!!.outputData.getString(VoiceDownloadWorker.KEY_ERROR)
                if (info!!.outputData.getBoolean(VoiceDownloadWorker.KEY_CORRUPT, false)) getString(R.string.voice_state_corrupt)
                else getString(R.string.voice_state_failed, err ?: "?")
            }
            else -> getString(R.string.voice_state_missing)
        }
        binding.modelProgress.visibility = if (busy && !ready) View.VISIBLE else View.GONE
        if (state == WorkInfo.State.RUNNING) {
            binding.modelProgress.isIndeterminate = false
            binding.modelProgress.max = 100
            binding.modelProgress.progress = (info!!.progress.getLong(VoiceDownloadWorker.KEY_DONE, 0) * 100 / VoiceModelConfig.TOTAL_BYTES).toInt()
        } else binding.modelProgress.isIndeterminate = true
        binding.downloadButton.visibility = if (!ready && !busy) View.VISIBLE else View.GONE
        binding.cancelButton.visibility = if (busy && !ready) View.VISIBLE else View.GONE
        binding.deleteButton.visibility = if (ready) View.VISIBLE else View.GONE
    }

    private fun onSwitch(on: Boolean) {
        if (!on) { VoicePrefs.setEnabled(this, false); render(); return }
        if (!VoiceModelStore.isReady(filesDir)) Toast.makeText(this, R.string.voice_needs_model, Toast.LENGTH_SHORT).show()
        if (hasMic()) { VoicePrefs.setEnabled(this, true); render() } else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun onDownload() {
        if (isUnmetered()) VoiceDownloadWorker.start(this, unmeteredOnly = false)
        else MaterialAlertDialogBuilder(this)
            .setTitle(R.string.voice_wifi_title)
            .setMessage(getString(R.string.voice_wifi_body, mb(VoiceModelConfig.TOTAL_BYTES)))
            .setPositiveButton(R.string.voice_wifi_continue) { _, _ -> VoiceDownloadWorker.start(this, unmeteredOnly = false) }
            .setNeutralButton(R.string.voice_wifi_wait) { _, _ -> VoiceDownloadWorker.start(this, unmeteredOnly = true) }
            .setNegativeButton(R.string.voice_dialog_cancel, null)
            .show()
    }

    private fun isUnmetered(): Boolean = try {
        val cm = getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    } catch (e: SecurityException) { false }

    private fun confirmDelete() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.voice_delete_confirm_title)
            .setMessage(R.string.voice_delete_confirm_body)
            .setPositiveButton(R.string.voice_delete_confirm_yes) { _, _ ->
                VoiceModelStore.delete(filesDir)
                VoicePrefs.setEnabled(this, false)
                render()
            }
            .setNegativeButton(R.string.voice_dialog_cancel, null)
            .show()
    }

    private fun showMicDenied() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.voice_mic_denied_title)
            .setMessage(R.string.voice_mic_denied_body)
            .setPositiveButton(R.string.voice_mic_open_settings) { _, _ ->
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
            .setNegativeButton(R.string.voice_dialog_cancel, null)
            .show()
    }
}
