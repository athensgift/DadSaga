package app.dadsaga.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dadsaga.application.HomeOverview
import app.dadsaga.application.JournalInput
import app.dadsaga.application.PickedFile
import app.dadsaga.application.ProgressChange
import app.dadsaga.domain.Skill
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.PhotoLoader
import app.dadsaga.presentation.shared.PickedPhoto
import app.dadsaga.presentation.shared.bilingual
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Home (ADR-0098 §3, ADR-0099 §4, ADR-0100 §4), iOS's `HomeViewModel` as far as 2.6c goes: reads home's one query when
 * Adventure shows, when the screen starts again, at midnight and when another child is chosen, and shows it; opens a
 * card's sheet and records it with the sheet's child; celebrates what it grew while its skill's mark waits, then rises;
 * offers to undo it for a few seconds; shows a new title's card until the dad closes it; opens and closes "When life
 * changes"; folds the done cards until the dad opens one (ADR-0102); keeps the note and photos a sheet's journal takes
 * until they are recorded with its card, and asks before a close loses them (ADR-0103 §9, §10); opens the grid of
 * firsts and a first's page, which records, changes or deletes it (ADR-0104 §8). It imports neither
 * Compose nor `android.*`, so its tests run on the JVM. Its actions run on the main thread, as the screen's are.
 *
 * @param useCases what home reads and writes.
 * @param shown whether Adventure is the tab shown, from the root (`RootViewModel.shows`): `true` reads again, as iOS's
 *   `onAppear`; `false` is iOS's `leftForAnotherTab`. A recreation of the Activity emits nothing new.
 * @param now read for home's day at each read.
 * @param zone the phone's zone, which a first's day is read in.
 * @param undoTime how long "Saved · Undo" stays, read at each offer ([UndoOfferTime]).
 * @param scope where the reads, the writes and the timers run, cancelled when the view model is cleared.
 */
@Suppress("TooManyFunctions")
class HomeViewModel(
    private val useCases: HomeUseCases,
    shown: Flow<Boolean>,
    private val now: () -> Instant = Instant::now,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val undoTime: () -> Duration = { UndoOfferTime.STANDARD },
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

    /**
     * How many times the dad has left Adventure for another tab. The bar offers an Undo only on the visit its save
     * began on (ADR-0021).
     */
    private var departures = 0

    private var celebrationCount = 0

    /** Adventure is the tab shown: a celebration's time runs only then, as iOS's view task does. */
    private var isShown = false
    private var celebrationTimer: Job? = null
    private var undoTimer: Job? = null

    /** The entry the bar's offer takes back. */
    private var undoEventID: UUID? = null

    /** Where the skills' marks wait while their cards are celebrated. */
    private val marks = MarkWaits()

    /**
     * Titles whose card was closed in this session, so a read while the close is being saved can't bring it back. An
     * Undo that takes a title back forgets its card ([takeBack]).
     */
    private val closedTitles = mutableSetOf<String>()

    /** The last celebration TalkBack was given. */
    private var spokenCelebrationID: Int? = null

    /** The title whose card TalkBack was given, while the card is there. */
    private var spokenTitleID: String? = null

    /**
     * The open sheet's photo loads (ADR-0103 §9): cancelled with the sheet, so a load never outlives its draft. A
     * supervisor, so one load's failure leaves the others.
     */
    private var sheetWork: CompletableJob = SupervisorJob(viewModelScope.coroutineContext[Job])

    /** One batch of photos read at a time, in the order picked (ADR-0103, Risks). */
    private val photoBatches = Mutex()

    /** Moves on with every sheet that goes or is replaced: a load that ends later writes nothing into a newer one. */
    private var sheetEpoch = 0

    /** Stored photos, read as large as the screen draws them (ADR-0103 §9). */
    val photoLoader: PhotoLoader get() = useCases.getPhoto

    init {
        viewModelScope.launch {
            shown.distinctUntilChanged().collect { isShown ->
                this@HomeViewModel.isShown = isShown
                if (isShown) {
                    // iOS's visit number moves on as the tab appears: "When life changes" starts closed again, and
                    // every done card folded (ADR-0102 §4).
                    updateLoaded { it.newVisit() }
                    // A celebration that waited off screen plays its whole time now, as iOS's view task starts again.
                    loaded()?.celebration?.let { timeCelebration(it.id) }
                    load()
                } else {
                    leftForAnotherTab()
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
        updateLoaded { it.newVisit() }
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
        overview?.let { HomeSheetMaker.card(id, it, zone()) }?.let { openSheet(HomeSheet(it)) }
    }

    /**
     * Opens [sheet] in place of any other. Nothing replaces a sheet that saves. With none open, a sheet opens during an
     * Undo; the Undo's read makes it again.
     */
    private fun openSheet(sheet: HomeSheet) {
        updateLoaded { loaded ->
            if (loaded.sheet != null && loaded.isSaving) {
                loaded
            } else {
                // A new sheet, with its own draft: nothing of the last one's loads may reach it.
                endSheetWork()
                loaded.copy(sheet = sheet)
            }
        }
    }

    override fun dismissSheet() {
        // A write under way can't be closed: it writes everything anyway (ADR-0055 on ADR-0050).
        val sheet = loaded()?.takeUnless { it.isSaving }?.sheet ?: return
        when {
            !sheet.hasUnsavedChanges -> closeSheet()

            // Photos still loading count: the question asks before they are dropped (ADR-0103 §10).
            sheet.discardAsk == null -> updateSheet { it.copy(discardAsk = DiscardAsk.CLOSE) }
        }
    }

    override fun discardChanges() {
        val loaded = loaded()?.takeUnless { it.isSaving } ?: return
        // The loads' own cleanup deletes their cached copies (ADR-0103 §4); an unread camera shot goes at the next
        // start.
        when (loaded.sheet?.discardAsk) {
            null -> Unit
            DiscardAsk.CLOSE -> closeSheet()
            DiscardAsk.BACK -> returnToFirsts()
        }
    }

    override fun keepEditing() {
        updateSheet { it.copy(discardAsk = null) }
    }

    private fun closeSheet() {
        endSheetWork()
        updateLoaded { it.copy(sheet = null) }
    }

    /** The open sheet's loads end with it, and nothing they meant for it reaches the next one. */
    private fun endSheetWork() {
        sheetWork.cancel()
        sheetWork = SupervisorJob(viewModelScope.coroutineContext[Job])
        sheetEpoch += 1
    }

    override fun completeSelectedQuest() {
        val (card, input) = recordable() ?: return
        if (card !is QuestDetail) return
        val visit = departures
        val skill = overview?.catalog?.quest(card.id)?.skill
        viewModelScope.launch {
            val change =
                saving {
                    useCases.completeQuest
                        .execute(
                            card.id,
                            card.childID,
                            now(),
                            input,
                        ).also { marks.hold(skill, it, overview?.catalog) }
                } ?: return@launch
            // Done again: it folds back, giving the room to what's left (ADR-0102 §4).
            updateLoaded { it.copy(openedDoneCards = it.openedDoneCards - card.id) }
            celebrate(change, skill, badge = null, visit)
        }
    }

    override fun defeatSelectedBoss() {
        val (card, input) = recordable() ?: return
        if (card !is BossDetail || card.recorded != null) return
        val visit = departures
        val boss = overview?.catalog?.boss(card.id)
        viewModelScope.launch {
            val change =
                saving {
                    useCases.defeatBoss
                        .execute(
                            card.id,
                            card.childID,
                            now(),
                            input,
                        ).also { marks.hold(boss?.skill, it, overview?.catalog) }
                } ?: return@launch
            celebrate(change, boss?.skill, boss?.badge?.bilingual(), visit)
        }
    }

    /**
     * The open sheet's card and what it records, unless a photo is still on its way (loading, a shot being made, the
     * camera app out): the button waits for the same [JournalDraft.canRecord].
     */
    private fun recordable(): Pair<SheetCard, JournalInput>? =
        loaded()
            ?.sheet
            ?.takeIf { it.journal.canRecord }
            ?.let { it.card to it.journal.input() }

    /** The open sheet, when its journal may change: not while it saves (ADR-0103, D7). */
    private fun editableSheet(): HomeSheet? = loaded()?.takeUnless { it.isSaving }?.sheet

    override fun noteChanged(note: String) {
        val sheet = editableSheet() ?: return
        // The screen reports the text it starts with, too.
        if (sheet.journal.note == note) return
        updateSheet { it.copy(journal = it.journal.withNote(note)) }
    }

    override fun photosPicked(files: List<PickedFile>) {
        val sheet = editableSheet()?.takeIf { it.journal.camera == null } ?: return
        val taken = files.take(sheet.journal.photos.remaining)
        if (taken.isEmpty()) return
        // Only a first's page that its photos may still date asks when they were taken (ADR-0103 §5).
        val readsTakenDate = sheet.momentPage?.date?.mayReadPhotos == true
        val reserved = taken.size
        updateSheet { it.copy(journal = it.journal.startLoading(reserved)) }
        val epoch = sheetEpoch
        viewModelScope.launch(sheetWork) {
            photoBatches.withLock {
                // Each read at once, in pick order: a Uri's grant may not outlive the screen (ADR-0103, Risks).
                val readable = taken.mapNotNull { readPicked(it, readsTakenDate) }
                if (epoch == sheetEpoch) {
                    updateSheet { it.copy(journal = it.journal.finishLoading(reserved, readable, picked = reserved)) }
                }
            }
        }
    }

    /**
     * One picked photo's draft copy, `null` when it can't be read, with when it was taken if [readsTakenDate] (ADR-0101
     * §1). A broad catch, as [saving]'s: whatever a file throws, the dad sees one calm outcome, the count of those left
     * out.
     */
    private suspend fun readPicked(
        file: PickedFile,
        readsTakenDate: Boolean,
    ): PickedPhoto? =
        orNull {
            useCases.loadPhotos.picked(file, readsTakenDate)
        }?.let { PickedPhoto(it.data, it.takenDate) }

    /** No shot for any reason is "That photo couldn't be kept." */
    override fun takePhoto() {
        val journal = editableSheet()?.journal ?: return
        if (journal.photos.remaining == 0 || journal.camera != null || journal.isPreparingShot) return
        // In the draft, not beside it: a second tap and the save both wait for it.
        updateSheet { it.copy(journal = it.journal.copy(isPreparingShot = true)) }
        val epoch = sheetEpoch
        viewModelScope.launch(sheetWork) {
            val shot = orNull { useCases.loadPhotos.newCameraShot() }
            if (epoch == sheetEpoch) {
                updateSheet { it.copy(journal = shot?.let(it.journal::withCamera) ?: it.journal.shotFailed()) }
            }
        }
    }

    // The camera's two reports aren't edits: they say what the camera app did, so they count even while a save runs
    // (none can start while the camera is out), and a shot is never lost to one ignored.
    override fun cameraLaunched() {
        updateSheet { sheet ->
            sheet.journal.camera?.let { sheet.copy(journal = sheet.journal.cameraLaunched()) }
                ?: sheet
        }
    }

    /** A shot that can't be read is "That photo couldn't be kept." */
    override fun cameraClosed(saved: Boolean) {
        val shot =
            loaded()
                ?.sheet
                ?.journal
                ?.camera
                ?.shot ?: return
        if (!saved) {
            // Nothing was taken: the place is forgotten, and nothing says so (the dad changed his mind).
            updateSheet { it.copy(journal = it.journal.cameraEnded()) }
            // A shot that can't be discarded now is swept at the next start (ADR-0103 §3).
            viewModelScope.launch { orNull { useCases.loadPhotos.discard(shot) } }
            return
        }
        // Its room is kept from now, not from when the camera opened (ADR-0103, D6).
        updateSheet { it.copy(journal = it.journal.cameraEnded().startLoading(1)) }
        val epoch = sheetEpoch
        viewModelScope.launch(sheetWork) {
            photoBatches.withLock {
                val bytes = orNull { useCases.loadPhotos.cameraShot(shot) }
                if (epoch != sheetEpoch) return@withLock
                updateSheet {
                    // A camera shot is never dated (ADR-0101 §1).
                    val journal =
                        bytes?.let { data -> it.journal.finishLoading(1, listOf(PickedPhoto(data)), 1) }
                            ?: it.journal.finishLoading(1).copy(cameraFailed = true)
                    it.copy(journal = journal)
                }
            }
        }
    }

    override fun makeCover(key: String) {
        if (editableSheet() == null) return
        updateSheet { it.copy(journal = it.journal.makeCover(key)) }
    }

    override fun removePhoto(key: String) {
        if (editableSheet() == null) return
        updateSheet { it.copy(journal = it.journal.remove(key)) }
    }

    override fun startCapture() {
        overview?.let { openSheet(HomeSheet(HomeMomentMaker.capture(it))) }
    }

    override fun pickFirst(firstID: String) {
        val overview = overview ?: return
        val picked = editableSheet()?.let { HomeMomentSheets.picked(it, firstID, overview, now(), zone()) } ?: return
        // A fresh journal: no load of an earlier page may reach this one.
        endSheetWork()
        updateSheet { picked }
    }

    override fun backToFirsts() {
        val sheet = editableSheet()?.takeIf { it.isNewMomentPage } ?: return
        when {
            !sheet.hasUnsavedChanges -> returnToFirsts()
            sheet.discardAsk == null -> updateSheet { it.copy(discardAsk = DiscardAsk.BACK) }
        }
    }

    /** The grid again, made from what home last read, the page's draft gone. */
    private fun returnToFirsts() {
        val capture = loaded()?.sheet?.card as? MomentCapture ?: return
        val overview = overview?.takeIf { it.child.id == capture.childID } ?: return closeSheet()
        endSheetWork()
        updateSheet { HomeSheet(HomeMomentMaker.capture(overview, capture.id)) }
    }

    override fun editMoment(id: UUID) {
        overview?.let { HomeMomentSheets.edited(it, id, now(), zone()) }?.let(::openSheet)
    }

    override fun setMomentDay(day: LocalDate) {
        editableSheet()?.let { HomeMomentSheets.withDay(it, day) }?.let { dated -> updateSheet { dated } }
    }

    /**
     * A first's Save, once no photo is on its way. A new first is recorded with its date, note and photos in one write,
     * with its XP; the sheet closes, home celebrates and its bar offers the Undo, as for a quest (ADR-0104 §3, §4). A
     * recorded one is changed, with no celebration and no Undo. On failure the page stays, its draft whole.
     */
    override fun saveMoment() {
        val save = loaded()?.sheet?.takeIf { it.journal.canRecord }?.let(HomeMomentSheets::save) ?: return
        val visit = departures
        viewModelScope.launch {
            when (save) {
                is MomentSave.Capture -> {
                    saving { useCases.captureMoment.execute(save.request, now()) }
                        ?.let { celebrate(it, skill = null, badge = null, visit, moment = save.title) }
                }

                is MomentSave.Update -> {
                    saving { useCases.updateMoment.execute(save.momentID, save.date, save.note, save.photos, now()) }
                }
            }
        }
    }

    override fun deleteMoment() {
        val entry = editableSheet()?.momentPage?.page?.entry as? MomentEntry.Recorded ?: return
        viewModelScope.launch {
            saving(Strings.deleteFailed) {
                // A deletion keeps the title he holds now, the last card's included: the bar's Undo could no longer
                // take that card back whole, so its offer ends (ADR-0100 §14).
                endUndoOffer()
                useCases.deleteEvent.execute(entry.momentID)
            }
        }
    }

    override fun setSituationalOpen(open: Boolean) {
        updateLoaded { it.copy(situationalOpen = open) }
    }

    override fun openDoneCard(id: String) {
        updateLoaded { it.copy(openedDoneCards = it.openedDoneCards + id) }
    }

    /**
     * iOS's `undoLastRecord`: takes back what was just recorded, as if it never was (ADR-0055 §3). While another write
     * runs the offer stays, so the tap can be made again. If taking it back fails, the entry is still there, so the bar
     * comes back saying so. A broad catch, as iOS's: whatever the Undo throws, the dad sees one calm message.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override fun undoLastRecord() {
        val offer = loaded()?.takeUnless { it.isSaving }?.undo
        val eventID = undoEventID
        if (offer == null || eventID == null) return
        val visit = departures
        endUndoOffer()
        // Only its own celebration: a newer one may be playing by now.
        withdrawCelebration(offer.id)
        updateLoaded { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                takeBack(eventID)
                load().join()
                remakeOpenSheet()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                // The entry stayed, and its celebration is gone: its mark shows what it grew, with nothing rising.
                showSkillMarks()
                // Only on the visit the Undo was tapped on, and only if nothing newer has taken the bar meanwhile.
                if (loaded()?.undo == null && departures == visit) offerUndo(offer.id, eventID, didFail = true)
            } finally {
                updateLoaded { it.copy(isSaving = false) }
            }
        }
    }

    /**
     * iOS's `closeTitleCard`: closed for good, at once and through a read; a higher title brings a new one. Its write
     * takes its turn with the others (`isSaving`), and its failure is dropped, as iOS's `try?`: the card stays closed
     * for the session.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override fun closeTitleCard() {
        val card = loaded()?.takeUnless { it.isSaving }?.titleCard ?: return
        closedTitles += card.titleID
        updateLoaded { it.copy(titleCard = null, isSaving = true) }
        viewModelScope.launch {
            try {
                useCases.markTitleSeen.execute(card.titleID)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                // Kept closed for the session; the store asks again at the next launch.
            } finally {
                updateLoaded { it.copy(isSaving = false) }
            }
        }
    }

    override fun spoke(news: SpokenNews) {
        news.celebrationID?.let { spokenCelebrationID = it }
        val titleID = news.titleID
        if (titleID != null && loaded()?.titleCard?.titleID == titleID) spokenTitleID = titleID
        updateLoaded { it }
    }

    /**
     * The dad went to another tab: the bar's Undo is only for what he just recorded, on the screen he recorded it on
     * (ADR-0021). A save or an Undo still running as he leaves offers none either when it ends ([departures]). A
     * celebration stays, its time stopped until he is back, so its mark never rises where he can't see it (ADR-0059
     * §2): iOS times it in the view, which leaves with the tab.
     */
    private fun leftForAnotherTab() {
        departures += 1
        endUndoOffer()
        celebrationTimer?.cancel()
    }

    private fun loaded(): HomeViewState.Loaded? = mutableState.value as? HomeViewState.Loaded

    /** Every change to home on screen goes through here, so the news TalkBack hasn't heard follows it. */
    private inline fun updateLoaded(change: (HomeViewState.Loaded) -> HomeViewState.Loaded) {
        val loaded = loaded() ?: return
        publish(change(loaded))
    }

    private fun publish(loaded: HomeViewState.Loaded) {
        // A card taken down, by its close or by an Undo, is heard again when it comes back.
        if (loaded.titleCard == null) spokenTitleID = null
        mutableState.value = loaded.copy(news = news(loaded))
    }

    /**
     * iOS's `spokenNews`: the celebration and the title card TalkBack hasn't been given, joined so neither cuts the
     * other off; nothing while a sheet covers home.
     */
    private fun news(loaded: HomeViewState.Loaded): SpokenNews? {
        val celebration = loaded.celebration?.takeIf { it.id != spokenCelebrationID }
        val card = loaded.titleCard?.takeIf { it.titleID != spokenTitleID }
        val parts = listOfNotNull(celebration?.announcement, card?.announcement)
        return if (loaded.sheet != null || parts.isEmpty()) {
            null
        } else {
            SpokenNews(LocalizedText.Joined(parts, ". "), celebration?.id, card?.titleID)
        }
    }

    private inline fun updateSheet(change: (HomeSheet) -> HomeSheet) {
        updateLoaded { loaded -> loaded.sheet?.let { loaded.copy(sheet = change(it)) } ?: loaded }
    }

    /**
     * iOS's `record` and `perform`, one path for every write a sheet makes (a quest, a boss, a first's capture, edit
     * and deletion): nothing while a write is under way, so a second tap writes once; the error goes as the write
     * starts, so the same error again is announced again; then home reads again, and the sheet closes once home shows
     * what was written. A failure keeps the sheet open, its draft whole, saying [failure]. A broad catch, as iOS's:
     * whatever the write throws, the dad sees one calm message and can try again.
     *
     * @return what [action] returned, or `null` when nothing was written.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private suspend fun <Result : Any> saving(
        failure: LocalizedText = Strings.saveFailed,
        action: suspend () -> Result,
    ): Result? {
        if (loaded()?.let { it.sheet != null && !it.isSaving } != true) return null
        updateLoaded { it.copy(isSaving = true, sheet = it.sheet?.copy(error = null)) }
        return try {
            val result = action()
            load().join()
            closeSheet()
            result
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            updateSheet { it.copy(error = failure) }
            null
        } finally {
            updateLoaded { it.copy(isSaving = false) }
        }
    }

    /**
     * Home's celebration and "Saved · Undo" for a quest, a boss or a first, iOS's `celebrate`.
     *
     * @param moment a first's "👣 First steps": its celebration is the legendary one, for longer (ADR-0104 §4).
     * @param visit [departures] when the save began: if the dad has left Adventure since, the card is celebrated but
     *   its Undo is not offered.
     */
    private fun celebrate(
        change: ProgressChange,
        skill: Skill?,
        badge: LocalizedText?,
        visit: Int,
        moment: LocalizedText? = null,
    ) {
        celebrationCount += 1
        val id = celebrationCount
        skill?.let { marks.celebrated(id, it) }
        val celebration = Celebration(id, skill?.let(HomeTexts::grew), badge, moment)
        // One it replaces has gone as surely as one whose time is up: its mark rises now.
        loaded()?.celebration?.let { raiseMark(it.id) }
        updateLoaded { it.copy(celebration = celebration) }
        // One that starts while Adventure is hidden (a save that ended after he left) waits for him.
        if (isShown) timeCelebration(id)
        // The bar shows one offer: the last card's.
        val eventID = change.eventID
        if (departures == visit && eventID != null) offerUndo(id, eventID) else endUndoOffer()
    }

    /**
     * The celebration [id] goes once its time has passed ([MOMENT_CELEBRATION_TIME] for a first, [CELEBRATION_TIME]
     * otherwise), unless something ends its timer first.
     */
    private fun timeCelebration(id: Int) {
        val time =
            if (loaded()?.celebration?.highlight == Celebration.Highlight.MOMENT) {
                MOMENT_CELEBRATION_TIME
            } else {
                CELEBRATION_TIME
            }
        celebrationTimer?.cancel()
        celebrationTimer =
            viewModelScope.launch {
                delay(time)
                celebrationFinished(id)
            }
    }

    /** A celebration's time is up, and the mark of the skill it grew rises. Ignored if a newer one has replaced it. */
    private fun celebrationFinished(id: Int) {
        if (loaded()?.celebration?.id != id) return
        updateLoaded { it.copy(celebration = null) }
        raiseMark(id)
    }

    /** Takes a celebration away before its time, as an Undo does: nothing grew, so no mark rises. */
    private fun withdrawCelebration(id: Int) {
        if (loaded()?.celebration?.id != id) return
        celebrationTimer?.cancel()
        updateLoaded { it.copy(celebration = null) }
        marks.release(id)
    }

    private fun offerUndo(
        id: Int,
        eventID: UUID,
        didFail: Boolean = false,
    ) {
        undoEventID = eventID
        updateLoaded { it.copy(undo = UndoOffer(id, didFail)) }
        undoTimer?.cancel()
        undoTimer =
            viewModelScope.launch {
                delay(undoTime())
                if (loaded()?.undo?.id == id) endUndoOffer()
            }
    }

    private fun endUndoOffer() {
        undoTimer?.cancel()
        undoTimer = null
        undoEventID = null
        updateLoaded { it.copy(undo = null) }
    }

    /**
     * Takes an entry back. The cards of titles the Undo took go here (ADR-0055 §3): the ones closed in this session are
     * forgotten, so each comes again when a card reaches its title, and one still open is taken down.
     */
    private suspend fun takeBack(eventID: UUID) {
        val held = useCases.undoRecord.execute(eventID)
        val catalog = overview?.catalog ?: return
        val heldOrder = held?.order ?: -1
        val isStillHeld = { titleID: String -> (catalog.title(titleID)?.order ?: 0) <= heldOrder }
        closedTitles.retainAll(isStillHeld)
        updateLoaded { loaded ->
            val card = loaded.titleCard
            if (card != null && !isStillHeld(card.titleID)) loaded.copy(titleCard = null) else loaded
        }
    }

    /**
     * A sheet open meanwhile for the child shown is made again from the new read, its last journal the one before the
     * entry undone; one for another child stays. Its draft and any question stay with it.
     */
    private fun remakeOpenSheet() {
        val overview = overview ?: return
        updateSheet { sheet ->
            val card = HomeSheetMaker.remade(sheet.card, overview, zone())
            if (card == null || sheet.card.childID != overview.child.id) sheet else sheet.copy(card = card)
        }
    }

    /** The celebrated card's skill, once its badge has gone: its mark rises now to where the card took it. */
    private fun raiseMark(celebrationID: Int) {
        if (marks.raise(celebrationID)) showSkillMarks()
    }

    /** Draws the marks again from what home last read, without reading it again. */
    private fun showSkillMarks() {
        val overview = overview ?: return
        updateLoaded {
            val skills = HomeContentMaker.skillMarks(overview.skills, marks.holds())
            it.copy(content = it.content.copy(skills = skills))
        }
    }

    /**
     * Reads home again; a save waits for the returned job, so the sheet closes on the card's new done line. A broad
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
                show(overview)
            } finally {
                readsUnderWay -= 1
            }
        }
    }

    private fun show(overview: HomeOverview) {
        selectedChildID = overview.child.id
        shownChildID = overview.child.id
        // iOS keys the visit by the child and the world: a read that brings another ends it (ADR-0102 §4).
        val sameVisit =
            this.overview?.let {
                it.child.id == overview.child.id && it.shownWorld?.id == overview.shownWorld?.id
            } ?: false
        this.overview = overview
        val content = HomeContentMaker.make(overview, zone(), marks.holds())
        val titleCard = HomeContentMaker.titleCard(overview.standing, closedTitles)
        // A read keeps the sheet, the row, the opened cards and what plays as they were (ADR-0099 §4, ADR-0100 §3,
        // ADR-0102 §4); the title card is made again each time.
        val before = loaded()?.let { if (sameVisit) it else it.newVisit() }
        publish(
            before?.copy(content = content, titleCard = titleCard)
                ?: HomeViewState.Loaded(content, titleCard = titleCard),
        )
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

    companion object {
        /** How long a quest's or boss's celebration stays (iOS's 2.2 s). */
        val CELEBRATION_TIME: Duration = 2_200.milliseconds

        /** How long a first's celebration stays (iOS's 3.2 s, ADR-0103 §11). */
        val MOMENT_CELEBRATION_TIME: Duration = 3_200.milliseconds
    }
}

/**
 * [block]'s value, or `null` when it fails for any reason: a photo that can't be read or kept is one outcome however it
 * fails. A cancel still cancels.
 */
@Suppress("TooGenericExceptionCaught", "SwallowedException")
private suspend fun <T> orNull(block: suspend () -> T): T? =
    try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        null
    }
