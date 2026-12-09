package app.dadsaga.presentation.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage

/**
 * What Settings opens in other apps (ADR-0109 §6): a seam, so the screen's tests see what was asked for without
 * leaving the app. None needs `<queries>`: package visibility limits queries, not `startActivity`.
 */
interface SettingsLinks {
    /** Opens the dad's email app on [mail]; `false` when no app takes it, for the fallback with the address. */
    fun contact(mail: ContactMail): Boolean

    /** Opens [url] in the dad's browser; nothing happens with no browser. */
    fun open(url: String)

    /** Opens the Play listing in the Play Store app, or the web page if no app takes the store's link. */
    fun rate(listing: PlayListing)

    /** The system's share sheet, with iOS's message and the listing's page: text only, no file. */
    fun tellAFriend(listing: PlayListing)

    /** DadSaga's notifications in the phone's settings (ADR-0111 §7); nothing if no activity answers. */
    fun openNotificationSettings()
}

/** [SettingsLinks] through intents from this composition's context; the texts in the language shown. */
@Composable
fun rememberSettingsLinks(): SettingsLinks {
    val context = LocalContext.current
    return remember(context) { IntentSettingsLinks(context) }
}

private class IntentSettingsLinks(
    private val context: Context,
) : SettingsLinks {
    override fun contact(mail: ContactMail): Boolean {
        val resources = context.resourcesInAppLanguage()
        val intent =
            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
                .putExtra(Intent.EXTRA_EMAIL, arrayOf(mail.address))
                .putExtra(Intent.EXTRA_SUBJECT, Strings.dadsagaFeedback.resolve(resources))
                .putExtra(Intent.EXTRA_TEXT, mail.body)
        return started(intent)
    }

    override fun open(url: String) {
        started(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    override fun rate(listing: PlayListing) {
        if (!started(Intent(Intent.ACTION_VIEW, Uri.parse(listing.storeUri)))) open(listing.webUrl)
    }

    override fun tellAFriend(listing: PlayListing) {
        val resources = context.resourcesInAppLanguage()
        val send =
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, SHARE_SUBJECT)
                .putExtra(Intent.EXTRA_TEXT, "${Strings.aboutDescription.resolve(resources)}\n${listing.webUrl}")
        started(Intent.createChooser(send, Strings.tellAFriend.resolve(resources)))
    }

    override fun openNotificationSettings() {
        started(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
        )
    }

    private fun started(intent: Intent): Boolean =
        try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }

    private companion object {
        /** iOS's subject, the app's name in both languages. */
        const val SHARE_SUBJECT = "DadSaga"
    }
}
