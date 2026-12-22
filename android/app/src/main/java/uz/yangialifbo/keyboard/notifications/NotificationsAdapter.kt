package uz.yangialifbo.keyboard.notifications

import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.color.MaterialColors
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.databinding.ItemNotificationBinding

/** Cards for the notifications list. */
class NotificationsAdapter(
    private val onClick: (NotificationItem) -> Unit,
) : RecyclerView.Adapter<NotificationsAdapter.Holder>() {

    private var items: List<NotificationItem> = emptyList()
    private var read: Set<String> = emptySet()
    private var highlightId: String? = null

    fun submit(list: List<NotificationItem>, readIds: Set<String>, highlight: String?) {
        items = list
        read = readIds
        highlightId = highlight
        notifyDataSetChanged()
    }

    fun markRead(id: String) {
        read = read + id
        val index = items.indexOfFirst { it.id == id }
        if (index >= 0) notifyItemChanged(index)
    }

    class Holder(val binding: ItemNotificationBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemNotificationBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        val b = holder.binding
        val context = b.root.context
        b.title.text = item.title
        b.body.text = item.body
        b.date.text = DateUtils.formatDateTime(
            context, item.createdAtMillis,
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_SHOW_TIME,
        )
        b.unreadDot.visibility = if (item.id in read) View.INVISIBLE else View.VISIBLE
        b.importantBadge.visibility = if (item.important) View.VISIBLE else View.GONE
        b.linkIcon.visibility = if (item.url != null) View.VISIBLE else View.GONE

        // Plain: hairline. Important: accent outline. Opened from a push: heavier accent outline.
        val highlighted = item.id == highlightId
        val accent = highlighted || item.important
        b.root.strokeColor = MaterialColors.getColor(
            b.root,
            if (accent) androidx.appcompat.R.attr.colorPrimary else com.google.android.material.R.attr.colorOutlineVariant,
        )
        b.root.strokeWidth = context.resources.getDimensionPixelSize(
            when {
                highlighted -> R.dimen.notification_stroke_highlight
                item.important -> R.dimen.notification_stroke_important
                else -> R.dimen.notification_stroke
            },
        )
        b.root.setOnClickListener { onClick(item) }
    }
}
