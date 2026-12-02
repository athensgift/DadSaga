package app.dadsaga.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dadsaga.application.GetHomeOverviewUseCase
import app.dadsaga.localization.Strings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/**
 * Home (ADR-0098 §3), iOS's `HomeViewModel` as far as 2.6a goes: reads home's one query when Adventure shows, when the
 * screen starts again, at midnight and when another child is chosen, and shows it. It imports neither Compose nor
 * `android.*`, so its tests run on the JVM. Its actions run on the main thread, as the screen's are.
 *
 * @param shown whether Adventure is the tab shown, from the root (`RootViewModel.shows`): `true` reads again, as iOS's
 *   `onAppear`; a recreation of the Activity emits nothing new.
 * @param now read for home's day at each read.
 * @param zone the phone's zone, which a first's day is read in.
 * @param scope where the reads run, cancelled when the view model is cleared.
 */
class HomeViewModel(
    private val getOverview: GetHomeOverviewUseCase,
    shown: Flow<Boolean>,
    private val now: () -> Instant = Instant::now,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : ViewModel(scope),
    HomeActions {
    private val mutableState = MutableStateFlow<HomeViewState>(HomeViewState.Loading)
    val state: StateFlow<HomeViewState> = mutableState.asStateFlow()

    /** The child whose adventure is shown; the first child until the dad picks another. */
    private var selectedChildID: UUID? = null

    /** The child of the content on screen, for a read that fails after another child was chosen. */
    private var shownChildID: UUID? = null

    /**
     * Each read takes a number; only the latest may change the screen, so an older read that ends last (home shown
     * again while another child is chosen) can't put back what it read.
     */
    private var generation = 0

    /** Reads under way: coming back starts none while one is. */
    private var readsUnderWay = 0

    /**
     * The screen was stopped for the background, not for a recreation. Kept here, as the view model outlives the
     * Activity: a recreation while in the background (night mode at sunrise, a language changed in Settings) would lose
     * it in the composition, and home would show yesterday on coming back.
     */
    private var stoppedForBackground = false

    init {
        viewModelScope.launch {
            shown.distinctUntilChanged().collect { isShown ->
                // `false` is iOS's `leftForAnotherTab`: 2.6c counts the departures there for the Undo bar.
                if (isShown) load()
            }
        }
    }

    override fun retry() {
        if (mutableState.value !is HomeViewState.Failed) return
        mutableState.value = HomeViewState.Loading
        load()
    }

    override fun selectChild(id: UUID) {
        if (id == selectedChildID) return
        selectedChildID = id
        // The read's new number makes any read still running for the child chosen before stale: it can't put that
        // child back once it ends. iOS moves the number on here too, as its setter's read starts a moment later.
        load()
    }

    /**
     * Home's screen stopped. [forRecreation] is a stop the Activity makes only to be made again (a turned phone): it
     * reads nothing on the next start, as ADR-0061 asks.
     */
    fun screenStopped(forRecreation: Boolean) {
        if (!forRecreation) stoppedForBackground = true
    }

    /** Home's screen started: after a stop for the background it reads again, as iOS's `appBecameActive`. */
    fun screenStarted() {
        if (!stoppedForBackground) return
        stoppedForBackground = false
        onForeground()
    }

    override fun onForeground() {
        if (mutableState.value == HomeViewState.Loading || readsUnderWay > 0) return
        load()
    }

    // A broad catch, as iOS's: whatever the read throws, home keeps what it showed, or says the content failed to
    // load. Nothing is logged, as on iOS: the overview is the dad's data.
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun load() {
        generation += 1
        val number = generation
        readsUnderWay += 1
        viewModelScope.launch {
            try {
                val overview =
                    try {
                        getOverview.execute(selectedChildID, null, now())
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        if (number == generation) failed()
                        return@launch
                    }
                if (number != generation) return@launch
                if (overview == null) {
                    mutableState.value = HomeViewState.Failed(Strings.noProfileFound, Strings.tryAgain)
                    return@launch
                }
                selectedChildID = overview.child.id
                shownChildID = overview.child.id
                mutableState.value = HomeViewState.Loaded(HomeContentMaker.make(overview, zone()))
            } finally {
                readsUnderWay -= 1
            }
        }
    }

    /**
     * A home that loaded once stays as it was: what it shows is still the dad's saga, only not refreshed, and a child
     * chosen for this read goes with it. Otherwise the content failed to load.
     */
    private fun failed() {
        if (mutableState.value is HomeViewState.Loaded) {
            selectedChildID = shownChildID
        } else {
            mutableState.value = HomeViewState.Failed(Strings.contentFailedToLoad, Strings.tryAgain)
        }
    }
}
