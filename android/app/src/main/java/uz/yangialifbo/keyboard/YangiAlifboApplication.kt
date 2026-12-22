package uz.yangialifbo.keyboard

import android.app.Application
import com.google.firebase.crashlytics.FirebaseCrashlytics
import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import uz.yangialifbo.keyboard.notifications.Push
import uz.yangialifbo.keyboard.settings.KeyboardPrefs

/** Process-wide setup shared by the host app and the keyboard service. */
class YangiAlifboApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        KeyboardPrefs(this).apply {
            settleSuggestionsDefault()
            dropRetiredKeys()
        }
        // A debug "test crash" may switch collection on for one run; never keep that.
        val firebase = Push.isAvailable(this)
        if (firebase && BuildConfig.DEBUG) FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(false)
        Push.ensureChannel(this)
        Push.subscribeToNews(this)
        // Debug only: the registration token, for "Send test message" in the Firebase Console.
        if (firebase && BuildConfig.DEBUG) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { Log.d("FcmToken", it) }
        }
    }
}
