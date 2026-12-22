package uz.yangialifbo.keyboard.notifications

import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale

/** One entry of the notifications list, as served by the notifications API. */
data class NotificationItem(
    val id: String,
    val title: String,
    val body: String,
    /** Optional link, opened in the browser. Only http(s) survives parsing. */
    val url: String?,
    val important: Boolean,
    val createdAtMillis: Long,
)

/** Parsing and ordering of the API response `{"items":[{id,title,body,url?,important,created_at}]}`. */
object NotificationsJson {

    private val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
    )

    /** Throws `org.json.JSONException` when [json] is not the expected shape. */
    fun parse(json: String): List<NotificationItem> {
        val array = JSONObject(json).getJSONArray("items")
        val result = ArrayList<NotificationItem>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.opt("id")?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: continue
            val url = item.optString("url", "").takeIf { it.startsWith("https://") || it.startsWith("http://") }
            result += NotificationItem(
                id = id,
                title = item.optString("title", ""),
                body = item.optString("body", ""),
                url = url,
                important = item.optBoolean("important", false),
                createdAtMillis = parseIso(item.optString("created_at", "")),
            )
        }
        return result
    }

    /** ISO 8601 with an offset or `Z`; an unreadable stamp sorts last (0). */
    fun parseIso(text: String): Long {
        for (pattern in patterns) {
            val format = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
            runCatching { return format.parse(text)!!.time }
        }
        return 0L
    }

    /** Newest first. */
    fun newestFirst(items: List<NotificationItem>): List<NotificationItem> =
        items.sortedByDescending { it.createdAtMillis }

    fun unreadCount(items: List<NotificationItem>, readIds: Set<String>): Int =
        items.count { it.id !in readIds }
}
