package app.dadsaga.presentation.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dadsaga.application.HomeOverview
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.HomeChoice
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
import java.util.UUID

/**
 * The map tab (ADR-0106 §4): every world for the child home shows, each open at any time (ADR-0061 §3). It reads
 * home's one query for the child and world [choice] holds, and a world chosen goes into [choice] for home to read. It
 * imports neither Compose nor `android.*`, so its tests run on the JVM. Its actions run on the main thread, as the
 * screen's are.
 *
 * @param useCases what the map reads.
 * @param shown whether Map is the tab shown, from the root (`RootViewModel.shows`): `true` reads again, as iOS's
 *   `.task`. A recreation of the Activity emits nothing new.
 * @param choice which child and world home shows, shared with home (ADR-0106 §2).
 * @param now read for the child's age at each read.
 * @param scope where the reads run, cancelled when the view model is cleared.
 */
class MapViewModel(
    private val useCases: MapUseCases,
    shown: Flow<Boolean>,
    private val choice: HomeChoice,
    private val now: () -> Instant = Instant::now,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : ViewModel(scope),
    MapActions {
    private val mutableState = MutableStateFlow<MapViewState>(MapViewState.Loading)
    val state: StateFlow<MapViewState> = mutableState.asStateFlow()

    /** Each read takes a number; only the latest may change the screen, as home's (ADR-0098 §3). */
    private var generation = 0

    /** The overview of the map on screen, which a world chosen is checked against. */
    private var overview: HomeOverview? = null

    /** Whether Map is the tab shown: a start after a stop for the background reads again only then. */
    private var isShown = false

    /** The screen was stopped for the background, not for a recreation; kept here, as home's is. */
    private var stoppedForBackground = false

    init {
        viewModelScope.launch {
            shown.distinctUntilChanged().collect { isShown ->
                this@MapViewModel.isShown = isShown
                if (isShown) {
                    showChoice()
                    load()
                }
            }
        }
    }

    override fun retry() {
        if (mutableState.value !is MapViewState.Failed) return
        mutableState.value = MapViewState.Loading
        load()
    }

    override fun selectChild(id: UUID) {
        // The read's new number makes any read still running for the child chosen before stale.
        if (choice.chooseChild(id)) load()
    }

    override fun choose(worldID: String) {
        val overview = overview ?: return
        choice.showWorld(worldID, overview)
    }

    /** The map's screen stopped. [forRecreation] is a stop the Activity makes only to be made again: no read after. */
    fun screenStopped(forRecreation: Boolean) {
        if (!forRecreation) stoppedForBackground = true
    }

    /** The map's screen started: after a stop for the background it reads again, as iOS's `appBecameActive`. */
    fun screenStarted() {
        if (!stoppedForBackground) return
        stoppedForBackground = false
        if (isShown) load()
    }

    /**
     * Reads the map again. A broad catch, as home's: whatever the read throws, a map that loaded stays, or the content
     * failed to load. Nothing is logged: the overview is the dad's data.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun load() {
        generation += 1
        val number = generation
        // The choice is shared with home: a read that home's choice, or a world chosen here, overtook is dropped, so it
        // can't settle the choice back to what it read (ADR-0106 §2).
        val asked = choice.selection
        val version = choice.version
        viewModelScope.launch {
            val overview =
                try {
                    useCases.getOverview.execute(asked.childID, asked.worldID, now())
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    if (number == generation) {
                        if (choice.version == version) {
                            failed()
                        } else {
                            overtaken()
                        }
                    }
                    return@launch
                }
            if (number != generation) return@launch
            if (choice.version != version) {
                overtaken()
                return@launch
            }
            if (overview == null) {
                mutableState.value = MapViewState.Failed(Strings.noProfileFound, Strings.tryAgain)
                return@launch
            }
            choice.settle(overview)
            this@MapViewModel.overview = overview
            mutableState.value = MapViewState.Loaded(MapContentMaker.make(overview))
        }
    }

    /**
     * The other tab changed the choice while this read ran, or a failure there went back: the read is dropped, and a
     * tab on screen reads what the choice is now rather than wait in what it showed (ADR-0106 §2).
     */
    private fun overtaken() {
        if (isShown) load()
    }

    /**
     * Shows home's choice before the read for it ends (ADR-0106, as built): a world chosen on home, or its way back,
     * is marked at once on the map shown; another child's map isn't drawn until it is read.
     */
    private fun showChoice() {
        val overview = overview ?: return
        if (mutableState.value !is MapViewState.Loaded) return
        val selection = choice.selection
        mutableState.value =
            if (selection.childID != null && selection.childID != overview.child.id) {
                MapViewState.Loaded(MapContentMaker.make(overview), awaitsChoice = true)
            } else {
                MapViewState.Loaded(
                    MapContentMaker.make(overview, selection.worldID ?: overview.adventure.currentWorld?.id),
                )
            }
    }

    /** A map that loaded once stays as it was, and a child chosen for this read goes with it. */
    private fun failed() {
        if (mutableState.value is MapViewState.Loaded) {
            choice.revert()
            showChoice()
            (mutableState.value as? MapViewState.Loaded)?.let { mutableState.value = it.copy(awaitsChoice = false) }
        } else {
            mutableState.value = MapViewState.Failed(Strings.contentFailedToLoad, Strings.tryAgain)
        }
    }
}
