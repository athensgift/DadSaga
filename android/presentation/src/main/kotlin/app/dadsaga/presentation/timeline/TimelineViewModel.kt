package app.dadsaga.presentation.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dadsaga.application.FamilyTimeline
import app.dadsaga.application.PickedFile
import app.dadsaga.domain.Child
import app.dadsaga.domain.TimelineEntry
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.film.SagaFilmOpening
import app.dadsaga.presentation.film.SagaFilmRequest
import app.dadsaga.presentation.shared.JournalDraft
import app.dadsaga.presentation.shared.JournalWork
import app.dadsaga.presentation.shared.MomentEntry
import app.dadsaga.presentation.shared.PhotoLoader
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/**
 * The timeline (ADR-0105 §3), iOS's `TimelineViewModel` without the film and the links: reads the family's history
 * each time its tab shows and shows it by month, for everyone or one child; opens an entry to edit its date, note and
 * photos, or a first's own page; deletes an entry after a question that says what goes with it. It imports neither
 * Compose nor `android.*`, so its tests run on the JVM. Its actions run on the main thread, as the screen's are.
 *
 * @param useCases what the timeline reads and writes.
 * @param shown whether the timeline is the tab shown, from the root (`RootViewModel.shows`): `true` reads again, as
 *   iOS's `onAppear`; `false` takes down what was over the tab. A recreation of the Activity emits nothing new.
 * @param unsavedWork where an editor with changes holds links back (ADR-0113 §4).
 * @param now read when a first's page opens and when it is saved.
 * @param zone the phone's zone, which months and days are read in.
 * @param scope where the reads and the writes run, cancelled when the view model is cleared.
 */
@Suppress("TooManyFunctions") // One per thing the dad does on the timeline, as TimelineActions.
class TimelineViewModel(
    private val useCases: TimelineUseCases,
    shown: Flow<Boolean>,
    unsavedWork: UnsavedWork = UnsavedWork(),
    private val now: () -> Instant = Instant::now,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val openFilm: SagaFilmOpening = SagaFilmOpening {},
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : ViewModel(scope),
    TimelineActions {
    private val mutableState = MutableStateFlow<TimelineViewState>(TimelineViewState.Loading)
    val state: StateFlow<TimelineViewState> = mutableState.asStateFlow()

    /** Stored photos, read as large as the screen draws them (ADR-0103 §9). */
    val photoLoader: PhotoLoader get() = useCases.getPhoto

    /** What the last read brought, newest first. */
    private var entries: List<TimelineEntry> = emptyList()
    private var children: List<Child> = emptyList()
    private var beforeBirthWorldIDs: Set<String> = emptySet()

    /** The child shown, `null` for everyone. */
    private var filter: UUID? = null

    /**
     * Each read takes a number; only the latest may change the screen, so an older read that ends last can't put back
     * what it read (ADR-0098 §3, ADR-0105 §3).
     */
    private var generation = 0

    /**
     * A change was written and no read has shown it yet. A read the tab starts meanwhile supersedes the change's own,
     * so it must fail as that one would.
     */
    private var changeUnread = false

    /** A row's deletion is under way: a second tap on Delete before the dialog leaves deletes nothing more. */
    private var isDeleting = false

    /** The editor's note and photos (ADR-0103 §9, ADR-0105 §4). */
    private val journal =
        JournalWork(
            useCases.loadPhotos,
            viewModelScope,
            object : JournalWork.Host {
                override fun journal() = loaded()?.editor?.journal

                override fun isEditable() = loaded()?.let { it.editor != null && !it.isSaving } == true

                // Only a first's page that its photos may still date asks when they were taken (ADR-0103 §5).
                override fun readsTakenDate() = momentPage()?.details?.date?.mayReadPhotos == true

                override fun update(change: (JournalDraft) -> JournalDraft) {
                    updateEditor { it.copy(journal = change(it.journal)) }
                }
            },
        )

    init {
        viewModelScope.launch {
            shown.distinctUntilChanged().collect { isShown ->
                if (isShown) appeared() else linkOpened()
            }
        }
        unsavedWork.follow(UnsavedScope.TIMELINE, state.map { it.holdsLinks }, viewModelScope)
    }

    /**
     * iOS's `linkWillOpen`. The editor, the deletion's question and its failure are modal, so only a link takes the dad
     * to another tab while one is open, and only with nothing unsaved: none is there when he comes back (ADR-0113 §6).
     */
    private fun linkOpened() {
        if (loaded()?.holdsLinks == false) closeEditor()
        cancelDeletion()
        dismissAlert()
    }

    /**
     * Reads again each time the tab shows. A timeline that loaded stays if it can't be read again: it is still his;
     * unless a change hasn't shown yet, as after one.
     */
    private suspend fun appeared() {
        if (read() == false && (loaded() == null || changeUnread)) failed()
    }

    /**
     * Reads again after a change. A failure shows here: entries from before the change would open an editor that could
     * save the old words and photos over the new ones.
     */
    private suspend fun readAfterChange() {
        changeUnread = true
        if (read() == false) failed()
    }

    /**
     * Reads the timeline, the family's children with it, and shows them: `true` when shown, `false` when the read
     * failed, `null` when a newer read has started meanwhile and this one changes nothing. A broad catch, as iOS's:
     * whatever the read throws, the timeline keeps what it showed or says it failed to load. Nothing is logged: the
     * entries are the dad's.
     */
    private suspend fun read(): Boolean? {
        generation += 1
        val number = generation
        val read = fetch()
        if (number != generation) return null
        if (read != null) changeUnread = false
        read?.let(::show)
        return read != null
    }

    /** The family's children and their entries, from one read (ADR-0028 §1), or `null` when it can't be read. */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private suspend fun fetch(): FamilyTimeline? =
        try {
            useCases.getTimeline.execute()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            null
        }

    private fun show(read: FamilyTimeline) {
        children = read.children
        entries = read.entries
        beforeBirthWorldIDs = read.beforeBirthWorldIDs
        if (filter != null && children.none { it.id == filter }) filter = null
        val content = content()
        mutableState.value = loaded()?.copy(content = content) ?: TimelineViewState.Loaded(content)
    }

    private fun content(): TimelineContent = TimelineMaker.content(entries, children, filter, zone())

    private fun failed() {
        journal.end()
        mutableState.value = TimelineViewState.Failed(Strings.theTimelineFailedToLoad, Strings.tryAgain)
    }

    override fun retry() {
        if (mutableState.value !is TimelineViewState.Failed) return
        mutableState.value = TimelineViewState.Loading
        viewModelScope.launch { appeared() }
    }

    override fun select(filter: UUID?) {
        if (loaded() == null) return
        this.filter = filter
        updateLoaded { it.copy(content = content()) }
    }

    override fun makeFilm() {
        val content = loaded()?.content?.takeIf { it.filmTitle != null } ?: return
        openFilm.open(SagaFilmRequest(childID = content.selectedFilter))
    }

    override fun edit(id: UUID) {
        val loaded = loaded()?.takeIf { it.editor == null }
        val editor =
            entries
                .firstOrNull {
                    it.id == id
                }?.let { TimelineMaker.editor(it, children, beforeBirthWorldIDs, now(), zone()) }
        if (loaded == null || editor == null) return
        journal.end()
        mutableState.value = loaded.copy(editor = editor, alert = null)
    }

    override fun dismissEditor() {
        val loaded = loaded()?.takeUnless { it.isSaving } ?: return
        val editor = loaded.editor ?: return
        if (editor.hasUnsavedChanges) {
            updateEditor { it.copy(isAskingToDiscard = true) }
        } else {
            closeEditor()
        }
    }

    override fun discardChanges() {
        if (loaded()?.let { !it.isSaving && it.editor?.isAskingToDiscard == true } != true) return
        closeEditor()
    }

    override fun keepEditing() {
        updateEditor { it.copy(isAskingToDiscard = false) }
    }

    /** The editor goes with its draft and its error; its photo loads end with it. */
    private fun closeEditor() {
        journal.end()
        updateLoaded { it.copy(editor = null) }
    }

    override fun requestDeletion(id: UUID) {
        val entry = entries.firstOrNull { it.id == id } ?: return
        updateLoaded { it.copy(deletion = TimelineMaker.deletion(entry), alert = null) }
    }

    override fun cancelDeletion() {
        updateLoaded { it.copy(deletion = null) }
    }

    /**
     * Deletes the entry, then reads again; a failure is an alert. Takes the id rather than reading the question: the
     * dialog may have cleared it before its button's action runs. A second tap while one deletes does nothing. His
     * title stays (ADR-0055 §3); there is no Undo.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override fun confirmDeletion(id: UUID) {
        if (isDeleting) return
        isDeleting = true
        updateLoaded { it.copy(deletion = null) }
        viewModelScope.launch {
            try {
                useCases.deleteEvent.execute(id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                updateLoaded { it.copy(alert = Strings.deleteFailed) }
                return@launch
            } finally {
                isDeleting = false
            }
            readAfterChange()
        }
    }

    override fun dismissAlert() {
        updateLoaded { it.copy(alert = null) }
    }

    override fun saveJournal() {
        val editor = recordable() ?: return
        val page = editor.page as? EditorPage.Journal ?: return
        val draft = editor.journal
        val at = now()
        // A day he left alone keeps the entry's own time; one he moved is that day at its time of day, never after now.
        val date = if (page.hasMoved) page.window.instant(page.day, page.opened, at, zone()) else page.opened
        viewModelScope.launch {
            saving { useCases.updateJournal.execute(page.entryID, date, draft.note, draft.photos.entryPhotos(), at) }
        }
    }

    override fun setJournalDay(day: LocalDate) {
        if (loaded()?.isSaving != false) return
        val page = loaded()?.editor?.page as? EditorPage.Journal ?: return
        updateEditor { it.copy(page = page.copy(day = day)) }
    }

    override fun setMomentDay(day: LocalDate) {
        if (loaded()?.isSaving != false) return
        val page = momentPage() ?: return
        val details = page.details
        val dated = details.copy(date = details.date.withHandSet(day, details.page.zone))
        updateEditor { it.copy(page = EditorPage.Moment(dated)) }
    }

    override fun saveMoment() {
        val editor = recordable() ?: return
        val details =
            (editor.page as? EditorPage.Moment)?.details?.takeIf { it.page.entry is MomentEntry.Recorded } ?: return
        val entry = details.page.entry as MomentEntry.Recorded
        val draft = editor.journal
        val date = details.date.date(draft.photos)
        viewModelScope.launch {
            saving {
                useCases.updateMoment.execute(entry.momentID, date, draft.note, draft.photos.entryPhotos(), now())
            }
        }
    }

    override fun deleteMoment() {
        val entry = momentPage()?.details?.page?.entry as? MomentEntry.Recorded ?: return
        viewModelScope.launch { saving(Strings.deleteFailed) { useCases.deleteEvent.execute(entry.momentID) } }
    }

    /** The open editor, unless a photo is still on its way: Save waits for the same [JournalDraft.canRecord]. */
    private fun recordable(): TimelineEditor? = loaded()?.editor?.takeIf { it.journal.canRecord }

    private fun momentPage(): EditorPage.Moment? = loaded()?.editor?.page as? EditorPage.Moment

    /**
     * iOS's `perform`, one path for every write the editor makes: nothing while one is under way, so a second tap
     * writes once; the error goes as the write starts, so the same error again is announced again; then the timeline
     * reads again, and the editor closes once it shows what was written. A failure keeps the editor open, its draft
     * whole, saying [failure]. A broad catch, as iOS's: whatever the write throws, the dad sees one calm message.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private suspend fun saving(
        failure: LocalizedText = Strings.saveFailed,
        action: suspend () -> Unit,
    ) {
        if (loaded()?.let { it.editor != null && !it.isSaving } != true) return
        updateLoaded { it.copy(isSaving = true, editor = it.editor?.copy(error = null)) }
        try {
            action()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            updateLoaded { it.copy(isSaving = false, editor = it.editor?.copy(error = failure)) }
            return
        }
        readAfterChange()
        closeEditor()
        updateLoaded { it.copy(isSaving = false) }
    }

    private fun loaded(): TimelineViewState.Loaded? = mutableState.value as? TimelineViewState.Loaded

    private inline fun updateLoaded(change: (TimelineViewState.Loaded) -> TimelineViewState.Loaded) {
        loaded()?.let { mutableState.value = change(it) }
    }

    private inline fun updateEditor(change: (TimelineEditor) -> TimelineEditor) {
        updateLoaded { loaded -> loaded.editor?.let { loaded.copy(editor = change(it)) } ?: loaded }
    }

    // The editor's note and photos (JournalActions), each through the journal's work.
    override fun noteChanged(note: String) = journal.noteChanged(note)

    override fun photosPicked(files: List<PickedFile>) = journal.photosPicked(files)

    override fun takePhoto() = journal.takePhoto()

    override fun cameraLaunched() = journal.cameraLaunched()

    override fun cameraClosed(saved: Boolean) = journal.cameraClosed(saved)

    override fun makeCover(key: String) = journal.makeCover(key)

    override fun removePhoto(key: String) = journal.removePhoto(key)
}
