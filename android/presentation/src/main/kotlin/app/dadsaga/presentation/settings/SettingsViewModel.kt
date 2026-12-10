package app.dadsaga.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dadsaga.application.SavePreferencesUseCase
import app.dadsaga.application.StartOverUseCase
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.family.FamilyViewModel
import app.dadsaga.presentation.shared.AppearanceChoice
import app.dadsaga.presentation.shared.PreferencesChoice
import app.dadsaga.presentation.shared.UnsavedScope
import app.dadsaga.presentation.shared.UnsavedWork
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant

/**
 * What Settings hands back to the root (ADR-0109 §3, §9), and the preferences the root holds. Plain functions of the
 * root, which outlives the Activity, never the Activity.
 *
 * @property preferences the root's, shown by every screen.
 * @property onPreferencesChanged shows a change at once, before it is stored.
 * @property onStartedOver the saga is gone: the root opens onboarding.
 * @property onSagaImported an imported saga took this one's place: the root builds the tabs anew.
 * @property onWorking a copy is being made, saved or imported: the root holds the tabs and links.
 * @property unsavedWork where "My family" with changes holds links back (ADR-0113 §4).
 */
class SettingsRoot(
    val preferences: StateFlow<PreferencesChoice>,
    val onPreferencesChanged: (PreferencesChoice) -> Unit,
    val onStartedOver: () -> Unit,
    val onSagaImported: () -> Unit,
    val onWorking: (Boolean) -> Unit,
    val unsavedWork: UnsavedWork = UnsavedWork(),
)

/** What Settings' own rows run (ADR-0109 §3, §7). */
class SettingsUseCases(
    val savePreferences: SavePreferencesUseCase,
    val startOver: StartOverUseCase,
)

/**
 * The Settings tab (ADR-0108 §4, ADR-0109): the list, its preferences, Start over, and the page open over it. A page's
 * view model is made through [pages] when its row is tapped, in this view model's scope, so a save the page started
 * finishes after it closes. It imports neither Compose nor `android.*`, so its tests run on the JVM. Its actions run on
 * the main thread.
 *
 * @param shown whether Settings is the tab shown, from the root (`RootViewModel.shows`): `true` tells the open page,
 *   as iOS's `.task` runs again when the tab appears, and reads the language again, which the system's page may have
 *   changed. A recreation of the Activity emits nothing new.
 * @param scope where the pages and the saves run, cancelled when the view model is cleared.
 */
@Suppress("LongParameterList") // The pages, the tab, the root, the use cases, the language, the app and the clock.
class SettingsViewModel(
    private val pages: SettingsPages,
    shown: Flow<Boolean>,
    private val root: SettingsRoot,
    private val useCases: SettingsUseCases,
    private val language: AppLanguage,
    appInfo: AppInfo,
    private val now: () -> Instant = Instant::now,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : ViewModel(scope),
    SettingsActions {
    private val mutableState = MutableStateFlow(SettingsViewState(language = language.current()))
    val state: StateFlow<SettingsViewState> = mutableState.asStateFlow()

    /** The root's preferences, every change made here shown at once. */
    val preferences: StateFlow<PreferencesChoice> = root.preferences

    /** The rows that open outside the app, and the version. */
    val content: SettingsContent = SettingsContent.of(appInfo)

    /** Saves wait in turn, in the order they were asked for (a fair lock), so the store ends with the newest choice. */
    private val saves = Mutex()

    init {
        viewModelScope.launch {
            shown.distinctUntilChanged().collect { isShown ->
                if (!isShown) {
                    leftForAnotherTab()
                    return@collect
                }
                readLanguage()
                (mutableState.value.page as? SettingsPage.Wardrobe)?.model?.settingsShown()
            }
        }
        val familyHolds =
            state.map { it.page }.distinctUntilChanged().flatMapLatest { page ->
                (page as? SettingsPage.Family)?.model?.state?.map { it.holdsLinks } ?: flowOf(false)
            }
        root.unsavedWork.follow(UnsavedScope.FAMILY, familyHolds, viewModelScope)
    }

    /**
     * Another tab: Export and import, unless it works, closes and its copy in the cache goes (ADR-0109 §8), an import's
     * question with it. The other questions are modal, so only a link takes the dad away from one: it isn't there when
     * he comes back (iOS's `linkWillOpen`, ADR-0113 §6). The other pages stay open.
     */
    private fun leftForAnotherTab() {
        cancelStartOver()
        closeMailFallback()
        when (val page = mutableState.value.page) {
            is SettingsPage.Data -> closePage()
            is SettingsPage.Family -> page.model.cancelDeletion()
            else -> Unit
        }
    }

    override fun open(row: SettingsRow) {
        if (mutableState.value.page != null) return
        val page =
            when (row) {
                SettingsRow.REMINDER -> {
                    SettingsPage.Reminder(pages.makeReminder(viewModelScope))
                }

                SettingsRow.HERO -> {
                    SettingsPage.Hero(pages.makeHero(viewModelScope))
                }

                SettingsRow.WARDROBE -> {
                    SettingsPage.Wardrobe(pages.makeWardrobe(viewModelScope))
                }

                SettingsRow.FAMILY -> {
                    SettingsPage.Family(family())
                }

                SettingsRow.DATA -> {
                    SettingsPage.Data(
                        pages.makeDataExport(viewModelScope, root.onWorking, root.onSagaImported),
                    )
                }
            }
        mutableState.update { it.copy(page = page) }
    }

    /** My family closes itself, and only itself: a late close from a page already gone closes no other. */
    private fun family(): FamilyViewModel {
        var made: FamilyViewModel? = null
        made =
            pages.makeFamily(viewModelScope) {
                if ((mutableState.value.page as? SettingsPage.Family)?.model === made) closePage()
            }
        return made
    }

    override fun closePage() {
        val data = (mutableState.value.page as? SettingsPage.Data)?.model
        if (data != null) {
            if (data.isWorking) return
            data.closed()
        }
        mutableState.update { it.copy(page = null) }
    }

    /**
     * The screen started again, back from Android's own per-app language page, say: the language is read again, as
     * the tab showing reads it (ADR-0109 §5).
     */
    fun screenStarted() = readLanguage()

    private fun readLanguage() {
        mutableState.update { it.copy(language = language.current()) }
    }

    /**
     * Shown here at once; the system then recreates the Activity in the new language (ADR-0109 §5). Compared with
     * Android's choice, not the row's, which the system's page may have changed behind it.
     */
    override fun setLanguage(choice: LanguageChoice) {
        if (choice == language.current()) {
            readLanguage()
            return
        }
        mutableState.update { it.copy(language = choice) }
        language.set(choice)
    }

    override fun setAppearance(choice: AppearanceChoice) = change(preferences.value.copy(appearance = choice))

    override fun setHapticsEnabled(isEnabled: Boolean) = change(preferences.value.copy(isHapticsEnabled = isEnabled))

    override fun askToStartOver() {
        mutableState.update { it.copy(errorMessage = null, isConfirmingStartOver = true) }
    }

    override fun cancelStartOver() {
        mutableState.update { it.copy(isConfirmingStartOver = false) }
    }

    /**
     * Deletes the saga. On success the root opens onboarding, which takes this tab away, so nothing runs after that.
     * A failure leaves the dad where he was, with the calm sentence under the row: any failure of the store is
     * "nothing changed", as iOS's `catch`.
     */
    @Suppress("TooGenericExceptionCaught")
    override fun startOver() {
        if (mutableState.value.isStartingOver) return
        mutableState.update { it.copy(isConfirmingStartOver = false, isStartingOver = true) }
        viewModelScope.launch {
            try {
                useCases.startOver.execute(now())
                mutableState.update { it.copy(isStartingOver = false) }
                root.onStartedOver()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.update {
                    it.copy(
                        isStartingOver = false,
                        errorMessage = Strings.deleteFailedNothingChanged,
                    )
                }
            }
        }
    }

    override fun mailFailed() {
        val contact = content.contact ?: return
        mutableState.update {
            it.copy(
                mailFallback =
                    MailFallback(
                        title = Strings.noEmailApp(LocalizedText.Verbatim(contact.address)),
                        address = contact.address,
                    ),
            )
        }
    }

    override fun closeMailFallback() {
        mutableState.update { it.copy(mailFallback = null) }
    }

    /**
     * Shown by the root at once, then stored. A save that fails is dropped: the screen keeps what it shows, and the
     * next change stores the whole choice again (ADR-0089 §7).
     */
    @Suppress("TooGenericExceptionCaught") // A preference not stored is never the dad's problem to read about.
    private fun change(changed: PreferencesChoice) {
        if (changed == preferences.value) return
        root.onPreferencesChanged(changed)
        viewModelScope.launch {
            saves.withLock {
                try {
                    useCases.savePreferences.execute(changed.toDomain())
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Dropped, as above.
                }
            }
        }
    }
}
