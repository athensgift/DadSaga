package app.dadsaga.presentation.settings

import app.dadsaga.localization.LocalizedText
import app.dadsaga.presentation.datatransfer.DataExportViewModel
import app.dadsaga.presentation.family.FamilyViewModel
import app.dadsaga.presentation.hero.HeroSettingsViewModel
import app.dadsaga.presentation.reminder.ReminderSettingsViewModel
import app.dadsaga.presentation.shared.AppearanceChoice
import app.dadsaga.presentation.wardrobe.WardrobeViewModel

/**
 * Settings (ADR-0108 §3, §4, ADR-0109 §6): the list, or the page pushed from it. The page is a value here, not a
 * navigation library's entry, so the tab keeps it across a tab switch and the Activity's recreation. The preferences
 * aren't here: they are the root's, shown by the view model's `preferences`.
 *
 * @property page the page open over the list; `null`, the list.
 * @property language the language set now, read again each time the tab shows.
 * @property isConfirmingStartOver the start-over question is open.
 * @property isStartingOver the saga is being deleted: a second tap is ignored.
 * @property errorMessage under "Start over", after a deletion that failed.
 * @property mailFallback no email app took the contact: the address to write to by hand.
 */
data class SettingsViewState(
    val page: SettingsPage? = null,
    val language: LanguageChoice = LanguageChoice.AUTOMATIC,
    val isConfirmingStartOver: Boolean = false,
    val isStartingOver: Boolean = false,
    val errorMessage: LocalizedText? = null,
    val mailFallback: MailFallback? = null,
)

/** A page pushed from Settings, held by its own view model. */
sealed interface SettingsPage {
    data class Hero(
        val model: HeroSettingsViewModel,
    ) : SettingsPage

    data class Wardrobe(
        val model: WardrobeViewModel,
    ) : SettingsPage

    data class Family(
        val model: FamilyViewModel,
    ) : SettingsPage

    /** "Export and import" (ADR-0109 §8). */
    data class Data(
        val model: DataExportViewModel,
    ) : SettingsPage

    /** "Weekly reminder" (ADR-0111 §8). */
    data class Reminder(
        val model: ReminderSettingsViewModel,
    ) : SettingsPage
}

/** The rows that push a page: "Weekly reminder", "Hero & family"'s, in iOS's order, and "Export and import". */
enum class SettingsRow { REMINDER, HERO, WARDROBE, FAMILY, DATA }

/**
 * What Settings' rows open outside the app (ADR-0109 §6), built once from [AppInfo]; each `null` hides its row.
 *
 * @property contact "Contact us".
 * @property playListing the Play listing's page, for "Rate DadSaga" and "Tell a friend".
 * @property privacyPolicy the policy's page, in the language shown.
 * @property version "0.1.0": the version only, the owner's choice; the build is in the contact email and the Saga's
 *   copy.
 */
data class SettingsContent(
    val contact: ContactMail?,
    val playListing: PlayListing?,
    val privacyPolicy: LocalizedText?,
    val version: String,
) {
    companion object {
        fun of(info: AppInfo): SettingsContent =
            SettingsContent(
                contact =
                    info.feedbackAddress?.let {
                        ContactMail(
                            address = it,
                            body = "\n\n—\nDadSaga ${info.version} (${info.build}) · Android ${info.androidRelease}",
                        )
                    },
                playListing = info.packageName?.let(::PlayListing),
                privacyPolicy = info.privacyPolicy,
                version = info.version,
            )
    }
}

/**
 * An email to DadSaga, written in the dad's own email app: the address, the subject in the language shown, and a body
 * with only the app's and Android's versions, no child data and no identifier (ADR-0004).
 */
data class ContactMail(
    val address: String,
    val body: String,
)

/** The app's Play listing (ADR-0109 §6), from its id: the Play Store app's link, and the web page if none takes it. */
data class PlayListing(
    val packageName: String,
) {
    val storeUri: String get() = "market://details?id=$packageName"
    val webUrl: String get() = "https://play.google.com/store/apps/details?id=$packageName"
}

/** iOS's `MailFallback`: the address in the alert's title, with "Copy address" and "OK". */
data class MailFallback(
    val title: LocalizedText,
    val address: String,
)

/** What Settings does. */
interface SettingsActions {
    /** Opens [row]'s page; ignored while a page is open. */
    fun open(row: SettingsRow)

    /** Back from the page; ignored while Export and import works. */
    fun closePage()

    fun setLanguage(choice: LanguageChoice)

    fun setAppearance(choice: AppearanceChoice)

    fun setHapticsEnabled(isEnabled: Boolean)

    fun askToStartOver()

    /** The question was cancelled or dismissed. */
    fun cancelStartOver()

    /** "Delete everything". */
    fun startOver()

    /** No app took the email: the fallback opens with the address. */
    fun mailFailed()

    fun closeMailFallback()
}
