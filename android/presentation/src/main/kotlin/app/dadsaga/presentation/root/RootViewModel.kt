package app.dadsaga.presentation.root

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dadsaga.application.GetProfileUseCase
import app.dadsaga.localization.Strings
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
 * The root (ADR-0096 §3): reads the profile once it is made, and opens onboarding, the four tabs or the calm screen.
 * Any throw of the read shows the calm screen and is logged; only `null` opens onboarding (ADR-0088 §4). It imports
 * neither Compose nor `android.*`, so its tests run on the JVM.
 *
 * @param logUnavailable logs why the store didn't open; never given the dad's data.
 * @param scope where the reads run, cancelled when the view model is cleared.
 */
class RootViewModel(
    private val getProfile: GetProfileUseCase,
    private val logUnavailable: (Throwable) -> Unit,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : ViewModel(scope) {
    private val mutableState = MutableStateFlow<RootViewState>(RootViewState.Loading)
    val state: StateFlow<RootViewState> = mutableState.asStateFlow()
    private var onboarding: ViewModelSession? = null
    private var tabs: ViewModelSession? = null

    init {
        load()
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

    /** Selects a tab; only the tabs have one. */
    fun select(tab: RootTab) {
        mutableState.update { if (it is RootViewState.Home) it.copy(selectedTab = tab) else it }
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
     * first asks while the tabs show, kept across the Activity's recreations, and ended when the root is cleared (and,
     * from 2.9b, when it leaves the tabs). `null` outside the tabs.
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
    }

    // A broad catch, as ADR-0088 §4 asks: whatever the store throws, the dad sees the calm screen.
    @Suppress("TooGenericExceptionCaught")
    private fun load() {
        viewModelScope.launch {
            val next =
                try {
                    if (getProfile.execute() == null) RootViewState.Onboarding else home()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    logUnavailable(error)
                    UNAVAILABLE
                }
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
