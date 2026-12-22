package uz.yangialifbo.keyboard.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import uz.yangialifbo.keyboard.BuildConfig
import uz.yangialifbo.keyboard.R

/** Everything the "About us" screen points at, in one place. */
object AppLinks {
    const val WEBSITE = "https://kerakly.uz"
    const val SHARE_LINK = "https://kerakly.uz/yangi-alifbo?src=app-android"
    const val LEXICON_UZCRAWL = "https://huggingface.co/datasets/tahrirchi/uz-crawl"
    const val LEXICON_NEWS = "https://huggingface.co/datasets/MLDataScientist/Uzbek_news_dataset"
    const val LEXICON_VOICE = "https://commonvoice.mozilla.org"
    const val LEXICON_SCOWL = "https://github.com/en-wl/wordlist"
    const val SOURCE_CODE = "https://github.com/kerakly-studio/yangi-alifbo"
    const val LICENSE = "https://www.gnu.org/licenses/gpl-3.0.html"

    /** Our unchanged fork of dkaraush/tinyasr, pinned by tag `yangi-alifbo-voice-v1`. */
    const val TINYASR = "https://github.com/kerakly-studio/tinyasr"
    const val UNICODE_LICENSE = "https://www.unicode.org/license.txt"
    const val PRIVACY = "https://kerakly.uz/yangi-alifbo/privacy"
    const val OTHER_APPS = "https://kerakly.uz/#ilovalar"
    const val INSTAGRAM = "https://www.instagram.com/kerakly_studio/"
    const val SUPPORT_BOT = "keraklySupportBot"
    const val CHANNEL = "kerakly_studio"

    /** "v1.1.0 (2)", read from the build so it never goes stale. */
    val versionText: String get() = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

    fun openUrl(context: Context, url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    /** Telegram app when installed, the web page otherwise. */
    fun openTelegram(context: Context, name: String) {
        val app = Intent(Intent.ACTION_VIEW, Uri.parse("tg://resolve?domain=$name"))
        runCatching { context.startActivity(app) }
            .onFailure { openUrl(context, "https://t.me/$name") }
    }

    /** Play Store listing in the Store app, web page as the fallback. */
    fun openRate(context: Context) {
        val id = context.packageName
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$id")))
        }.onFailure { openUrl(context, "https://play.google.com/store/apps/details?id=$id") }
    }

    fun share(context: Context, text: String, title: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching { context.startActivity(Intent.createChooser(send, title)) }
    }

    fun diagnostics(): String =
        "Yangi alifbo $versionText\n${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}\n\n"

    fun shareText(context: Context): String =
        context.getString(R.string.about_share_text) + "\n" + SHARE_LINK
}
