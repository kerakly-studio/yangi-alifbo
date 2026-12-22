package uz.yangialifbo.keyboard.notifications

import android.content.Context

/**
 * The last known outcome of each link in the push chain, for the About screen (release too).
 * Only states and a short error text are kept, never a token. The file is not part of the
 * backup rules, so a restored device starts clean.
 */
class PushStatus(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** One step: [ok] and a short [detail] (empty on success). */
    data class Step(val ok: Boolean, val detail: String)

    var fcmToken: Step?
        get() = read(KEY_FCM)
        set(value) = write(KEY_FCM, value)

    var topics: Step?
        get() = read(KEY_TOPICS)
        set(value) = write(KEY_TOPICS, value)

    private fun read(key: String): Step? =
        if (prefs.contains("$key.ok")) Step(prefs.getBoolean("$key.ok", false), prefs.getString("$key.detail", "").orEmpty()) else null

    private fun write(key: String, step: Step?) {
        prefs.edit().apply {
            if (step == null) {
                remove("$key.ok"); remove("$key.detail")
            } else {
                putBoolean("$key.ok", step.ok); putString("$key.detail", shorten(step.detail))
            }
        }.apply()
    }

    companion object {
        private const val FILE = "push_status"
        private const val KEY_FCM = "fcm"
        private const val KEY_TOPICS = "topics"
        const val MAX_DETAIL = 80

        /** One line, at most [MAX_DETAIL] characters. */
        fun shorten(text: String): String {
            val single = text.replace('\n', ' ').trim()
            return if (single.length > MAX_DETAIL) single.take(MAX_DETAIL - 1) + "…" else single
        }

        /** Topics succeed only when every one did; the first error text is kept. */
        fun topicsStep(errors: List<Throwable?>): Step {
            val first = errors.firstNotNullOfOrNull { it }
            return Step(first == null, first?.message.orEmpty())
        }
    }
}
