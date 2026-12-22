package uz.yangialifbo.keyboard.notifications

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONException
import uz.yangialifbo.keyboard.BuildConfig
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Loads the notifications list. Release builds call the real API with a plain GET that
 * carries only the platform name; debug builds read a bundled sample instead unless the About screen's debug row
 * switches to the real API. A failed load falls back to the last good copy kept on the device.
 */
class NotificationsRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = NotificationPrefs(appContext)

    /** The last saved list, newest first. Empty when nothing was ever loaded. */
    fun cached(): List<NotificationItem> {
        val json = prefs.cachedJson ?: return emptyList()
        return runCatching { NotificationsJson.newestFirst(NotificationsJson.parse(json)) }
            .getOrDefault(emptyList())
    }

    /** [onDone] runs on the main thread with the fresh list, or null when the load failed. */
    fun refresh(onDone: (List<NotificationItem>?) -> Unit) {
        executor.execute {
            val items = try {
                val body = if (BuildConfig.DEBUG && !prefs.debugUseRealApi) readSample() else download()
                val parsed = NotificationsJson.parse(body)
                prefs.cachedJson = body
                NotificationsJson.newestFirst(parsed)
            } catch (_: IOException) {
                null
            } catch (_: JSONException) {
                null
            }
            main.post { onDone(items) }
        }
    }

    private fun readSample(): String =
        appContext.assets.open(SAMPLE_ASSET).bufferedReader().use { it.readText() }

    private fun download(): String {
        val connection = URL(API_URL).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val API_URL = "https://kerakly.uz/api/yangi-alifbo/notifications?platform=android"
        const val SAMPLE_ASSET = "sample_notifications.json"
        const val TIMEOUT_MILLIS = 10_000
        val executor = Executors.newSingleThreadExecutor()
        val main = Handler(Looper.getMainLooper())
    }
}
