package app.dadsaga.application

import app.dadsaga.domain.Audience
import app.dadsaga.domain.BossFight
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DadProgress
import app.dadsaga.domain.FamilyEdit
import app.dadsaga.domain.HeroEdit
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.OutfitChoice
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.Preferences
import app.dadsaga.domain.ProfileRules
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Quest
import app.dadsaga.domain.Skill
import app.dadsaga.domain.StoredSaga
import app.dadsaga.domain.World
import app.dadsaga.domain.WorldSpan
import app.dadsaga.domain.uuidString
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.yield
import java.time.Instant
import java.util.UUID

// The Swift core's test doubles and values (UseCaseTests, Authors+Testing, ProgressUseCaseTests, MomentUseCaseTests,
// EntryPhotoUseCaseTests, ProfileUseCaseTests, OutfitUseCaseTests, SettingsUseCaseTests, RemovedChildUseCaseTests,
// SweepOrphanPhotosUseCaseTests, ReminderTestDoubles), with only the members 2.1a's to 2.1d's ports have.
// Test fixtures, so :data's replays run the use cases over them too (ADR-0087 §6). Plain classes: `runTest` runs on
// one thread.

/** The one player of a test saga: until the co-op version every entry's author is the one profile (ADR-0065 §5). */
val testDad: UUID = UUID.fromString("D0D0D0D0-0000-4000-8000-000000000001")

/** The other parent in the family: their entries are the family's, never the test dad's (ADR-0065 §3). */
val partner: UUID = UUID.fromString("0A0A0A0A-0000-4000-8000-000000000002")

/** A day the test knows exists. */
fun day(
    year: Int,
    month: Int,
    day: Int,
): CalendarDay = checkNotNull(CalendarDay.of(year, month, day)) { "$year-$month-$day is no day" }

/** The test dad's profile. Tests about identity pass `id` themselves. */
fun profile(
    children: List<Child>,
    id: UUID = testDad,
): PlayerProfile = PlayerProfile(id = id, children = children, heroClassID = "h1")

/** An entry by the test dad, unless the test names its author. */
fun event(
    kind: ProgressEvent.Kind,
    childID: UUID,
    date: Instant,
    authorID: UUID = testDad,
): ProgressEvent = ProgressEvent(authorID = authorID, kind = kind, childID = childID, date = date)

/** Image data with these bytes. */
fun bytes(vararg values: Int): ByteArray = ByteArray(values.size) { values[it].toByte() }

/** The test dad's progress with [events]: Swift's `DadProgress(events:catalog:)`. */
fun testDadsProgress(
    events: List<ProgressEvent>,
    catalog: ContentCatalog,
): DadProgress = DadProgress.of(profile(emptyList()), events, catalog)

/** What the change gave in XP: the app never shows it (ADR-0055 §7), the tests check it. */
val ProgressChange.gainedXP: Int get() = after.totalXP - before.totalXP

object Stub {
    val text = LocalizedText(el = "x", en = "x")

    val catalog =
        ContentCatalog(
            worlds =
                listOf(
                    World("w1", 1, text, text, WorldSpan.Months(min = 0, max = 8)),
                    World("w2", 2, text, text, WorldSpan.Months(min = 9, max = 24)),
                ),
            quests =
                listOf(
                    Quest("q1", "w1", text, text, Skill.CARE, xp = 20, minAgeMonths = 0),
                    Quest("q2", "w2", text, text, Skill.PLAY, xp = 20, minAgeMonths = 9),
                    Quest("q3", "w2", text, text, Skill.PLAY, xp = 20, minAgeMonths = 15),
                ),
            bosses =
                listOf(
                    boss("b1"),
                    boss("b-sibling", onlyFor = setOf(Audience.YOUNGER_SIBLING)),
                ),
            firsts = emptyList(),
        )

    private fun boss(
        id: String,
        onlyFor: Set<Audience> = emptySet(),
    ) = BossFight(
        id = id,
        worldID = "w2",
        title = text,
        intro = text,
        guide = emptyList(),
        badge = text,
        skill = Skill.CARE,
        xp = 100,
        minAgeMonths = 12,
        onlyFor = onlyFor,
    )
}

/** The content as given, or content that can't be read. */
class StubContentRepository(
    private val result: Result<ContentCatalog>,
) : ContentRepository {
    constructor(catalog: ContentCatalog) : this(Result.success(catalog))

    override suspend fun fetchCatalog(): ContentCatalog = result.getOrThrow()
}

/** The test dad, stored: the author of everything a recording use case records in a test. */
class TheDad(
    val profile: PlayerProfile = profile(listOf(Child(name = "Λένα", birthDay = null))),
) : ProfileRepository {
    /** The test dad with these children, for what looks at who a child is: a first's day is checked by the birth. */
    constructor(children: List<Child>) : this(profile(children))

    override suspend fun fetchProfile(): PlayerProfile = profile

    override suspend fun create(profile: PlayerProfile) = Unit

    override suspend fun save(edit: FamilyEdit) = Unit

    override suspend fun save(edit: HeroEdit) = Unit

    override suspend fun bringBack(childID: UUID) = Unit

    override suspend fun deleteForGood(childID: UUID): List<String> = emptyList()
}

/** No profile stored, before onboarding, until a test seeds one. */
class SpyProfileRepository : ProfileRepository {
    var profile: PlayerProfile? = null
        private set

    /** A test's given: any profile, over whatever is stored. */
    fun seed(profile: PlayerProfile) {
        this.profile = profile
    }

    /** How many edits reached the store. */
    var editCount = 0
        private set

    /** The photos of the entries deleted with the child, as the test sets them. */
    var photosOfRemoved: List<String> = emptyList()

    override suspend fun fetchProfile(): PlayerProfile? = profile

    override suspend fun create(profile: PlayerProfile) {
        if (this.profile != null) throw ProfileEditException(ProfileEditError.ProfileExists)
        this.profile = profile
    }

    override suspend fun save(edit: FamilyEdit) {
        val stored = stored()
        profile =
            stored.copy(
                removedChildren = stored.removedChildren + stored.children.filter { it.id in edit.removedIDs },
                children = edit.appliedTo(stored.children),
                hasPartner = edit.hasPartner ?: stored.hasPartner,
            )
        editCount += 1
    }

    override suspend fun save(edit: HeroEdit) {
        profile = edit.appliedTo(stored())
        editCount += 1
    }

    /**
     * Back in the family's order is the store's business; here the child goes last. Refuses as the store does: only a
     * removed child, and only while the family has room (ADR-0068 §3).
     */
    override suspend fun bringBack(childID: UUID) {
        val stored = profile
        val child =
            stored?.removedChildren?.firstOrNull { it.id == childID }
                ?: throw ProfileEditException(ProfileEditError.NotRemoved)
        ProfileRules.checkSize(stored.children.size + 1, 1)
        profile =
            stored.copy(
                removedChildren = stored.removedChildren.filter { it.id != childID },
                children = stored.children + child,
            )
        editCount += 1
    }

    override suspend fun deleteForGood(childID: UUID): List<String> {
        val stored = profile
        if (stored == null || stored.removedChildren.none { it.id == childID }) {
            throw ProfileEditException(ProfileEditError.NotRemoved)
        }
        profile = stored.copy(removedChildren = stored.removedChildren.filter { it.id != childID })
        editCount += 1
        return photosOfRemoved
    }

    private fun stored(): PlayerProfile = profile ?: throw ProfileEditException(ProfileEditError.NoProfile)
}

/** The dad's wardrobe choices, in memory. */
class SpyOutfitRepository(
    outfit: Outfit = Outfit(),
) : OutfitRepository {
    var outfit: Outfit = outfit
        private set

    override suspend fun fetchOutfit(): Outfit = outfit

    override suspend fun setChoice(
        choice: OutfitChoice,
        skill: Skill,
    ): Outfit {
        outfit =
            Outfit(if (choice == OutfitChoice.Automatic) outfit.choices - skill else outfit.choices + (skill to choice))
        return outfit
    }
}

/** The dad's preferences, in memory: the defaults until a save. */
class InMemoryPreferences : PreferencesRepository {
    private var stored = Preferences.DEFAULT

    override suspend fun fetch(): Preferences = stored

    override suspend fun save(preferences: Preferences) {
        stored = preferences
    }
}

/** A saga as [WholeSagaRepository] reads it; writes are not expected. */
class StoredWholeSaga(
    private val saga: StoredSaga?,
) : WholeSagaRepository {
    override suspend fun readAll(): StoredSaga? = saga

    override suspend fun eraseAll(): Unit = error("Not expected")

    override suspend fun replaceAll(saga: StoredSaga): Unit = error("Not expected")
}

/** Counts the erases that reached the store, or fails every one, like a store that can't be written. */
class SpyWholeSaga(
    private val fails: Boolean = false,
) : WholeSagaRepository {
    class Failure : Exception()

    var callCount = 0
        private set

    override suspend fun readAll(): StoredSaga? = null

    override suspend fun eraseAll() {
        if (fails) throw Failure()
        callCount += 1
    }

    override suspend fun replaceAll(saga: StoredSaga): Unit = error("Not expected")
}

/** A profile store that can't be read, nor written. */
class UnreadableProfiles : ProfileRepository {
    class Failure : Exception()

    override suspend fun fetchProfile(): PlayerProfile = throw Failure()

    override suspend fun create(profile: PlayerProfile): Unit = throw Failure()

    override suspend fun save(edit: FamilyEdit): Unit = throw Failure()

    override suspend fun save(edit: HeroEdit): Unit = throw Failure()

    override suspend fun bringBack(childID: UUID): Unit = throw Failure()

    override suspend fun deleteForGood(childID: UUID): List<String> = throw Failure()
}

/** A progress store that can't be read, nor written. */
class UnreadableProgress : ProgressRepository {
    class Failure : Exception()

    override suspend fun fetchEvents(): List<ProgressEvent> = throw Failure()

    override suspend fun referencedPhotoIDs(): Set<String> = throw Failure()

    override suspend fun add(event: ProgressEvent): Unit = throw Failure()

    override suspend fun addUnlessRecorded(event: ProgressEvent): Boolean = throw Failure()

    override suspend fun update(event: ProgressEvent): Unit = throw Failure()

    override suspend fun delete(id: UUID): Unit = throw Failure()
}

class SpyProgressRepository : ProgressRepository {
    private val events = mutableListOf<ProgressEvent>()

    override suspend fun fetchEvents(): List<ProgressEvent> = events.toList()

    /** As the store's photo rows: every entry's, whatever its kind. */
    override suspend fun referencedPhotoIDs(): Set<String> = events.flatMap { it.photoIDs }.toSet()

    override suspend fun add(event: ProgressEvent) {
        events += event
    }

    /** As the store: a boss by the same author, a first by anyone (ADR-0065 §3.3). */
    override suspend fun addUnlessRecorded(event: ProgressEvent): Boolean {
        val isBoss = event.kind is ProgressEvent.Kind.Boss
        val isRecorded =
            events.any { stored ->
                val countsForThisAuthor = !isBoss || stored.authorID == event.authorID
                stored.kind == event.kind && stored.childID == event.childID && countsForThisAuthor
            }
        if (isRecorded) return false
        events += event
        return true
    }

    override suspend fun update(event: ProgressEvent) {
        val index = events.indexOfFirst { it.id == event.id }
        if (index < 0) throw ProgressException(ProgressError.UnknownEvent)
        events[index] = event
    }

    private var deleteFails = false

    /** The next delete throws; the one after works again. */
    fun failNextDelete() {
        deleteFails = true
    }

    override suspend fun delete(id: UUID) {
        if (deleteFails) {
            deleteFails = false
            throw StubError()
        }
        events.removeAll { it.id == id }
    }
}

/** Shows no events, then finds the event already stored when adding: another save got there first. */
class LosesRace : ProgressRepository {
    override suspend fun fetchEvents(): List<ProgressEvent> = emptyList()

    override suspend fun referencedPhotoIDs(): Set<String> = emptySet()

    override suspend fun add(event: ProgressEvent) = Unit

    override suspend fun addUnlessRecorded(event: ProgressEvent): Boolean = false

    override suspend fun update(event: ProgressEvent) = Unit

    override suspend fun delete(id: UUID) = Unit
}

/** Reads from the wrapped repository; every write fails, like a full disk. */
class FailingUpdates(
    private val base: ProgressRepository,
) : ProgressRepository {
    class Failure : Exception()

    override suspend fun fetchEvents(): List<ProgressEvent> = base.fetchEvents()

    override suspend fun referencedPhotoIDs(): Set<String> = base.referencedPhotoIDs()

    override suspend fun add(event: ProgressEvent): Unit = throw Failure()

    override suspend fun addUnlessRecorded(event: ProgressEvent): Boolean = throw Failure()

    override suspend fun update(event: ProgressEvent): Unit = throw Failure()

    override suspend fun delete(id: UUID): Unit = throw Failure()
}

/** Finds the entry gone when updating it: deleted meanwhile, on another screen. */
class DeletedBeforeUpdate(
    private val base: ProgressRepository,
) : ProgressRepository by base {
    override suspend fun update(event: ProgressEvent) {
        base.delete(event.id)
        base.update(event)
    }
}

/** Suspends before deleting through [base], as a store on disk does, so a deletion outside a block sees a cancel. */
class YieldsBeforeDeletingEvents(
    private val base: ProgressRepository,
) : ProgressRepository by base {
    override suspend fun delete(id: UUID) {
        yield()
        base.delete(id)
    }
}

/** Writes through [base], then waits at [gate]: a store that has committed and is on its way back. */
class CommitsThenWaits(
    private val base: ProgressRepository,
    private val gate: CompletableDeferred<Unit>,
) : ProgressRepository {
    override suspend fun fetchEvents(): List<ProgressEvent> = base.fetchEvents()

    override suspend fun referencedPhotoIDs(): Set<String> = base.referencedPhotoIDs()

    override suspend fun add(event: ProgressEvent) {
        base.add(event)
        gate.await()
    }

    override suspend fun addUnlessRecorded(event: ProgressEvent): Boolean {
        val added = base.addUnlessRecorded(event)
        gate.await()
        return added
    }

    override suspend fun update(event: ProgressEvent) {
        base.update(event)
        gate.await()
    }

    override suspend fun delete(id: UUID) {
        base.delete(id)
        gate.await()
    }
}

/** Keeps "photos" in memory, exactly as given. It can fail on the nth save, like a full disk. */
class SpyPhotoStore(
    private val failingOnSave: Int? = null,
) : PhotoStore {
    class Failure : Exception()

    private val files = mutableMapOf<String, ByteArray>()

    /** The photos kept, by id, as lists so that they compare by content. */
    val stored: Map<String, List<Byte>> get() = files.mapValues { it.value.toList() }

    /** Every photo ever written, kept or not, the failed one included. */
    var saveCount = 0
        private set

    override suspend fun save(imageData: ByteArray): String {
        saveCount += 1
        if (saveCount == failingOnSave) throw Failure()
        val id = UUID.randomUUID().uuidString
        files[id] = imageData.copyOf()
        return id
    }

    /** Swift's spy: the size asked for, then the photo's bytes. */
    override suspend fun thumbnail(
        id: String,
        maxPixelSize: Int,
    ): ByteArray? = files[id]?.let { "thumb$maxPixelSize:".toByteArray() + it }

    override suspend fun delete(id: String) {
        files.remove(id)
    }

    override suspend fun deleteAll() {
        files.clear()
    }

    /** Undated, as Swift's spy lists them: never swept. A suite that sweeps uses [DatedPhotoStore]. */
    override suspend fun storedPhotos(): List<StoredPhoto> = files.keys.map { StoredPhoto(it, savedAt = null) }

    private val damaged = mutableSetOf<String>()

    /** The file stays, but can no longer be read as a photo. */
    fun damage(id: String) {
        damaged += id
    }

    override suspend fun storedData(id: String): ByteArray = files[id]?.copyOf() ?: throw Failure()

    /** Kept exactly as given, as the store keeps an adopted JPEG. */
    override suspend fun adopt(jpeg: ByteArray): String {
        val id = UUID.randomUUID().uuidString
        files[id] = jpeg.copyOf()
        return id
    }

    override suspend fun readablePhotos(among: Set<String>): Set<String> =
        among
            .filter {
                it in files && it !in damaged
            }.toSet()
}

/** Suspends before deleting each file through [base], as a store on disk does. */
class YieldingPhotos(
    private val base: PhotoStore,
) : PhotoStore by base {
    override suspend fun delete(id: String) {
        yield()
        base.delete(id)
    }

    override suspend fun deleteAll() {
        yield()
        base.deleteAll()
    }
}

/** Photos with the date each file was written; `null` is a file whose date can't be read. */
class DatedPhotoStore(
    files: Map<String, Instant?>,
) : PhotoStore {
    private val files = files.toMutableMap()

    val ids: List<String> get() = files.keys.sorted()

    override suspend fun storedPhotos(): List<StoredPhoto> = files.map { StoredPhoto(it.key, it.value) }

    override suspend fun save(imageData: ByteArray): String = ""

    override suspend fun thumbnail(
        id: String,
        maxPixelSize: Int,
    ): ByteArray? = null

    override suspend fun delete(id: String) {
        files.remove(id)
    }

    override suspend fun deleteAll() {
        files.clear()
    }

    override suspend fun storedData(id: String): ByteArray = error("Not expected")

    override suspend fun adopt(jpeg: ByteArray): String = error("Not expected")

    override suspend fun readablePhotos(among: Set<String>): Set<String> = error("Not expected")
}

/** Swift's `StubError.boom`: a write that fails. */
class StubError : Exception()

/** What the store keeps for the standing, in memory. Counts its writes. */
class InMemoryStanding(
    kept: KeptStanding = KeptStanding(),
) : StandingRepository {
    var kept: KeptStanding = kept
        private set

    var writes = 0
        private set

    private var failsToKeep = false

    /**
     * A title that lands right after the next read, as one the sync applier keeps from another of the parent's phones
     * between a use case's read and its write.
     */
    private var keptAfterNextRead: String? = null

    override suspend fun fetchKept(): KeptStanding {
        val read = kept
        keptAfterNextRead?.let {
            kept = kept.copy(titleID = it)
            keptAfterNextRead = null
        }
        return read
    }

    fun keepAfterNextRead(titleID: String) {
        keptAfterNextRead = titleID
    }

    override suspend fun keep(
        titleID: String,
        catalog: ContentCatalog,
    ) {
        if (failsToKeep) throw StubError()
        val merged = kept.keeping(titleID, catalog)
        if (merged == kept) return
        writes += 1
        kept = merged
    }

    override suspend fun markSeen(titleID: String) {
        writes += 1
        kept = kept.copy(seenTitleID = titleID)
    }

    fun failKeeping() {
        failsToKeep = true
    }
}

/** Keeps through [base], then waits at [gate]: a store that has committed the title and is on its way back. */
class KeepsThenWaits(
    private val base: InMemoryStanding,
    private val gate: CompletableDeferred<Unit>,
) : StandingRepository by base {
    override suspend fun keep(
        titleID: String,
        catalog: ContentCatalog,
    ) {
        base.keep(titleID, catalog)
        gate.await()
    }
}
