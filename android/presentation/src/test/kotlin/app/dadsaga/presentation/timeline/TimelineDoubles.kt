package app.dadsaga.presentation.timeline

import app.dadsaga.application.DefaultGetTimelineUseCase
import app.dadsaga.application.DefaultUpdateJournalUseCase
import app.dadsaga.application.DeleteEventUseCase
import app.dadsaga.application.EntryPhoto
import app.dadsaga.application.FamilyTimeline
import app.dadsaga.application.GetPhotoUseCase
import app.dadsaga.application.GetTimelineUseCase
import app.dadsaga.application.StubContentRepository
import app.dadsaga.application.StubError
import app.dadsaga.application.UpdateJournalUseCase
import app.dadsaga.application.UpdateMomentUseCase
import app.dadsaga.application.WholeSagaRepository
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.StoredSaga
import app.dadsaga.presentation.film.SagaFilmOpening
import app.dadsaga.presentation.home.FakeLoadPhotos
import app.dadsaga.presentation.home.HomeStores
import app.dadsaga.presentation.home.HomeStub
import app.dadsaga.presentation.onboarding.childScope
import app.dadsaga.presentation.shared.UnsavedWork
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/** What Swift's `TimelineViewModelTests` gives its tests: a quest in January, a boss and a first in February 1970. */
object TimelineStub {
    /** 12 January 1970, 13:46:40 UTC. */
    val january: Instant = HomeStub.today

    /** 15 February 1970, an hour later in the day than January's entry, so a first moved to January sorts after it. */
    val february: Instant = january.plusSeconds(34 * 86_400L + 3_600L)

    /** The `now` of every timeline in these tests. */
    val now: Instant = Instant.ofEpochSecond(10_000_000)

    val quest: ProgressEvent = HomeStub.entry(ProgressEvent.Kind.Quest("q1"), HomeStub.niko, january)
    val boss: ProgressEvent =
        HomeStub.entry(ProgressEvent.Kind.Boss("b1"), HomeStub.niko, february.minusSeconds(86_400))
    val first: ProgressEvent =
        HomeStub
            .entry(ProgressEvent.Kind.First("f1"), HomeStub.eleni, february, note = "πρώτα")
            .copy(photoIDs = listOf("p1"))

    /** Oldest first, as the store keeps them. */
    val familyEvents: List<ProgressEvent> = listOf(quest, boss, first)
}

/** A [timeline] read the test holds until [release]: what it brings is from before the release. */
class ControlledRead {
    internal val gate = CompletableDeferred<Unit>()

    fun release() {
        gate.complete(Unit)
    }
}

/**
 * The timeline's read and writes over the real use cases, counted; a read or every write can fail, and a read or
 * a write can wait until the test lets it go. Swift's `FakeTimelineLog`, one object for all four use cases.
 */
class TimelineLog(
    private val read: GetTimelineUseCase,
    private val deleteBase: DeleteEventUseCase,
    private val journalBase: UpdateJournalUseCase,
    private val momentBase: UpdateMomentUseCase,
) : GetTimelineUseCase,
    DeleteEventUseCase,
    UpdateMomentUseCase {
    /** Every read, held or failed ones too. */
    var reads = 0
        private set

    /** The `now` the last moment update was given. */
    var lastMomentNow: Instant? = null
        private set

    /** Every journal and moment update that reached the store, as `note to photos`, in order. */
    val journals = mutableListOf<Pair<String?, List<EntryPhoto>>>()
    val deleted = mutableListOf<UUID>()

    /** The date every journal update was given, in order. */
    val journalDates = mutableListOf<Instant>()

    /** The quest's and the boss's update, as the editor's Save writes it, apart from [UpdateMomentUseCase]'s. */
    val journal =
        UpdateJournalUseCase { eventID, date, note, photos, now ->
            journals += note to photos
            journalDates += date
            gate()
            journalBase.execute(eventID, date, note, photos, now)
        }

    private var isFailing = false
    private var isFailingReads = false
    private var holdsWrites = false
    private val held = mutableListOf<CompletableDeferred<Unit>>()
    private var heldRead: ControlledRead? = null

    /** Every change throws from now on. */
    fun failFromNowOn() {
        isFailing = true
    }

    /** Every read throws until [readAgain]. */
    fun failReadsFromNowOn() {
        isFailingReads = true
    }

    fun readAgain() {
        isFailingReads = false
    }

    /** The next read reads the store, then waits for the returned [ControlledRead]. */
    fun holdNextRead(): ControlledRead = ControlledRead().also { heldRead = it }

    /** Every write waits until [release]. */
    fun holdWrites() {
        holdsWrites = true
    }

    fun release() {
        holdsWrites = false
        held.forEach { it.complete(Unit) }
        held.clear()
    }

    override suspend fun execute(): FamilyTimeline {
        reads += 1
        if (isFailingReads) throw StubError()
        val entries = read.execute()
        heldRead?.let {
            heldRead = null
            it.gate.await()
        }
        return entries
    }

    private suspend fun gate() {
        if (holdsWrites) CompletableDeferred<Unit>().also { held += it }.await()
        if (isFailing) throw StubError()
    }

    override suspend fun execute(eventID: UUID) {
        deleted += eventID
        gate()
        deleteBase.execute(eventID)
    }

    override suspend fun execute(
        momentID: UUID,
        date: Instant,
        note: String?,
        photos: List<EntryPhoto>,
        now: Instant,
    ) {
        lastMomentNow = now
        journals += note to photos
        gate()
        momentBase.execute(momentID, date, note, photos, now)
    }
}

/** The saga the stores hold, as `DefaultGetTimelineUseCase` reads it; no profile, no saga. */
private class StoresWholeSaga(
    private val stores: HomeStores,
) : WholeSagaRepository {
    override suspend fun readAll(): StoredSaga? =
        stores.profiles.profile?.let { StoredSaga(it, stores.progress.fetchEvents(), Outfit(), KeptStanding()) }

    override suspend fun eraseAll(): Unit = error("This test erases nothing.")

    override suspend fun replaceAll(saga: StoredSaga): Unit = error("This test restores nothing.")
}

/**
 * What a timeline test needs on `HomeStores`' repositories: the real use cases through a [TimelineLog], the photos'
 * fake, and the `shown` flow of the root, which the test moves with [appear] and [leave].
 */
class TimelineRig(
    profile: PlayerProfile? = HomeStub.family,
    events: List<ProgressEvent> = TimelineStub.familyEvents,
) {
    val stores = HomeStores(profile, events = events)
    val photos = FakeLoadPhotos()
    val shown = MutableSharedFlow<Boolean>(replay = 1, extraBufferCapacity = 8)

    val log =
        TimelineLog(
            DefaultGetTimelineUseCase(StubContentRepository(stores.catalog), StoresWholeSaga(stores)),
            stores.deleteEvent(),
            DefaultUpdateJournalUseCase(
                StubContentRepository(stores.catalog),
                stores.profiles,
                stores.progress,
                stores.photos,
            ) { ZoneOffset.UTC },
            stores.updateMoment(),
        )

    val useCases =
        TimelineUseCases(
            log,
            GetPhotoUseCase { _, _ -> null },
            log,
            log.journal,
            log,
            photos,
        )

    /** The tab shows. */
    fun appear() {
        shown.tryEmit(true)
    }

    /** The tab goes. */
    fun leave() {
        shown.tryEmit(false)
    }
}

/** The timeline of [rig] in a [childScope], in UTC, shown with its first read done unless [appearing] says no. */
@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.timeline(
    rig: TimelineRig,
    appearing: Boolean = true,
    scope: CoroutineScope = childScope(),
    unsavedWork: UnsavedWork = UnsavedWork(),
    openFilm: SagaFilmOpening = SagaFilmOpening { error("This test opens no film.") },
): TimelineViewModel =
    TimelineViewModel(
        useCases = rig.useCases,
        shown = rig.shown,
        unsavedWork = unsavedWork,
        now = { TimelineStub.now },
        zone = { ZoneOffset.UTC },
        openFilm = openFilm,
        scope = scope,
    ).also {
        if (appearing) rig.appear()
        runCurrent()
    }

/** The loaded timeline; fails the test elsewhere. */
val TimelineViewModel.loaded: TimelineViewState.Loaded
    get() = state.value as? TimelineViewState.Loaded ?: error("Expected the timeline, got ${state.value}")

val TimelineViewModel.content: TimelineContent get() = loaded.content

/** Every row shown, newest first. */
val TimelineViewModel.items: List<TimelineItem> get() = content.sections.flatMap { it.items }

val TimelineViewModel.editor: TimelineEditor? get() = loaded.editor

/** The first's own page open in the editor, or `null`. */
val TimelineViewModel.momentPage: EditorPage.Moment? get() = editor?.page as? EditorPage.Moment

/** The row of [kind] with the entry [id]; fails the test when none is shown. */
fun TimelineViewModel.row(kind: TimelineItem.Kind): TimelineItem = items.first { it.kind == kind }
