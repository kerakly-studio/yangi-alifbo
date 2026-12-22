package uz.yangialifbo.keyboard.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import uz.yangialifbo.keyboard.BuildConfig
import uz.yangialifbo.keyboard.R

/** Channel and topic plumbing for push notifications. */
object Push {

    /** Channel id the server sends to (`android.notification.channel_id`); shown as "Yangiliklar". */
    private const val TAG = "Push"

    const val CHANNEL_ID = "news"

    /** Everyone, and this platform only. */
    const val TOPIC_ALL = "yangi_alifbo_news"
    const val TOPIC_PLATFORM = "yangi_alifbo_news_android"

    /** Key of the id carried by every push (`notification_id`). */
    const val EXTRA_NOTIFICATION_ID = "notification_id"

    /**
     * True when Firebase was configured at build time (google-services.json present). Without
     * it every Firebase entry point throws, so callers check this first and push and crash
     * reporting simply stay off.
     */
    fun isAvailable(context: Context): Boolean = FirebaseApp.getApps(context).isNotEmpty()

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        )
        manager.createNotificationChannel(channel)
    }

    /**
     * Joins both topics and notes the FCM token state. Runs at every start and whenever the
     * token changes: subscribing again is harmless, and a flag would miss a refreshed token
     * or a restored device.
     */
    fun subscribeToNews(context: Context) {
        if (!isAvailable(context)) return
        val status = PushStatus(context)
        val messaging = FirebaseMessaging.getInstance()
        messaging.token.addOnCompleteListener { task ->
            status.fcmToken = if (task.isSuccessful && !task.result.isNullOrEmpty()) {
                PushStatus.Step(true, "")
            } else {
                PushStatus.Step(false, task.exception?.message.orEmpty())
            }
        }
        val topics = listOf(TOPIC_ALL, TOPIC_PLATFORM)
        val errors = arrayOfNulls<Throwable>(topics.size)
        var finished = 0
        topics.forEachIndexed { index, topic ->
            messaging.subscribeToTopic(topic).addOnCompleteListener { task ->
                if (BuildConfig.DEBUG) {
                    if (task.isSuccessful) Log.d(TAG, "Subscribed to $topic")
                    else Log.w(TAG, "Subscription to $topic failed", task.exception)
                }
                // Listeners run on the main thread, so no locking is needed.
                errors[index] = if (task.isSuccessful) null else (task.exception ?: RuntimeException("failed"))
                finished++
                if (finished == topics.size) status.topics = PushStatus.topicsStep(errors.toList())
            }
        }
    }
}
