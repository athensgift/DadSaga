package app.dadsaga.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dadsaga.application.AppLink
import app.dadsaga.application.HomeOverview
import app.dadsaga.application.JournalInput
import app.dadsaga.application.PickedFile
import app.dadsaga.application.ProgressChange
import app.dadsaga.domain.Skill
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.film.SagaFilmOpening
import app.dadsaga.presentation.root.RootLinks
import app.dadsaga.presentation.shared.HomeChoice
import app.dadsaga.presentation.shared.JournalDraft
import app.dadsaga.presentation.shared.JournalWork
import app.dadsaga.presentation.shared.MomentEntry
import app.dadsaga.presentation.shared.PhotoLoader
import app.dadsaga.presentation.shared.SagaTexts
import app.dadsaga.presentation.shared.UnsavedScope
import app.dadsaga.presentation.shared.bilingual
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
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
 * @param choice which child and world show, shared with the map (ADR-0106 §2).
 * @param shown whether Adventure is the tab shown, from the root (`RootViewModel.shows`): `true` reads again, as iOS's
 *   `onAppear`; `false` is iOS's `leftForAnotherTab`. A recreation of the Activity emits nothing new.
 * @param links the links from outside the app that the root hands over (ADR-0113 §5).
 * @param now read for home's day at each read.
 * @param zone the phone's zone, which a first's day is read in.
 * @param undoTime how long "Saved · Undo" stays, read at each offer ([UndoOfferTime]).
 * @param scope where the reads, the writes and the timers run, cancelled when the view model is cleared.
 */
@Suppress("TooManyFunctions")
class HomeViewModel(
    private val useCases: HomeUseCases,
    shown: Flow<Boolean>,
    private val choice: HomeChoice = HomeChoice(),
    private val links: RootLinks = RootLinks(),
    private val openFilm: SagaFilmOpening = SagaFilmOpening {},
    private val now: () -> Instant = Instant::now,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val undoTime: () -> Duration = { UndoOfferTime.STANDARD },
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : ViewModel(scope),
    HomeActions {
    private val mutableState = MutableStateFlow<HomeViewState>(HomeViewState.Loading)
    val state: StateFlow<HomeViewState> = mutableState.asStateFlow()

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

    /** The reminder's offer as last read; [publish] shows it only when no title card does. */
    private var reminderOffer: ReminderOffer? = null

    /** The film's offer for the occasion last read, unless answered (iOS's `sagaOffer`). */
    private var sagaOffer: SagaFilmOffer? = null

    /** The occasions answered in this run, so a read while the answer is saved can't bring the card back. */
    private val answeredSagaOffers = mutableSetOf<String>()

    /** The dad answered the reminder's offer in this session: a read while the answer is saved can't bring it back. */
    private var reminderAnswered = false

    /** The last celebration TalkBack was given. */
    private var spokenCelebrationID: Int? = null

    /** The title whose card TalkBack was given, while the card is there. */
    private var spokenTitleID: String? = null

    /** The open sheet's note and photos (ADR-0103 §9, ADR-0105 §4). */
    private val journal =
        JournalWork(
            useCases.loadPhotos,
            viewModelScope,
            object : JournalWork.Host {
                override fun journal() = loaded()?.sheet?.journal

                override fun isEditable() = editableSheet() != null

                // Only a first's page that its photos may still date asks when they were taken (ADR-0103 §5).
                override fun readsTakenDate() = editableSheet()?.momentPage?.date?.mayReadPhotos == true

                override fun update(change: (JournalDraft) -> JournalDraft) {
                    updateSheet { it.copy(journal = change(it.journal)) }
                }
            },
        )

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
                    // A world or child chosen on the map while away: what home showed isn't drawn while it reads.
                    updateLoaded { it.copy(awaitsChoice = choice.selection != choice.settled) }
                    // A celebration that waited off screen plays its whole time now, as iOS's view task starts again.
                    loaded()?.celebration?.let { timeCelebration(it.id) }
                    load()
                } else {
                    leftForAnotherTab()
                }
            }
        }
        links.unsavedWork.follow(UnsavedScope.HOME, state.map { it.holdsLinks }, viewModelScope)
        // A newer link ends an older one's wait or read, which then opens nothing and stays unhandled.
        viewModelScope.launch { links.pending.filterNotNull().collectLatest(::receive) }
    }

    /**
     * Opens a link once nothing would be lost by it (ADR-0050 §4), then tells the root. Here and not in the screen, as
     * on iOS: a recreation of the Activity can't cancel it halfway.
     */
    private suspend fun receive(link: AppLink) {
        links.unsavedWork.held.first { it.isEmpty() }
        open(link)
        links.handled(link)
    }

    /**
     * iOS's `open` (ADR-0023): shows the link's child, then the quest's sheet or the first's page; it never records. A
     * child no longer in the family opens home on the first child. A quest that is gone or isn't offered to this child
     * (ADR-0053), or a first that is gone, opens no sheet.
     *
     * It opens from what its own read brought, and only if the link's child is still the one chosen: the dad may have
     * picked another meanwhile, whose quest this one must not open. A sheet he opened meanwhile stays his.
     */
    private suspend fun open(link: AppLink) {
        closeSheet()
        if (choice.openChild(link.childID)) updateLoaded { it.newVisit() }
        var read: HomeOverview? = null
        load { read = it }.join()
        val overview = read?.takeIf { it.child.id == link.childID && choice.selection.childID == link.childID }
        if (overview == null || loaded()?.sheet != null) return
        when (link) {
            is AppLink.Quest -> HomeSheetMaker.linked(link.id, overview, zone())?.let(::HomeSheet)
            is AppLink.Moment -> HomeMomentSheets.edited(overview, link.eventID, now(), zone())
            is AppLink.Child -> null
        }?.let(::openSheet)
    }

    override fun retry() {
        if (mutableState.value !is HomeViewState.Failed) return
        mutableState.value = HomeViewState.Loading
        load()
    }

    override fun selectChild(id: UUID) {
        if (!choice.chooseChild(id)) return
        updateLoaded { it.newVisit() }
        // The read's new number makes any read still running for the child chosen before stale: it can't put that
        // child back once it ends. iOS moves the number on here too, as its setter's read starts a moment later.
        load()
    }

    override fun showCurrentWorld() {
        val overview = overview ?: return
        choice.showWorld(null, overview)
        updateLoaded { it.newVisit() }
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
        journal.end()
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

    override fun noteChanged(note: String) = journal.noteChanged(note)

    override fun photosPicked(files: List<PickedFile>) = journal.photosPicked(files)

    override fun takePhoto() = journal.takePhoto()

    override fun cameraLaunched() = journal.cameraLaunched()

    override fun cameraClosed(saved: Boolean) = journal.cameraClosed(saved)

    override fun makeCover(key: String) = journal.makeCover(key)

    override fun removePhoto(key: String) = journal.removePhoto(key)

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

    /**
     * iOS's `answerReminderOffer`. "Yes" turns the reminder on, and the screen then shows the system's dialog if the
     * dad was never asked (ADR-0111 §7); "No" keeps it off, and no dialog. If he has left Adventure by then, home asks
     * nothing: the reminder's page asks when he opens it, and an old flag here would ask him twice.
     */
    override fun answerReminderOffer(accept: Boolean) {
        if (loaded()?.reminderOffer == null) return
        reminderAnswered = true
        reminderOffer = null
        updateLoaded { it }
        viewModelScope.launch {
            val status = useCases.reminder.answerOffer(accept, now())
            if (status.needsPermission && isShown) updateLoaded { it.copy(asksForNotifications = true) }
        }
    }

    /**
     * iOS's `answerSagaOffer`: either answer closes the card for good, at once, and this occasion is never offered again
     * (ADR-0006); "Make the film" also opens that child's film of that period. The reminder's offer waits for the next
     * read, so home never puts one offer straight in another's place.
     */
    override fun answerSagaOffer(accept: Boolean) {
        val offer = loaded()?.sagaOffer ?: return
        answeredSagaOffers += offer.occasionID
        sagaOffer = null
        reminderOffer = null
        updateLoaded { it }
        if (accept) openFilm.open(offer.request)
        viewModelScope.launch { useCases.answerSagaOffer.execute(offer.occasionID) }
    }

    /** The system's dialog is on its way: the flag is used up, so a recreated screen doesn't ask again. */
    fun notificationsAsked() = updateLoaded { it.copy(asksForNotifications = false) }

    /** The dialog closed, whatever the answer: home says nothing about it (ADR-0111 §7). */
    fun permissionAnswered() {
        viewModelScope.launch { useCases.reminder.permissionAnswered(now()) }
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
        updateLoaded { it.copy(asksForNotifications = false) }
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
        // One card at a time: the offers wait behind a title's (ADR-0055 §6), the reminder's behind the film's.
        val film = sagaOffer.takeIf { loaded.titleCard == null }
        val offer = reminderOffer.takeIf { loaded.titleCard == null && film == null }
        mutableState.value = loaded.copy(sagaOffer = film, reminderOffer = offer, news = news(loaded))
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
        val celebration = Celebration(id, skill?.let(SagaTexts::grew), badge, moment)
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
            if (card != null && !isStillHeld(card.titleID)) {
                // The offer behind it may have gone with the quest: the read that follows brings it back if not.
                reminderOffer = null
                loaded.copy(titleCard = null)
            } else {
                loaded
            }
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
     *
     * @param onRead given what this read brought, even if a newer read or choice overtook it.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun load(onRead: (HomeOverview) -> Unit = {}): Job {
        generation += 1
        val number = generation
        // The choice is shared with the map: a read the other tab's choice overtook is dropped (ADR-0106 §2).
        val asked = choice.selection
        val version = choice.version
        readsUnderWay += 1
        return viewModelScope.launch {
            try {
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
                overview?.let(onRead)
                val offer = overview?.let { readReminderOffer(it) }
                if (number != generation) return@launch
                if (choice.version != version) {
                    overtaken()
                    return@launch
                }
                if (overview == null) {
                    mutableState.value = HomeViewState.Failed(Strings.noProfileFound, Strings.tryAgain)
                    return@launch
                }
                reminderOffer = offer.takeUnless { reminderAnswered }
                show(overview)
            } finally {
                readsUnderWay -= 1
            }
        }
    }

    /** Read only once a quest is done, and never after the dad answered: otherwise home opens no settings. */
    private suspend fun readReminderOffer(overview: HomeOverview): ReminderOffer? =
        if (reminderAnswered || !HomeContentMaker.hasDoneAQuest(overview)) {
            null
        } else {
            HomeContentMaker.reminderOffer(useCases.reminder.status())
        }

    private fun show(overview: HomeOverview) {
        choice.settle(overview)
        // iOS keys the visit by the child and the world: a read that brings another ends it (ADR-0102 §4).
        val sameVisit =
            this.overview?.let {
                it.child.id == overview.child.id && it.shownWorld?.id == overview.shownWorld?.id
            } ?: false
        this.overview = overview
        val content = HomeContentMaker.make(overview, zone(), marks.holds())
        val titleCard = HomeContentMaker.titleCard(overview.standing, closedTitles)
        sagaOffer = HomeSagaOffer.make(overview, answeredSagaOffers, zone())
        // A read keeps the sheet, the row, the opened cards and what plays as they were (ADR-0099 §4, ADR-0100 §3,
        // ADR-0102 §4); the title card is made again each time.
        val before = loaded()?.let { if (sameVisit) it else it.newVisit() }
        publish(
            before?.copy(content = content, titleCard = titleCard, awaitsChoice = false)
                ?: HomeViewState.Loaded(content, titleCard = titleCard),
        )
    }

    /**
     * The other tab changed the choice while this read ran, or a failure there went back: the read is dropped, and a
     * tab on screen reads what the choice is now rather than wait in what it showed (ADR-0106 §2).
     */
    private fun overtaken() {
        if (isShown) load()
    }

    /**
     * A home that loaded once stays as it was: what it shows is still the dad's saga, only not refreshed, and a child
     * or world chosen for this read goes with it. Otherwise the content failed to load.
     */
    private fun failed() {
        if (mutableState.value is HomeViewState.Loaded) {
            choice.revert()
            updateLoaded { it.copy(awaitsChoice = false) }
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
