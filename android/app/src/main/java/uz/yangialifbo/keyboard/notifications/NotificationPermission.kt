package uz.yangialifbo.keyboard.notifications

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationManagerCompat

/**
 * Asks for the Android 13+ notification permission. Create it in `onCreate` (the launcher
 * must be registered before the activity starts). [onChanged] runs after the system dialog.
 */
class NotificationPermission(
    private val activity: ComponentActivity,
    private val onChanged: () -> Unit,
) {
    private val prefs = NotificationPrefs(activity)

    private val launcher = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        onChanged()
    }

    fun isEnabled(): Boolean = NotificationManagerCompat.from(activity).areNotificationsEnabled()

    /**
     * Shows the system dialog while Android still allows it, otherwise sends the user to
     * the app's notification settings (the dialog is silently skipped after two refusals).
     */
    fun request() {
        val canAsk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            (!prefs.systemDialogAsked || activity.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))
        if (canAsk) {
            prefs.systemDialogAsked = true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openSystemSettings()
        }
    }

    private fun openSystemSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, activity.packageName)
        runCatching { activity.startActivity(intent) }.onFailure {
            runCatching {
                activity.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${activity.packageName}")),
                )
            }
        }
    }
}
