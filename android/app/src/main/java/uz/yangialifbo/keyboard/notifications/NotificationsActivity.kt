package uz.yangialifbo.keyboard.notifications

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.color.DynamicColors
import uz.yangialifbo.keyboard.databinding.ActivityNotificationsBinding
import uz.yangialifbo.keyboard.ui.AppLinks

/**
 * The notifications list: newest first, important ones set apart, unread ones marked.
 * Opened from the home screen or by tapping a push (then [Push.EXTRA_NOTIFICATION_ID]
 * names the entry to bring into view).
 */
class NotificationsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNotificationsBinding
    private lateinit var prefs: NotificationPrefs
    private lateinit var repository: NotificationsRepository
    private lateinit var permission: NotificationPermission
    private val adapter = NotificationsAdapter { item -> onItemClicked(item) }

    private var items: List<NotificationItem> = emptyList()
    private var targetId: String? = null
    /** A pushed entry with a link opens that link once, not at every reload. */
    private var linkOpened = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DynamicColors.applyToActivityIfAvailable(this)
        binding = ActivityNotificationsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        prefs = NotificationPrefs(this)
        repository = NotificationsRepository(this)
        permission = NotificationPermission(this) { renderPermission() }
        targetId = intent.getStringExtra(Push.EXTRA_NOTIFICATION_ID)

        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.list.layoutManager = LinearLayoutManager(this)
        binding.list.adapter = adapter
        binding.enableButton.setOnClickListener { permission.request() }

        // Show what is saved at once, then replace it with the fresh list.
        show(repository.cached())
        repository.refresh { fresh ->
            if (isDestroyed) return@refresh
            if (fresh != null) show(fresh)
        }
    }

    override fun onResume() {
        super.onResume()
        renderPermission()
    }

    override fun onStop() {
        super.onStop()
        // Everything that was on screen counts as seen.
        prefs.readIds = prefs.readIds + items.map { it.id }
    }

    private fun renderPermission() {
        binding.permissionCard.visibility = if (permission.isEnabled()) View.GONE else View.VISIBLE
    }

    private fun show(list: List<NotificationItem>) {
        items = list
        adapter.submit(list, prefs.readIds, targetId)
        binding.emptyText.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        binding.list.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE
        val index = list.indexOfFirst { it.id == targetId }
        if (index >= 0) binding.list.scrollToPosition(index)
        openTargetLink(list)
    }

    private fun openTargetLink(list: List<NotificationItem>) {
        if (linkOpened) return
        val item = list.firstOrNull { it.id == targetId } ?: return
        val url = item.url ?: return
        linkOpened = true
        prefs.readIds = prefs.readIds + item.id
        adapter.markRead(item.id)
        AppLinks.openUrl(this, url)
    }

    private fun onItemClicked(item: NotificationItem) {
        prefs.readIds = prefs.readIds + item.id
        adapter.markRead(item.id)
        item.url?.let { AppLinks.openUrl(this, it) }
    }
}
