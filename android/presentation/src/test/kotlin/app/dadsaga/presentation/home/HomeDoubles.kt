package app.dadsaga.presentation.home

import app.dadsaga.application.AnswerSagaOfferUseCase
import app.dadsaga.application.CameraShot
import app.dadsaga.application.CaptureMomentUseCase
import app.dadsaga.application.CompleteQuestUseCase
import app.dadsaga.application.DefaultCaptureMomentUseCase
import app.dadsaga.application.DefaultCompleteQuestUseCase
import app.dadsaga.application.DefaultDefeatBossUseCase
import app.dadsaga.application.DefaultDeleteEventUseCase
import app.dadsaga.application.DefaultGetHomeOverviewUseCase
import app.dadsaga.application.DefaultMarkTitleSeenUseCase
import app.dadsaga.application.DefaultSetOutfitChoiceUseCase
import app.dadsaga.application.DefaultUndoRecordUseCase
import app.dadsaga.application.DefaultUpdateMomentUseCase
import app.dadsaga.application.DefeatBossUseCase
import app.dadsaga.application.DeleteEventUseCase
import app.dadsaga.application.FakeSagaOffers
import app.dadsaga.application.GetHomeOverviewUseCase
import app.dadsaga.application.GetPhotoUseCase
import app.dadsaga.application.HomeOverview
import app.dadsaga.application.InMemoryStanding
import app.dadsaga.application.LoadPhotosUseCase
import app.dadsaga.application.LoadedPhoto
import app.dadsaga.application.MarkTitleSeenUseCase
import app.dadsaga.application.PickedFile
import app.dadsaga.application.SetOutfitChoiceUseCase
import app.dadsaga.application.SpyOutfitRepository
import app.dadsaga.application.SpyPhotoStore
import app.dadsaga.application.SpyProfileRepository
import app.dadsaga.application.SpyProgressRepository
import app.dadsaga.application.StubContentRepository
import app.dadsaga.application.StubError
import app.dadsaga.application.UndoRecordUseCase
import app.dadsaga.application.UpdateMomentUseCase
import app.dadsaga.application.event
import app.dadsaga.application.testDad
import app.dadsaga.domain.BossFight
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DadTitle
import app.dadsaga.domain.FirstMoment
import app.dadsaga.domain.GearItem
import app.dadsaga.domain.Gender
import app.dadsaga.domain.HeroClass
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Quest
import app.dadsaga.domain.Skill
import app.dadsaga.domain.SkillCurve
import app.dadsaga.domain.SkinTone
import app.dadsaga.domain.World
import app.dadsaga.domain.WorldSpan
import app.dadsaga.presentation.film.SagaFilmOpening
import app.dadsaga.presentation.onboarding.childScope
import app.dadsaga.presentation.reminder.ReminderUseCases
import app.dadsaga.presentation.reminder.neverOffered
import app.dadsaga.presentation.root.RootLinks
import app.dadsaga.presentation.shared.HomeChoice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import kotlin.time.Duration

/**
 * iOS's `HeroStub` for home, over the real rules: a dad with a ten-month-old, Νίκος, in "Κόσμος", and Ελένη, five,
 * older than every world. iOS forces the adventure; here the children's birth days give it, the zone UTC.
 */
object HomeStub {
    val today: Instant = Instant.ofEpochSecond(1_000_000)
    val todayDay: CalendarDay = CalendarDay.of(today, ZoneOffset.UTC)
    val text = LocalizedText(el = "x", en = "x")

    val niko = Child(name = "Νίκος", birthDay = todayDay.addingMonths(-10))
    val eleni = Child(name = "Ελένη", birthDay = todayDay.addingMonths(-60), gender = Gender.GIRL)

    val profile =
        PlayerProfile(id = testDad, children = listOf(niko), heroClassID = "h-cool", dadSkinTone = SkinTone.MEDIUM_DARK)
    val family = PlayerProfile(id = testDad, children = listOf(niko, eleni), heroClassID = "h-cool")

    val catalog =
        ContentCatalog(
            worlds =
                listOf(
                    World("w1", 1, LocalizedText(el = "Κόσμος", en = "World"), text, WorldSpan.Months(0, 23)),
                    World("w2", 2, text, text, WorldSpan.Months(24, 47)),
                ),
            quests =
                listOf(
                    Quest(
                        "q1",
                        "w1",
                        LocalizedText(el = "Αποστολή", en = "Quest"),
                        text,
                        Skill.CARE,
                        xp = 20,
                        minAgeMonths = 0,
                    ),
                    Quest("q2", "w2", text, text, Skill.PLAY, xp = 20, minAgeMonths = 24),
                ),
            bosses =
                listOf(
                    BossFight(
                        id = "b1",
                        worldID = "w1",
                        title = LocalizedText(el = "Αφεντικό", en = "Boss"),
                        intro = LocalizedText(el = "ι", en = "i"),
                        guide = listOf(LocalizedText(el = "βήμα", en = "step")),
                        badge = LocalizedText(el = "β", en = "b"),
                        skill = Skill.CARE,
                        xp = 100,
                        minAgeMonths = 0,
                    ),
                ),
            firsts =
                listOf(
                    FirstMoment("f1", 1, "👣", LocalizedText(el = "Πρώτα βήματα", en = "First steps"), 30, "walk"),
                    FirstMoment("f2", 2, "🐛", text, 30, "crawl"),
                ),
            heroClasses =
                listOf(
                    HeroClass("h-cool", 2, LocalizedText(el = "Cool Μπαμπάς", en = "Cool Dad"), text, look = "cool"),
                    HeroClass(
                        "h-super",
                        1,
                        LocalizedText(el = "Σούπερ Μπαμπάς", en = "Super Dad"),
                        text,
                        look = "hero",
                    ),
                ),
            gear =
                listOf(
                    GearItem("g1", Skill.CARE, "burpCloth", LocalizedText(el = "Πανάκι", en = "Burp cloth")),
                    GearItem("g2", Skill.PLAY, "unknownLook", text),
                ),
            titles =
                listOf(
                    DadTitle("t0", 0, 0, 0, name = LocalizedText(el = "Σε αναμονή", en = "In waiting")),
                    DadTitle(
                        "t1",
                        1,
                        1,
                        20,
                        gearIDs = listOf("g1", "g2"),
                        name = LocalizedText(el = "Νέος στο ταξίδι", en = "New to the journey"),
                    ),
                ),
            skillCurves = Skill.entries.map { SkillCurve(it, halfGrownXP = 80) },
        )

    /** A first before birth, and a retired first, for the grid's rules (ADR-0053 §3). */
    val picture = FirstMoment("f-picture", 3, "🖼️", text, 30, companionTrait = null, isBeforeBirth = true)
    val retired = FirstMoment("f-old", 4, "🧸", text, 30, companionTrait = null, isRetired = true)

    /** The stub's content with other quests, titles or firsts. */
    fun catalogWith(
        quests: List<Quest> = catalog.quests,
        titles: List<DadTitle> = catalog.titles,
        firsts: List<FirstMoment> = catalog.firsts,
    ): ContentCatalog =
        ContentCatalog(
            worlds = catalog.worlds,
            quests = quests,
            bosses = catalog.bosses,
            firsts = firsts,
            heroClasses = catalog.heroClasses,
            gear = catalog.gear,
            titles = titles,
            skillCurves = catalog.skillCurves,
        )

    /** An entry with [child] today. */
    fun entry(
        kind: ProgressEvent.Kind,
        child: Child = niko,
        date: Instant = today,
        note: String? = null,
    ): ProgressEvent = event(kind, child.id, date).copy(note = note)
}

/** The stores home's real query reads: a profile (or none), the entries, content and the title kept. */
class HomeStores(
    profile: PlayerProfile?,
    val catalog: ContentCatalog = HomeStub.catalog,
    events: List<ProgressEvent> = emptyList(),
) {
    val profiles = SpyProfileRepository().also { spy -> profile?.let(spy::seed) }
    val progress = SpyProgressRepository()
    val standing = InMemoryStanding()
    val outfit = SpyOutfitRepository()
    private val content = StubContentRepository(catalog)

    /** The photos the recordings keep. */
    val photos = SpyPhotoStore()

    init {
        runBlocking { events.forEach { progress.add(it) } }
    }

    suspend fun add(event: ProgressEvent) = progress.add(event)

    /** `DefaultGetHomeOverviewUseCase` over the stores, its day in UTC. */
    fun overview(): GetHomeOverviewUseCase =
        DefaultGetHomeOverviewUseCase(
            contentRepository = content,
            profileRepository = profiles,
            progressRepository = progress,
            outfitRepository = outfit,
            standingRepository = standing,
            sagaOfferRepository = FakeSagaOffers(),
            timeZone = { ZoneOffset.UTC },
        )

    /** The real recording of a quest done, into these stores. */
    fun completeQuest(): CompleteQuestUseCase =
        DefaultCompleteQuestUseCase(content, progress, profiles, photos) {
            ZoneOffset.UTC
        }

    /** The real recording of a boss got through, into these stores. */
    fun defeatBoss(): DefeatBossUseCase =
        DefaultDefeatBossUseCase(content, progress, profiles, photos) { ZoneOffset.UTC }

    /** The real Undo of an entry, from these stores. */
    fun undoRecord(): UndoRecordUseCase = DefaultUndoRecordUseCase(content, profiles, progress, standing, photos)

    /** The real close of a title card, into these stores. */
    fun markTitleSeen(): MarkTitleSeenUseCase = DefaultMarkTitleSeenUseCase(standing)

    /** The real capture of a first, into these stores, its days in UTC. */
    fun captureMoment(): CaptureMomentUseCase =
        DefaultCaptureMomentUseCase(content, progress, profiles, photos) { ZoneOffset.UTC }

    /** The real edit of a recorded first, into these stores, its days in UTC. */
    fun updateMoment(): UpdateMomentUseCase =
        DefaultUpdateMomentUseCase(content, profiles, progress, photos) { ZoneOffset.UTC }

    /** The real deletion of an entry, from these stores. */
    fun deleteEvent(): DeleteEventUseCase = DefaultDeleteEventUseCase(content, profiles, progress, standing, photos)

    /** The real wardrobe choice, into these stores. */
    fun setOutfitChoice(): SetOutfitChoiceUseCase =
        DefaultSetOutfitChoiceUseCase(content, profiles, progress, outfit, standing)
}

/**
 * The real recording use cases over [stores], counted; a save can wait until the test lets it go, or fail, as the test
 * says. iOS's `FakeProgress` holds and fails its saves the same way. An Undo holds and fails with the saves, unless
 * [undoFails] or [undoHolds] say so alone; a title card's close fails with [markSeenFails].
 */
class ControlledRecording(
    stores: HomeStores,
) {
    private val completeBase = stores.completeQuest()
    private val defeatBase = stores.defeatBoss()
    private val undoBase = stores.undoRecord()
    private val markSeenBase = stores.markTitleSeen()
    private val captureBase = stores.captureMoment()
    private val updateBase = stores.updateMoment()
    private val deleteBase = stores.deleteEvent()

    /** The entries each deletion was asked for, in order. */
    val deleted = mutableListOf<UUID>()

    /** The firsts each edit was asked for, in order. */
    val updated = mutableListOf<UUID>()

    /** The entries each Undo was asked for, in order. */
    val undone = mutableListOf<UUID>()

    /** The titles each close was asked for, in order. */
    val markedSeen = mutableListOf<String>()

    var undoFails = false
    var undoHolds = false
    var markSeenFails = false

    /** The child each save was asked for, in order, before it was held or failed. */
    val recordedWith = mutableListOf<UUID>()

    /** The note and the photos' bytes each save was given, in order. */
    val journals = mutableListOf<Pair<String?, List<List<Byte>>>>()

    /** The date each save was given, in order (ADR-0147). */
    val dates = mutableListOf<Instant>()

    var holds = false
    var fails = false
    val held = mutableListOf<CompletableDeferred<Unit>>()

    private suspend fun gate(childID: UUID?) {
        childID?.let { recordedWith += it }
        if (holds) CompletableDeferred<Unit>().also { held += it }.await()
        if (fails) throw StubError()
    }

    val completeQuest =
        CompleteQuestUseCase { id, child, date, journal, now ->
            journals += journal.note to journal.photos.map { it.toList() }
            dates += date
            gate(child)
            completeBase.execute(id, child, date, journal, now)
        }

    val defeatBoss =
        DefeatBossUseCase { id, child, date, journal, now ->
            journals += journal.note to journal.photos.map { it.toList() }
            dates += date
            gate(child)
            defeatBase.execute(id, child, date, journal, now)
        }

    val captureMoment =
        CaptureMomentUseCase { request, now ->
            journals += request.journal.note to request.journal.photos.map { it.toList() }
            gate(request.childID)
            captureBase.execute(request, now)
        }

    /** An edit holds and fails with the saves. */
    val updateMoment =
        UpdateMomentUseCase { id, date, note, photos, now ->
            updated += id
            gate(null)
            updateBase.execute(id, date, note, photos, now)
        }

    /** A deletion holds and fails with the saves. */
    val deleteEvent =
        DeleteEventUseCase { id ->
            deleted += id
            gate(null)
            deleteBase.execute(id)
        }

    val undoRecord =
        UndoRecordUseCase { eventID ->
            undone += eventID
            if (undoHolds) CompletableDeferred<Unit>().also { held += it }.await()
            if (undoFails) throw StubError()
            undoBase.execute(eventID)
        }

    val markTitleSeen =
        MarkTitleSeenUseCase { titleID ->
            markedSeen += titleID
            if (markSeenFails) throw StubError()
            markSeenBase.execute(titleID)
        }

    /** Lets every held save go. */
    fun release() {
        holds = false
        undoHolds = false
        held.forEach { it.complete(Unit) }
        held.clear()
    }
}

/**
 * Home's query through [base], counted; a read can wait until the test lets it go, or fail, as the test says. iOS's
 * `FakeProgress` holds and fails its overviews the same way.
 */
class ControlledOverview(
    private val base: GetHomeOverviewUseCase,
) : GetHomeOverviewUseCase {
    var reads = 0
        private set

    /** The children each read asked for, in order. */
    val askedFor = mutableListOf<UUID?>()

    var holds = false
    var fails = false

    /** A read reads the store first, then waits: what it brings is from before the test lets it go. */
    var holdsAfterRead = false
    val held = mutableListOf<CompletableDeferred<Unit>>()

    override suspend fun execute(
        childID: UUID?,
        worldID: String?,
        date: Instant,
    ): HomeOverview? {
        reads += 1
        askedFor += childID
        if (holds) CompletableDeferred<Unit>().also { held += it }.await()
        if (fails) throw StubError()
        val overview = base.execute(childID, worldID, date)
        if (holdsAfterRead) CompletableDeferred<Unit>().also { held += it }.await()
        return overview
    }

    /** Lets every held read go. */
    fun release() {
        holds = false
        holdsAfterRead = false
        held.forEach { it.complete(Unit) }
        held.clear()
    }
}

/** Home in a [childScope], shown, its first read done. Without [recording], a save fails the test. */
@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.home(
    overview: GetHomeOverviewUseCase,
    shown: Flow<Boolean> = MutableStateFlow(true),
    zone: ZoneId = ZoneOffset.UTC,
    scope: CoroutineScope = childScope(),
    recording: ControlledRecording? = null,
    now: () -> Instant = { HomeStub.today },
    undoTime: Duration = UndoOfferTime.STANDARD,
    loadPhotos: LoadPhotosUseCase = FakeLoadPhotos(),
    getPhoto: GetPhotoUseCase = GetPhotoUseCase { _, _ -> null },
    choice: HomeChoice = HomeChoice(),
    reminder: ReminderUseCases = neverOffered(),
    links: RootLinks = RootLinks(),
    answerSagaOffer: AnswerSagaOfferUseCase = AnswerSagaOfferUseCase { error("This test answers no film offer.") },
    openFilm: SagaFilmOpening = SagaFilmOpening { error("This test opens no film.") },
): HomeViewModel =
    HomeViewModel(
        useCases =
            HomeUseCases(
                overview,
                recording?.completeQuest
                    ?: CompleteQuestUseCase { _, _, _, _, _ -> error("This test records nothing.") },
                recording?.defeatBoss ?: DefeatBossUseCase { _, _, _, _, _ -> error("This test records nothing.") },
                recording?.undoRecord ?: UndoRecordUseCase { error("This test undoes nothing.") },
                recording?.markTitleSeen ?: MarkTitleSeenUseCase { },
                loadPhotos,
                getPhoto,
                recording?.captureMoment ?: CaptureMomentUseCase { _, _ -> error("This test captures nothing.") },
                recording?.updateMoment ?: UpdateMomentUseCase { _, _, _, _, _ -> error("This test edits nothing.") },
                recording?.deleteEvent ?: DeleteEventUseCase { error("This test deletes nothing.") },
                reminder,
                answerSagaOffer,
            ),
        shown = shown,
        choice = choice,
        links = links,
        openFilm = openFilm,
        now = now,
        zone = { zone },
        undoTime = { undoTime },
        scope = scope,
    ).also { runCurrent() }

/** Home's content; fails the test elsewhere. */
val HomeViewModel.loaded: HomeContent
    get() = loadedState.content

/** Home's whole loaded state, with its sheet and row; fails the test elsewhere. */
val HomeViewModel.loadedState: HomeViewState.Loaded
    get() = state.value as? HomeViewState.Loaded ?: error("Expected home, got ${state.value}")

/** The sheet open on home, or `null`. */
val HomeViewModel.sheet: HomeSheet?
    get() = loadedState.sheet

/** Lets [duration] of virtual time pass, and what fell due runs. */
@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.pass(duration: Duration) {
    advanceTimeBy(duration)
    runCurrent()
}

/** Each mark's growth as drawn, in the skills' order. */
val HomeViewModel.growths: List<Double>
    get() = loaded.skills.marks.map { it.growth }

/** Each mark's rises, in the skills' order. */
val HomeViewModel.rises: List<Int>
    get() = loaded.skills.marks.map { it.rises }

/** Opens [cardID]'s sheet and records it, quest or boss; the save done. */
@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.record(
    sut: HomeViewModel,
    cardID: String = "q1",
) {
    sut.selectCard(cardID)
    if (sut.sheet?.card is BossDetail) sut.defeatSelectedBoss() else sut.completeSelectedQuest()
    runCurrent()
}

/**
 * The photos a sheet brings in, as the test says: each picked file's bytes, `null` (can't be read) or a throw; a load
 * can wait until the test lets it go. Logs what was asked, so a test sees the order and that no date was read.
 */
class FakeLoadPhotos : LoadPhotosUseCase {
    /** Each file's draft copy; a file missing here can't be read. */
    val bytes = mutableMapOf<PickedFile, ByteArray>()

    /** When each file says it was taken, given only when asked; a file missing here says no time. */
    val takenDates = mutableMapOf<PickedFile, Instant>()

    /** Files whose read throws. */
    val throwing = mutableSetOf<PickedFile>()

    /** Every picked file read, in order, with whether its date was asked for. */
    val reads = mutableListOf<Pair<PickedFile, Boolean>>()

    /** Reads that ended, in order; one cancelled while it waited never gets here. */
    val finished = mutableListOf<PickedFile>()

    /** Reads cancelled while held. */
    val cancelled = mutableListOf<PickedFile>()

    var holds = false
    val held = mutableListOf<CompletableDeferred<Unit>>()

    /** What `newCameraShot` gives; `null`: no room. */
    var shot: CameraShot? = CameraShot(UUID(0, 1), "content://app.dadsaga.test/shot")
    val shotsMade = mutableListOf<CameraShot>()

    /** What the camera app wrote; `null`: nothing usable. */
    var cameraBytes: ByteArray? = byteArrayOf(42)
    val discarded = mutableListOf<CameraShot>()

    override suspend fun picked(
        photo: PickedFile,
        readsTakenDate: Boolean,
    ): LoadedPhoto? {
        reads += photo to readsTakenDate
        try {
            if (holds) CompletableDeferred<Unit>().also { held += it }.await()
        } catch (stop: CancellationException) {
            cancelled += photo
            throw stop
        }
        finished += photo
        if (photo in throwing) throw StubError()
        return bytes[photo]?.let { LoadedPhoto(it, takenDates[photo]?.takeIf { readsTakenDate }) }
    }

    /** `newCameraShot` waits, as on IO, until the test lets it go. */
    var shotHolds = false

    override suspend fun newCameraShot(): CameraShot? {
        if (shotHolds) CompletableDeferred<Unit>().also { held += it }.await()
        return shot?.also { shotsMade += it }
    }

    override suspend fun cameraShot(shot: CameraShot): ByteArray? = cameraBytes

    override suspend fun discard(shot: CameraShot) {
        discarded += shot
    }

    /** Lets every held read go. */
    fun release() {
        holds = false
        shotHolds = false
        held.forEach { it.complete(Unit) }
        held.clear()
    }
}
