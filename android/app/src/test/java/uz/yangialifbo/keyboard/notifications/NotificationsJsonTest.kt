package uz.yangialifbo.keyboard.notifications

import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationsJsonTest {

    private val sample = """
        {"items":[
          {"id":"1","title":"Old","body":"b","important":false,"created_at":"2026-11-01T12:00:00Z"},
          {"id":2,"title":"Newest","body":"b","url":"https://kerakly.uz","important":true,"created_at":"2026-11-27T09:30:00+05:00"},
          {"id":"3","title":"Mid","body":"b","url":"javascript:alert(1)","created_at":"2026-11-20T18:00:00.500+05:00"},
          {"title":"No id","body":"b"}
        ]}
    """.trimIndent()

    @Test fun parsesFieldsAndSkipsEntriesWithoutId() {
        val items = NotificationsJson.parse(sample)
        assertEquals(listOf("1", "2", "3"), items.map { it.id })
        assertTrue(items[1].important)
        assertFalse(items[0].important)
        assertEquals("https://kerakly.uz", items[1].url)
    }

    @Test fun onlyHttpLinksSurvive() {
        assertNull(NotificationsJson.parse(sample)[2].url)
    }

    @Test fun sortsNewestFirst() {
        val sorted = NotificationsJson.newestFirst(NotificationsJson.parse(sample))
        assertEquals(listOf("2", "3", "1"), sorted.map { it.id })
    }

    @Test fun isoStampsWithOffsetAndZAgree() {
        assertEquals(
            NotificationsJson.parseIso("2026-11-01T12:00:00Z"),
            NotificationsJson.parseIso("2026-11-01T17:00:00+05:00"),
        )
    }

    @Test fun unreadableStampSortsLast() {
        assertEquals(0L, NotificationsJson.parseIso("yesterday"))
    }

    @Test fun countsUnread() {
        val items = NotificationsJson.parse(sample)
        assertEquals(2, NotificationsJson.unreadCount(items, setOf("1")))
        assertEquals(0, NotificationsJson.unreadCount(items, setOf("1", "2", "3")))
    }

    @Test(expected = JSONException::class) fun rejectsWrongShape() {
        NotificationsJson.parse("""{"nope":[]}""")
    }
}
