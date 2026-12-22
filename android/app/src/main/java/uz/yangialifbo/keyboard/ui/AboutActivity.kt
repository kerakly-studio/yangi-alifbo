package uz.yangialifbo.keyboard.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationManagerCompat
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.MaterialColors
import com.google.android.material.divider.MaterialDivider
import com.google.firebase.crashlytics.FirebaseCrashlytics
import uz.yangialifbo.keyboard.BuildConfig
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.notifications.NotificationPrefs
import uz.yangialifbo.keyboard.notifications.Push
import uz.yangialifbo.keyboard.notifications.PushNotifier
import uz.yangialifbo.keyboard.notifications.PushStatus
import uz.yangialifbo.keyboard.databinding.ActivityAboutBinding
import uz.yangialifbo.keyboard.adaptive.AdaptiveDebugPrefs
import uz.yangialifbo.keyboard.databinding.ItemAboutGroupBinding
import uz.yangialifbo.keyboard.databinding.ItemAdaptiveCompareBinding
import uz.yangialifbo.keyboard.settings.KeyboardPrefs
import uz.yangialifbo.keyboard.databinding.ItemAboutRowBinding
import uz.yangialifbo.keyboard.databinding.ItemStatusRowBinding

/**
 * "Biz haqimizda": the app icon and version on top, then the links in the same five
 * groups as the iOS About screen (site, support, channels, share and rate, what's new
 * and privacy). Each group is one card; its rows carry an icon and are split by dividers.
 */
class AboutActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAboutBinding

    /** One tappable line of a group. */
    private class Row(
        @DrawableRes val icon: Int,
        @StringRes val title: Int,
        val value: String?,
        val onClick: () -> Unit,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DynamicColors.applyToActivityIfAvailable(this)
        binding = ActivityAboutBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.signature.text = getString(R.string.about_studio_version, AppLinks.versionText)

        group(
            Row(R.drawable.ic_key_globe, R.string.about_website, "kerakly.uz") {
                AppLinks.openUrl(this, AppLinks.WEBSITE)
            },
            Row(R.drawable.ic_about_apps, R.string.about_other_apps, null) {
                AppLinks.openUrl(this, AppLinks.OTHER_APPS)
            },
        )
        group(
            Row(R.drawable.ic_about_send, R.string.about_support, "@${AppLinks.SUPPORT_BOT}") {
                AppLinks.openTelegram(this, AppLinks.SUPPORT_BOT)
            },
            Row(R.drawable.ic_about_report, R.string.about_report, null) {
                AppLinks.share(this, AppLinks.diagnostics(), getString(R.string.about_report))
            },
        )
        group(
            Row(R.drawable.ic_about_channel, R.string.about_channel, "@${AppLinks.CHANNEL}") {
                AppLinks.openTelegram(this, AppLinks.CHANNEL)
            },
            Row(R.drawable.ic_about_camera, R.string.about_instagram, "@kerakly_studio") {
                AppLinks.openUrl(this, AppLinks.INSTAGRAM)
            },
        )
        group(
            Row(R.drawable.ic_about_share, R.string.about_share, null) {
                AppLinks.share(this, AppLinks.shareText(this), getString(R.string.about_share))
            },
            Row(R.drawable.ic_about_star, R.string.about_rate, null) { AppLinks.openRate(this) },
        )
        group(
            Row(R.drawable.ic_about_new, R.string.about_changelog, null) {
                startActivity(Intent(this, ChangelogActivity::class.java))
            },
            Row(R.drawable.ic_about_privacy, R.string.about_privacy, null) {
                AppLinks.openUrl(this, AppLinks.PRIVACY)
            },
        )
        lexiconSourcesGroup()
        openSourceGroup()
        pushStatusGroup()
        if (BuildConfig.DEBUG) {
            val notifPrefs = NotificationPrefs(this)
            group(
                Row(R.drawable.ic_about_report, R.string.debug_test_crash, null) { crashForTest() },
                // The voice PoC screen exists only in the debug source set, so it is opened by
                // name: release builds never reference it (and never reach this branch).
                Row(R.drawable.ic_about_report, R.string.debug_voice_test, null) {
                    startActivity(Intent().setClassName(this, "uz.yangialifbo.keyboard.voice.VoiceTestActivity"))
                },
                Row(R.drawable.ic_about_report, R.string.debug_test_push, null) {
                    PushNotifier.show(this, "Test push", "Shown by the same code as a foreground push", "3")
                },
                Row(
                    R.drawable.ic_about_new, R.string.debug_notif_source,
                    getString(if (notifPrefs.debugUseRealApi) R.string.debug_source_api else R.string.debug_source_sample),
                ) {
                    notifPrefs.debugUseRealApi = !notifPrefs.debugUseRealApi
                    recreate()
                },
            )
            adaptiveDebugSection()
        }
    }

    /** Re-reads the debug numbers; set by [adaptiveDebugSection], called when the screen comes back. */
    private var refreshAdaptive: (() -> Unit)? = null

    override fun onResume() {
        super.onResume()
        refreshAdaptive?.invoke()
    }

    /**
     * Debug builds only: the switches for "Aqlli bosish" and its zones, the learned-word count, the
     * two groups of presses on the unclear lines side by side, the time saving takes on the main
     * thread, and the two buttons that forget. The numbers are written by the keyboard
     * ([AdaptiveDebugPrefs]); counts and times only, never a word.
     */
    private fun adaptiveDebugSection() {
        val prefs = KeyboardPrefs(this)
        val debug = AdaptiveDebugPrefs(this)
        val header = layoutInflater.inflate(R.layout.item_section_header, binding.rows, false) as TextView
        header.setText(R.string.debug_adaptive_title)
        binding.rows.addView(header)

        fun onOff(value: Boolean) = getString(if (value) R.string.debug_adaptive_on else R.string.debug_adaptive_off)
        group(
            Row(R.drawable.ic_about_new, R.string.debug_adaptive_switch, onOff(prefs.adaptiveTouchEnabled)) {
                prefs.adaptiveTouchEnabled = !prefs.adaptiveTouchEnabled
                recreate()
            },
            Row(R.drawable.ic_about_new, R.string.debug_adaptive_zones, onOff(prefs.adaptiveZonesVisible)) {
                prefs.adaptiveZonesVisible = !prefs.adaptiveZonesVisible
                recreate()
            },
        )

        val numbers = ItemAboutGroupBinding.inflate(layoutInflater, binding.rows, false)
        val words = StatusLine(R.string.debug_adaptive_words, null, "")
        val letters = StatusLine(R.string.debug_adaptive_letters, null, "")
        val save = StatusLine(R.string.debug_adaptive_save, null, "")
        val wordsView = statusView(numbers, words)
        val lettersView = statusView(numbers, letters)
        val saveView = statusView(numbers, save)
        val compare = ItemAdaptiveCompareBinding.inflate(layoutInflater, numbers.groupRows, false)
        numbers.groupRows.addView(wordsView)
        numbers.groupRows.addView(MaterialDivider(this))
        numbers.groupRows.addView(lettersView)
        numbers.groupRows.addView(MaterialDivider(this))
        numbers.groupRows.addView(compare.root)
        numbers.groupRows.addView(MaterialDivider(this))
        numbers.groupRows.addView(saveView)
        binding.rows.addView(numbers.root)

        fun setValue(view: View, text: String) {
            view.findViewById<TextView>(R.id.statusValue).text = text
        }
        fun ms(micros: Long) = if (micros < 0) "-" else "%.2f ms".format(micros / 1000.0)
        refreshAdaptive = {
            val s = debug.load()
            setValue(wordsView, debug.wordCount.toString())
            setValue(lettersView, s.letters.toString())
            compare.cmpChangedPresses.text = s.changed.presses.toString()
            compare.cmpKeptPresses.text = s.kept.presses.toString()
            compare.cmpChangedPercent.text = "%.1f%% (%d)".format(s.changed.undonePercent, s.changed.undone)
            compare.cmpKeptPercent.text = "%.1f%% (%d)".format(s.kept.undonePercent, s.kept.undone)
            setValue(saveView, "${ms(debug.lastSaveMicros)} / ${ms(debug.maxSaveMicros)}")
        }
        refreshAdaptive?.invoke()

        group(
            Row(R.drawable.ic_about_report, R.string.debug_adaptive_reset, null) {
                prefs.requestResetAdaptiveStats()
                debug.resetStats()
                refreshAdaptive?.invoke()
            },
            Row(R.drawable.ic_about_report, R.string.debug_adaptive_clear, null) {
                prefs.requestClearLearnedWords()
                refreshAdaptive?.invoke()
            },
        )
    }

    /** Where the words of the suggestions come from; the licences ask for the credit. */
    private fun lexiconSourcesGroup() {
        val header = layoutInflater.inflate(R.layout.item_section_header, binding.rows, false) as TextView
        header.setText(R.string.about_lexicon_title)
        binding.rows.addView(header)
        group(
            Row(R.drawable.ic_about_apps, R.string.about_lexicon_uzcrawl, getString(R.string.about_lexicon_uzcrawl_by)) {
                AppLinks.openUrl(this, AppLinks.LEXICON_UZCRAWL)
            },
            Row(R.drawable.ic_about_apps, R.string.about_lexicon_news, getString(R.string.about_lexicon_news_by)) {
                AppLinks.openUrl(this, AppLinks.LEXICON_NEWS)
            },
            Row(R.drawable.ic_about_apps, R.string.about_lexicon_scowl, getString(R.string.about_lexicon_scowl_by)) {
                AppLinks.openUrl(this, AppLinks.LEXICON_SCOWL)
            },
            Row(R.drawable.ic_about_apps, R.string.about_lexicon_voice, getString(R.string.about_lexicon_voice_by)) {
                AppLinks.openUrl(this, AppLinks.LEXICON_VOICE)
            },
        )
    }

    /** The source code, its licence and the third-party parts that ask for credit (voice recognition, emoji data). */
    private fun openSourceGroup() {
        val header = layoutInflater.inflate(R.layout.item_section_header, binding.rows, false) as TextView
        header.setText(R.string.about_opensource_title)
        binding.rows.addView(header)
        group(
            Row(R.drawable.ic_about_apps, R.string.about_opensource, getString(R.string.about_opensource_value)) {
                AppLinks.openUrl(this, AppLinks.SOURCE_CODE)
            },
            Row(R.drawable.ic_about_privacy, R.string.about_license, getString(R.string.about_license_value)) {
                AppLinks.openUrl(this, AppLinks.LICENSE)
            },
            Row(R.drawable.ic_setting_mic, R.string.about_tinyasr, getString(R.string.about_tinyasr_by)) {
                AppLinks.openUrl(this, AppLinks.TINYASR)
            },
            Row(R.drawable.ic_about_apps, R.string.about_emoji_data, getString(R.string.about_emoji_data_by)) {
                AppLinks.openUrl(this, AppLinks.UNICODE_LICENSE)
            },
        )
    }

    /** States only, never a token; shown in release too, to see where the push chain stops. */
    private fun pushStatusGroup() {
        val status = PushStatus(this)
        val allowed = NotificationManagerCompat.from(this).areNotificationsEnabled()
        val unknown = getString(R.string.push_unknown)
        fun text(step: PushStatus.Step?, ok: Int, bad: Int): String = when {
            step == null -> unknown
            step.ok -> getString(ok)
            step.detail.isEmpty() -> getString(bad)
            else -> getString(bad) + ": " + step.detail
        }
        val header = layoutInflater.inflate(R.layout.item_section_header, binding.rows, false) as TextView
        header.setText(R.string.push_status_title)
        binding.rows.addView(header)
        val card = ItemAboutGroupBinding.inflate(layoutInflater, binding.rows, false)
        val lines = listOf(
            StatusLine(R.string.push_status_permission, allowed, getString(if (allowed) R.string.push_granted else R.string.push_not_granted)),
            StatusLine(R.string.push_status_fcm, status.fcmToken?.ok, text(status.fcmToken, R.string.push_have, R.string.push_missing)),
            StatusLine(R.string.push_status_topics, status.topics?.ok, text(status.topics, R.string.push_done, R.string.push_error)),
        )
        lines.forEachIndexed { index, line ->
            if (index > 0) card.groupRows.addView(MaterialDivider(this))
            card.groupRows.addView(statusView(card, line))
        }
        binding.rows.addView(card.root)
    }

    /** One read-only line: [value] in green when [ok], red when not, grey when unknown (null). */
    private class StatusLine(
        @StringRes val title: Int,
        val ok: Boolean?,
        val value: String,
    )

    private fun statusView(card: ItemAboutGroupBinding, line: StatusLine): View {
        val item = ItemStatusRowBinding.inflate(layoutInflater, card.groupRows, false)
        item.statusTitle.setText(line.title)
        val full = line.value
        // "Xato: detail" keeps the state on the right and moves the detail under it, as on iOS.
        val state = full.substringBefore(": ")
        val detail = full.substringAfter(": ", "")
        item.statusValue.text = state
        item.statusValue.setTextColor(
            if (line.ok == null) MaterialColors.getColor(item.root, com.google.android.material.R.attr.colorOnSurfaceVariant)
            else getColor(if (line.ok) R.color.status_ok else R.color.status_bad),
        )
        if (detail.isNotEmpty()) {
            item.statusDetail.text = detail
            item.statusDetail.visibility = View.VISIBLE
        }
        return item.root
    }

    /**
     * Debug builds only: switches collection on for this run, then crashes with a fixed
     * message, so a report reaches Crashlytics. Collection is switched off again at the
     * next start (YangiAlifboApplication).
     */
    private fun crashForTest() {
        if (Push.isAvailable(this)) FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(true)
        throw RuntimeException("Crashlytics test crash")
    }

    /** Adds one card holding [rows], a divider between each two of them. */
    private fun group(vararg rows: Row) {
        val card = ItemAboutGroupBinding.inflate(layoutInflater, binding.rows, false)
        rows.forEachIndexed { index, row ->
            if (index > 0) card.groupRows.addView(divider())
            card.groupRows.addView(rowView(card, row))
        }
        binding.rows.addView(card.root)
    }

    private fun rowView(card: ItemAboutGroupBinding, row: Row): View {
        val item = ItemAboutRowBinding.inflate(layoutInflater, card.groupRows, false)
        item.rowIcon.setImageResource(row.icon)
        item.rowTitle.setText(row.title)
        if (row.value == null) item.rowValue.visibility = View.GONE else item.rowValue.text = row.value
        item.root.setOnClickListener { row.onClick() }
        return item.root
    }

    /** A thin line that starts under the titles, past the icon column (as on iOS). */
    private fun divider(): View = MaterialDivider(this).apply {
        val res = resources
        dividerInsetStart = res.getDimensionPixelSize(R.dimen.card_padding) +
            res.getDimensionPixelSize(R.dimen.about_icon_gap) + (ICON_DP * res.displayMetrics.density).toInt()
    }

    private companion object {
        /** Width of the row icon, as in `item_about_row.xml`. */
        const val ICON_DP = 24
    }
}
