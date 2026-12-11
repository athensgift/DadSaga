package app.dadsaga.presentation.root

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dadsaga.application.AppLink
import app.dadsaga.application.GetPreferencesUseCase
import app.dadsaga.application.GetProfileUseCase
import app.dadsaga.domain.Preferences
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.PreferencesChoice
import app.dadsaga.presentation.shared.UnsavedScope
import app.dadsaga.presentation.shared.UnsavedWork
import app.dadsaga.presentation.shared.ViewModelSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The root (ADR-0096 §3, ADR-0109 §3, §9): reads the dad's preferences, then the profile, once it is made, and opens
 * onboarding, the four tabs or the calm screen. Any throw of the profile's read shows the calm screen and is logged;
 * only `null` opens onboarding (ADR-0088 §4). It holds the preferences every screen draws with. It imports neither
 * Compose nor `android.*`, so its tests run on the JVM.
 *
 * @param logUnavailable logs why the store didn't open; never given the dad's data.
 * @param getPreferences never throws: a preference that can't be read is its default (ADR-0089 §7).
 * @param onSagaGone called when the saga the tabs showed is gone, by a start over or an import: the container forgets
 *   the child and world home showed (ADR-0106 §8) and closes the film sheet (ADR-0123 §1).
 * @param onLinkOpening called as a link is handed to home: the container closes the film sheet (ADR-0123 §1).
 * @param scope where the reads run, cancelled when the view model is cleared.
 */
@Suppress("TooManyFunctions") // The screen's actions and the tabs' and onboarding's hand-backs, one function each.
class RootViewModel(
    private val getProfile: GetProfileUseCase,
    private val logUnavailable: (Throwable) -> Unit,
    private val getPreferences: GetPreferencesUseCase = GetPreferencesUseCase { Preferences.DEFAULT },
    private val onSagaGone: () -> Unit = {},
    private val onLinkOpening: () -> Unit = {},
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : ViewModel(scope) {
    private val mutableState = MutableStateFlow<RootViewState>(RootViewState.Loading)
    val state: StateFlow<RootViewState> = mutableState.asStateFlow()
    private val mutablePreferences = MutableStateFlow(PreferencesChoice())

    /** The dad's look and haptics: the defaults until read, then each change Settings makes, shown at once. */
    val preferences: StateFlow<PreferencesChoice> = mutablePreferences.asStateFlow()
    private var preferencesRead = false
    private var onboarding: ViewModelSession? = null
    private var tabs: ViewModelSession? = null

    /** What a link waits for (ADR-0050 §4). */
    val unsavedWork = UnsavedWork()

    /** The newest link from outside the app, until nothing would be lost by opening it. */
    private var waitingLink: AppLink? = null
    private val pendingLink = MutableStateFlow<AppLink?>(null)
    private val mutableLinksOpened = MutableStateFlow(0)

    /** How many links were handed to home: each closes what the screens keep open themselves (`rememberUntilLink`). */
    val linksOpened: StateFlow<Int> = mutableLinksOpened.asStateFlow()

    /** The links home opens, kept here until it has: home may not be there yet (ADR-0113 §4). */
    val links = RootLinks(pendingLink.asStateFlow(), unsavedWork, ::linkHandled)

    init {
        load()
        viewModelScope.launch { unsavedWork.held.collect { handOverLink() } }
    }

    /**
     * A URL the app was opened with: a tapped weekly note, or another app. Anything that isn't a DadSaga link, or any
     * link before the family exists, is ignored; while the app loads, or can't open the store, the link waits for home.
     * While something saves or holds unsaved changes it waits too, and the newest link is the one that waits
     * (ADR-0023, ADR-0050 §4).
     */
    fun open(url: String) {
        if (mutableState.value == RootViewState.Onboarding) return
        waitingLink = AppLink.of(url) ?: return
        handOverLink()
    }

    /**
     * Hands the waiting link to home once nothing is held. "My family" is the one editor that isn't a sheet over its
     * tab, so the dad may have left it for another: once the link waits for it alone, it comes forward. Never while an
     * editor is open elsewhere, which the switch would hide (ADR-0061 §2, ADR-0113 §4).
     */
    private fun handOverLink() {
        val link = waitingLink ?: return
        val held = unsavedWork.held.value
        if (held == setOf(UnsavedScope.FAMILY)) select(RootTab.SETTINGS)
        if (held.isNotEmpty()) return
        waitingLink = null
        // What floats over every tab closes as the screens' own sheets do: the film sheet, its film stopped
        // (ADR-0123 §1).
        onLinkOpening()
        mutableLinksOpened.value += 1
        select(RootTab.ADVENTURE)
        pendingLink.value = link
    }

    private fun linkHandled(link: AppLink) {
        pendingLink.compareAndSet(link, null)
    }

    private fun dropLinks() {
        waitingLink = null
        pendingLink.value = null
    }

    /**
     * "Try again" on the calm screen: reads again through a new open of the store. Does nothing elsewhere, so a second
     * tap while it reads is ignored. Called on the main thread, as the screen's actions are.
     */
    fun retry() {
        if (mutableState.value !is RootViewState.Unavailable) return
        mutableState.value = RootViewState.Loading
        load()
    }

    /** The screen started again (iOS's `scenePhase == .active`): while unavailable, reads again, as [retry] does. */
    fun onForeground() = retry()

    /** Selects a tab; only the tabs have one, and not while they are held. */
    fun select(tab: RootTab) {
        mutableState.update { if (it is RootViewState.Home && !it.tabsHeld) it.copy(selectedTab = tab) else it }
    }

    /** Settings changed a preference: shown at once; Settings stores it. */
    fun preferencesChanged(choice: PreferencesChoice) {
        mutablePreferences.value = choice
    }

    /**
     * The saga was deleted (ADR-0109 §9): the tabs' session ends and onboarding opens, with a session of its own. Does
     * nothing outside the tabs.
     */
    fun startedOver() {
        if (mutableState.value !is RootViewState.Home) return
        endTabs()
        onSagaGone()
        mutableState.value = RootViewState.Onboarding
    }

    /**
     * An imported saga took the place of the one shown (ADR-0109 §9): the tabs' session, or onboarding's, ends, and the
     * tabs open on Adventure as a new generation, so each is built anew. Does nothing elsewhere.
     */
    fun sagaImported() {
        val generation =
            when (val current = mutableState.value) {
                is RootViewState.Home -> current.generation + 1
                RootViewState.Onboarding -> 0
                else -> return
            }
        endTabs()
        endOnboarding()
        onSagaGone()
        mutableState.value = home().copy(generation = generation)
    }

    /** A copy is being made, saved or imported: until it ends the tabs can't change and links wait (ADR-0109 §8). */
    fun setTabsHeld(held: Boolean) {
        mutableState.update { if (it is RootViewState.Home) it.copy(tabsHeld = held) else it }
        unsavedWork.set(UnsavedScope.DATA_TRANSFER, held)
    }

    /** Back from Map, Timeline or Settings (ADR-0096 §5). */
    fun backToAdventure() = select(RootTab.ADVENTURE)

    /**
     * Where onboarding's view model lives (ADR-0097 §5): made when the onboarding screen first asks, and kept across
     * the Activity's recreations until onboarding finishes. A later onboarding gets a new one. `null` outside
     * onboarding, so a screen still drawn as it leaves (an animation out) never starts a session nothing would end.
     */
    fun onboardingSession(): ViewModelSession? =
        if (mutableState.value == RootViewState.Onboarding) {
            onboarding ?: ViewModelSession().also { onboarding = it }
        } else {
            null
        }

    /**
     * Where the tabs' view models live (ADR-0098 §2): home's now, the timeline's and Settings' later. Made when a tab
     * first asks while the tabs show, kept across the Activity's recreations, and ended when the root is cleared or
     * leaves the tabs, by a start over or an import (ADR-0109 §9). `null` outside the tabs.
     */
    fun tabsSession(): ViewModelSession? =
        if (mutableState.value is RootViewState.Home) {
            tabs ?: ViewModelSession().also { tabs = it }
        } else {
            null
        }

    /**
     * Whether [tab] is the tab shown (ADR-0098 §2): the root owns the selection, so it says when a tab shows. Emits
     * once per change, so a recreation of the Activity reads nothing again.
     */
    fun shows(tab: RootTab): Flow<Boolean> =
        state.map { it is RootViewState.Home && it.selectedTab == tab }.distinctUntilChanged()

    /**
     * The profile was saved: home opens on Adventure, without reading the store again, and onboarding's session ends.
     * Does nothing outside onboarding.
     */
    fun onboardingFinished() {
        if (mutableState.value != RootViewState.Onboarding) return
        mutableState.value = home()
        endOnboarding()
    }

    override fun onCleared() {
        endOnboarding()
        endTabs()
    }

    private fun endOnboarding() {
        onboarding?.end()
        onboarding = null
    }

    private fun endTabs() {
        tabs?.end()
        tabs = null
        // Their links and their unsaved work went with them.
        dropLinks()
        unsavedWork.endAll()
    }

    // A broad catch, as ADR-0088 §4 asks: whatever the store throws, the dad sees the calm screen.
    @Suppress("TooGenericExceptionCaught")
    private fun load() {
        viewModelScope.launch {
            // Once, before the profile, as iOS's: a retry from the calm screen doesn't read them again.
            if (!preferencesRead) {
                mutablePreferences.value = PreferencesChoice.of(getPreferences.execute())
                preferencesRead = true
            }
            val next =
                try {
                    if (getProfile.execute() == null) RootViewState.Onboarding else home()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    logUnavailable(error)
                    UNAVAILABLE
                }
            if (next == RootViewState.Onboarding) dropLinks()
            mutableState.value = next
        }
    }

    private companion object {
        val UNAVAILABLE =
            RootViewState.Unavailable(
                title = Strings.weCouldntOpenYourSaga,
                message = Strings.sagaUnavailableMessage,
                retry = Strings.tryAgain,
            )

        fun home() =
            RootViewState.Home(
                tabs =
                    listOf(
                        RootTabItem(RootTab.ADVENTURE, Strings.adventure),
                        RootTabItem(RootTab.MAP, Strings.map),
                        RootTabItem(RootTab.TIMELINE, Strings.timeline),
                        RootTabItem(RootTab.SETTINGS, Strings.settings),
                    ),
                selectedTab = RootTab.ADVENTURE,
            )
    }
}
