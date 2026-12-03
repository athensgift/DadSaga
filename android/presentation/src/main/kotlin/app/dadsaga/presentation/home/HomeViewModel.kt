package app.dadsaga.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dadsaga.application.HomeOverview
import app.dadsaga.application.JournalInput
import app.dadsaga.application.ProgressChange
import app.dadsaga.localization.Strings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
 * Home (ADR-0098 §3, ADR-0099 §4), iOS's `HomeViewModel` as far as 2.6b goes: reads home's one query when Adventure
 * shows, when the screen starts again, at midnight and when another child is chosen, and shows it; opens a card's sheet
 * and records it with the sheet's child; opens and closes "When life changes". It imports neither Compose nor
 * `android.*`, so its tests run on the JVM. Its actions run on the main thread, as the screen's are.
 *
 * @param useCases what home reads and records.
 * @param shown whether Adventure is the tab shown, from the root (`RootViewModel.shows`): `true` reads again, as iOS's
 *   `onAppear`; a recreation of the Activity emits nothing new.
 * @param now read for home's day at each read.
 * @param zone the phone's zone, which a first's day is read in.
 * @param scope where the reads run, cancelled when the view model is cleared.
 */
class HomeViewModel(
    private val useCases: HomeUseCases,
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

    /** The overview of the last read shown, which a card's sheet is made from, as iOS's. */
    private var overview: HomeOverview? = null

    init {
        viewModelScope.launch {
            shown.distinctUntilChanged().collect { isShown ->
                // `false` is iOS's `leftForAnotherTab`: 2.6c counts the departures there for the Undo bar.
                if (isShown) {
                    // iOS's visit number moves on as the tab appears: "When life changes" starts closed again.
                    updateLoaded { it.copy(situationalOpen = false) }
                    load()
                }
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
        updateLoaded { it.copy(situationalOpen = false) }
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

    override fun selectCard(id: String) {
        // Nothing replaces a sheet that saves.
        if (openSheet()?.isRecording == true) return
        val card = overview?.let { sheetCard(id, it) } ?: return
        updateLoaded { it.copy(sheet = HomeSheet(card)) }
    }

    /** A quest of the overview, else a boss of its world, the situational ones included, as iOS's `select(cardID:)`. */
    private fun sheetCard(
        id: String,
        overview: HomeOverview,
    ): SheetCard? =
        overview.quests.firstOrNull { it.id == id }?.let { HomeSheetMaker.quest(it, overview) }
            ?: (overview.bosses + overview.situationalBosses)
                .firstOrNull { it.id == id }
                ?.let { HomeSheetMaker.boss(it, overview) }

    override fun dismissSheet() {
        // A save under way can't be closed: it writes everything anyway (ADR-0055 on ADR-0050).
        updateLoaded { if (it.sheet?.isRecording == true) it else it.copy(sheet = null) }
    }

    override fun completeSelectedQuest() {
        val card = openSheet()?.card as? QuestDetail ?: return
        viewModelScope.launch {
            record { useCases.completeQuest.execute(card.id, card.childID, now(), JournalInput.EMPTY) }
        }
    }

    override fun defeatSelectedBoss() {
        val card = openSheet()?.card as? BossDetail ?: return
        if (card.recorded != null) return
        viewModelScope.launch {
            record { useCases.defeatBoss.execute(card.id, card.childID, now(), JournalInput.EMPTY) }
        }
    }

    override fun setSituationalOpen(open: Boolean) {
        updateLoaded { it.copy(situationalOpen = open) }
    }

    private fun openSheet(): HomeSheet? = (mutableState.value as? HomeViewState.Loaded)?.sheet

    private inline fun updateLoaded(change: (HomeViewState.Loaded) -> HomeViewState.Loaded) {
        val loaded = mutableState.value as? HomeViewState.Loaded ?: return
        mutableState.value = change(loaded)
    }

    private inline fun updateSheet(change: (HomeSheet) -> HomeSheet) {
        updateLoaded { loaded -> loaded.sheet?.let { loaded.copy(sheet = change(it)) } ?: loaded }
    }

    /**
     * iOS's `record`: nothing while a save is under way, so a second tap records once; the error goes as the save
     * starts, so the same error again is announced again; then home reads again, and the sheet closes once the card
     * shows what was recorded. A failure keeps the sheet open with "Couldn't save". The change is 2.6c's to celebrate
     * and offer to undo. A broad catch, as iOS's: whatever the save throws, the dad sees one calm message and can try
     * again.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private suspend fun record(action: suspend () -> ProgressChange): ProgressChange? {
        if (openSheet()?.isRecording != false) return null
        updateSheet { it.copy(isRecording = true, error = null) }
        return try {
            val change = action()
            load().join()
            updateLoaded { it.copy(sheet = null) }
            change
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            updateSheet { it.copy(error = Strings.saveFailed) }
            null
        } finally {
            updateSheet { it.copy(isRecording = false) }
        }
    }

    /**
     * Reads home again; a save waits for the returned job, so the sheet closes on the card's new footnote. A broad
     * catch, as iOS's: whatever the read throws, home keeps what it showed, or says the content failed to load. Nothing
     * is logged, as on iOS: the overview is the dad's data.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun load(): Job {
        generation += 1
        val number = generation
        readsUnderWay += 1
        return viewModelScope.launch {
            try {
                val overview =
                    try {
                        useCases.getOverview.execute(selectedChildID, null, now())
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
                // iOS keys the row by the child and the world: a read that brings another closes it.
                val sameRow =
                    this@HomeViewModel.overview?.let {
                        it.child.id == overview.child.id && it.shownWorld?.id == overview.shownWorld?.id
                    } ?: false
                this@HomeViewModel.overview = overview
                val content = HomeContentMaker.make(overview, zone())
                // A read keeps the sheet and the row as they were (ADR-0099 §4): coming back leaves an open sheet.
                val before = mutableState.value as? HomeViewState.Loaded
                mutableState.value =
                    before?.copy(content = content, situationalOpen = before.situationalOpen && sameRow)
                        ?: HomeViewState.Loaded(content)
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
