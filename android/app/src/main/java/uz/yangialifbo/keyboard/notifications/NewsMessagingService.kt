package uz.yangialifbo.keyboard.notifications

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import uz.yangialifbo.keyboard.BuildConfig

/**
 * Shows pushes that arrive while the app is open. With the app in the background the system
 * tray shows `notification` pushes itself, and a tap reaches MainActivity with the same
 * `notification_id` extra. In the foreground nothing is shown by the system, so this does it.
 */
class NewsMessagingService : FirebaseMessagingService() {

    /** A new token: the topics must be joined again for it. */
    override fun onNewToken(token: String) {
        Push.subscribeToNews(this)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title ?: message.data["title"] ?: return
        val body = message.notification?.body ?: message.data["body"].orEmpty()
        val id = message.data[Push.EXTRA_NOTIFICATION_ID]
        if (BuildConfig.DEBUG) Log.d("Push", "Received push id=$id, notification payload=${message.notification != null}")
        PushNotifier.show(this, title, body, id)
    }
}
