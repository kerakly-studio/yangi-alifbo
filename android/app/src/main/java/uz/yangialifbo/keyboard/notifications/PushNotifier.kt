package uz.yangialifbo.keyboard.notifications

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.TaskStackBuilder
import uz.yangialifbo.keyboard.R

/**
 * Posts a push as a local notification on the "news" channel. A tap opens the notifications
 * page with the push's id, which then opens the entry's link when it has one.
 */
object PushNotifier {

    @SuppressLint("MissingPermission") // guarded by areNotificationsEnabled()
    fun show(context: Context, title: String, body: String, id: String?) {
        val target = Intent(context, NotificationsActivity::class.java)
            .putExtra(Push.EXTRA_NOTIFICATION_ID, id)
        val pending = TaskStackBuilder.create(context)
            .addNextIntentWithParentStack(target)
            .getPendingIntent(
                id?.hashCode() ?: 0,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        Push.ensureChannel(context)
        val notification = NotificationCompat.Builder(context, Push.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_news)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        val manager = NotificationManagerCompat.from(context)
        if (manager.areNotificationsEnabled()) {
            manager.notify(id?.hashCode() ?: System.currentTimeMillis().toInt(), notification)
        }
    }
}
