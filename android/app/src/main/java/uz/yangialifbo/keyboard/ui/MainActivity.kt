package uz.yangialifbo.keyboard.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.isVisible
import com.google.android.material.color.DynamicColors
import uz.yangialifbo.keyboard.BuildConfig
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.databinding.ActivityMainBinding
import uz.yangialifbo.keyboard.notifications.NotificationPermission
import uz.yangialifbo.keyboard.notifications.NotificationPrefs
import uz.yangialifbo.keyboard.notifications.NotificationPromptSheet
import uz.yangialifbo.keyboard.notifications.NotificationsActivity
import uz.yangialifbo.keyboard.notifications.NotificationsJson
import uz.yangialifbo.keyboard.notifications.NotificationsRepository
import uz.yangialifbo.keyboard.notifications.Push
import uz.yangialifbo.keyboard.notifications.PromptPolicy
import uz.yangialifbo.keyboard.settings.KeyboardPrefs
import uz.yangialifbo.keyboard.settings.ThemeMode

/**
 * The home screen: can I type yet, a place to try it, and the settings in groups under it.
 * The test field stays pinned while the groups scroll, so a change shows on the open keyboard.
 * Every list long enough to push the page down lives in a screen of its own instead.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: KeyboardPrefs
    private lateinit var notificationPrefs: NotificationPrefs
    private lateinit var notificationPermission: NotificationPermission

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = KeyboardPrefs(this)
        notificationPrefs = NotificationPrefs(this)
        notificationPermission = NotificationPermission(this) { renderHome() }
        // Read before the first render, which records that the setup was seen finished.
        val setupDoneSeenBefore = notificationPrefs.setupDoneSeen
        applyHostTheme(prefs.themeMode)
        DynamicColors.applyToActivityIfAvailable(this)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        AlphabetInfoBinder.bind(
            lettersText = binding.alphabetSection.lettersText,
            mappingContainer = binding.alphabetSection.mappingContainer,
        )
        SummaryRowBinder.bind(
            binding = binding.alphabetRow,
            iconRes = R.drawable.ic_setting_abc,
            titleRes = R.string.alphabet_title,
            value = null,
        ) { toggleAlphabet() }
        // The list scrolls under the pinned test field: a hairline marks the edge once it does.
        binding.settingsScroll.setOnScrollChangeListener { _: View, _: Int, scrollY: Int, _: Int, _: Int ->
            binding.headerDivider.visibility = if (scrollY > 0) View.VISIBLE else View.INVISIBLE
        }
        TryFieldTypeBinder.bind(
            button = binding.trySection.fieldTypeButton,
            field = binding.trySection.testField,
            enabled = BuildConfig.DEBUG,
        )
        renderHome()
        if (savedInstanceState == null) {
            openTappedNotification()
            maybeShowNotificationPrompt(setupDoneSeenBefore)
        }
    }

    /**
     * The test field stays at the top only once the keyboard is ready. While the steps are on screen
     * they take most of it, so the field scrolls with them. Moved only when the place changes: a
     * move takes the focus, and so the open keyboard, away from the field.
     */
    private fun placeTryField(pinned: Boolean) {
        val field = binding.trySection.root
        val slot = if (pinned) binding.pinnedTrySlot else binding.scrollTrySlot
        if (field.parent === slot) return
        (field.parent as? ViewGroup)?.removeView(field)
        slot.addView(field)
    }

    /** Opens the alphabet table in place under its row, or closes it; the chevron points down while open. */
    private fun toggleAlphabet() {
        val table = binding.alphabetSection.root
        val open = !table.isVisible
        table.isVisible = open
        binding.alphabetRow.rowChevron.animate().rotation(if (open) 90f else 0f).start()
        binding.alphabetRow.root.isActivated = open
    }

    /** A push tapped while the app was closed arrives here with its `notification_id`. */
    private fun openTappedNotification() {
        val id = intent.getStringExtra(Push.EXTRA_NOTIFICATION_ID) ?: return
        intent.removeExtra(Push.EXTRA_NOTIFICATION_ID)
        startActivity(Intent(this, NotificationsActivity::class.java).putExtra(Push.EXTRA_NOTIFICATION_ID, id))
    }

    /** Our own explanation first; the system dialog only follows "Yoqish". */
    private fun maybeShowNotificationPrompt(setupDoneSeenBefore: Boolean) {
        val now = System.currentTimeMillis()
        val show = PromptPolicy.shouldShow(
            setupDoneSeenBefore = setupDoneSeenBefore,
            systemDialogAsked = notificationPrefs.systemDialogAsked,
            alreadyEnabled = notificationPermission.isEnabled(),
            shownCount = notificationPrefs.promptShownCount,
            lastShownMillis = notificationPrefs.promptLastShownMillis,
            nowMillis = now,
        )
        if (!show) return
        notificationPrefs.promptShownCount += 1
        notificationPrefs.promptLastShownMillis = now
        binding.root.post {
            if (isFinishing || isDestroyed) return@post
            NotificationPromptSheet.show(this) { notificationPermission.request() }
        }
    }

    override fun onResume() {
        super.onResume()
        renderHome()
    }

    /**
     * The keyboard picker is a dialog, so closing it never pauses the activity and
     * `onResume` does not run; the window regaining focus is the signal to refresh.
     */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) renderHome()
    }

    /** Rebuilds every line of the home screen from the live preferences and IME state. */
    private fun renderHome() {
        val enabled = KeyboardStatus.isEnabled(this)
        val active = KeyboardStatus.isActive(this)
        val ready = enabled && active
        // The status card is there only while something is left to do.
        binding.statusSection.root.isVisible = !ready
        if (!ready) {
            SetupStatusBinder.bind(binding = binding.statusSection, ready = false, steps = buildSteps(enabled, active))
        }
        placeTryField(pinned = ready)
        if (ready) notificationPrefs.setupDoneSeen = true

        TypingSettingsBinder.bind(binding.typingSettings, prefs)

        SummaryRowBinder.bind(
            binding = binding.layoutRow,
            iconRes = R.drawable.ic_setting_keyboard,
            titleRes = R.string.section_layout,
            value = HomeSummaries.layout(this, prefs.layoutVariant),
        ) { open(LayoutActivity::class.java) }
        SummaryRowBinder.bind(
            binding = binding.languagesRow,
            iconRes = R.drawable.ic_setting_language,
            titleRes = R.string.section_languages,
            value = HomeSummaries.languages(this, prefs),
        ) { open(LanguagesActivity::class.java) }
        SummaryRowBinder.bind(
            binding = binding.appearanceRow,
            iconRes = R.drawable.ic_setting_palette,
            titleRes = R.string.section_appearance,
            value = HomeSummaries.appearance(this, prefs),
        ) { open(AppearanceActivity::class.java) }

        QuickSettingsBinder.bind(binding.quickSettings, prefs)
        DataSettingsBinder.bind(binding.dataSettings, prefs)

        val unread = NotificationsJson.unreadCount(
            NotificationsRepository(this).cached(), notificationPrefs.readIds,
        )
        SummaryRowBinder.bind(
            binding = binding.notificationsRow,
            iconRes = R.drawable.ic_setting_notifications,
            titleRes = R.string.notif_title,
            value = if (unread > 0) getString(R.string.notif_menu_unread, unread) else getString(R.string.notif_menu_value),
        ) { open(NotificationsActivity::class.java) }
        SummaryRowBinder.bind(
            binding = binding.aboutRow,
            iconRes = R.drawable.ic_setting_info,
            titleRes = R.string.about_menu,
            value = getString(R.string.about_menu_value),
        ) { open(AboutActivity::class.java) }
        binding.signature.text = getString(R.string.about_signature) + "\n" + AppLinks.versionText
    }

    private fun buildSteps(enabled: Boolean, active: Boolean) = listOf(
        SetupStep(
            titleRes = R.string.step_enable_title,
            bodyRes = R.string.step_enable_body,
            actionRes = R.string.step_enable_action,
            isDone = enabled,
            action = ::openInputMethodSettings,
        ),
        SetupStep(
            titleRes = R.string.step_select_title,
            bodyRes = R.string.step_select_body,
            actionRes = R.string.step_select_action,
            isDone = active,
            action = { inputMethodManager()?.showInputMethodPicker() },
        ),
        SetupStep(
            titleRes = R.string.step_try_title,
            bodyRes = R.string.step_try_body,
            actionRes = R.string.step_try_action,
            isDone = false,
            action = ::focusTestField,
        ),
    )

    /** Every section opens as its own screen; `onResume` refreshes the summary line. */
    private fun open(screen: Class<out AppCompatActivity>) {
        startActivity(Intent(this, screen))
    }

    private fun focusTestField() {
        val field = binding.trySection.testField
        field.requestFocus()
        inputMethodManager()?.showSoftInput(field, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun openInputMethodSettings() {
        runCatching { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
            .onFailure { error ->
                if (BuildConfig.DEBUG) Log.w(TAG, "input method settings unavailable", error)
            }
    }

    private fun inputMethodManager() =
        getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager

    /** Mirrors the keyboard's `theme_mode` preference onto the host app's own theme. */
    private fun applyHostTheme(mode: ThemeMode) {
        AppCompatDelegate.setDefaultNightMode(
            when (mode) {
                ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
            },
        )
    }

    private companion object {
        const val TAG = "MainActivity"
    }
}
