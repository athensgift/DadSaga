package app.dadsaga.data.persistence

import app.dadsaga.application.DefaultBringBackChildUseCase
import app.dadsaga.application.DefaultDeleteChildForGoodUseCase
import app.dadsaga.application.DefaultGetHomeOverviewUseCase
import app.dadsaga.application.DefaultGetTimelineUseCase
import app.dadsaga.application.DefaultMakeSagaCopyUseCase
import app.dadsaga.application.DefaultRestoreSagaUseCase
import app.dadsaga.application.DefaultUpdateFamilyUseCase
import app.dadsaga.application.FakeSagaOffers
import app.dadsaga.application.HomeOverview
import app.dadsaga.application.NoReminders
import app.dadsaga.application.PhotoStore
import app.dadsaga.application.PickedFile
import app.dadsaga.application.ProfileEditError
import app.dadsaga.application.ProfileEditException
import app.dadsaga.application.SpyPhotoStore
import app.dadsaga.application.StubContentRepository
import app.dadsaga.application.bytes
import app.dadsaga.application.day
import app.dadsaga.data.BundledContentLoader
import app.dadsaga.data.sagacopy.SagaCopyFormat
import app.dadsaga.data.sagacopy.ZipSagaCopyFiles
import app.dadsaga.data.sagacopy.fileOpener
import app.dadsaga.data.sagacopy.fileSink
import app.dadsaga.data.sagacopy.picked
import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildEdit
import app.dadsaga.domain.ChildField
import app.dadsaga.domain.FamilyEdit
import app.dadsaga.domain.Gender
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProfileValidationError
import app.dadsaga.domain.ProfileValidationException
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Skill
import app.dadsaga.domain.SkinTone
import app.dadsaga.domain.Timeline
import app.dadsaga.domain.uuidString
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/**
 * The Swift core's `RemovedChildTests` (ADR-0065 §4): the use cases over the store, the bundled content, a photo store
 * in memory and real copy files. A removed child is on no screen, not even the restore's question, and in none of the
 * family's counts, the dad's entries with them still count; removing and bringing back change no one's standing;
 * deleting for good takes the child's entries and keeps the title; a copy carries a removed child as removed, and
 * none once deleted for good. The three Swift seeds by importing a copy are seeded here by `create`, which writes the
 * same rows.
 */
class RemovedChildTests {
    @TempDir
    lateinit var directory: File

    private val store: LocalStore by lazy { LocalStore.at(storeFile(directory)) }
    private val photos = SpyPhotoStore()
    private val offers = FakeSagaOffers()
    private val content = StubContentRepository(BundledContentLoader.load())

    /** Swift's `Date(timeIntervalSinceReferenceDate: 815_000_000)`. */
    private val madeAt = Instant.ofEpochSecond(978_307_200L + 815_000_000L)
    private val utc = { ZoneOffset.UTC }

    private val dadID = UUID.randomUUID()
    private val partnerID = UUID.randomUUID()
    private val lena =
        Child(name = "Λένα 🌟", birthDay = day(2023, 11, 14), gender = Gender.GIRL, skinTone = SkinTone.MEDIUM)
    private val unborn = Child(name = "Μπέμπης", birthDay = null, gender = Gender.BOY, skinTone = SkinTone.DARK)
    private val removed = Child(name = "Ίρις", birthDay = day(2022, 3, 1))

    private fun dads(
        kind: ProgressEvent.Kind,
        childID: UUID,
        date: Instant,
        photoIDs: List<String> = emptyList(),
    ) = ProgressEvent(authorID = dadID, kind = kind, childID = childID, date = date, photoIDs = photoIDs)

    private suspend fun home(childID: UUID?): HomeOverview? =
        DefaultGetHomeOverviewUseCase(
            content,
            store.profiles,
            store.progress,
            store.outfit,
            store.standing,
            offers,
            utc,
        ).execute(childID, null, madeAt)

    private suspend fun timeline() = DefaultGetTimelineUseCase(content, store.wholeSaga).execute()

    private val updateFamily get() = DefaultUpdateFamilyUseCase(store.profiles, NoReminders(), utc)

    private val deleteForGood
        get() =
            DefaultDeleteChildForGoodUseCase(
                content,
                store.profiles,
                store.progress,
                store.standing,
                offers,
                photos,
                NoReminders(),
            )

    private data class Standing(
        val totalXP: Int,
        val cardsDone: Int,
        val titleID: String?,
        val skillXP: Map<Skill, Int>,
    )

    private suspend fun standing(): Standing {
        val home = checkNotNull(home(null))
        return Standing(
            totalXP = home.progress.totalXP,
            cardsDone = home.progress.cardsDone,
            titleID = home.standing.title?.id,
            skillXP = Skill.entries.associateWith { home.progress.skillXP[it] ?: 0 },
        )
    }

    /** A phone's copies, in their own folder under [name]. */
    private fun files(name: String) =
        ZipSagaCopyFiles(
            directory.toPath().resolve("$name/${SagaCopyFormat.FOLDER_NAME}"),
            "test",
            utc,
            fileOpener,
            fileSink,
        )

    /** A copy of [store]'s saga, as the file the dad would pick. */
    private suspend fun copyOf(
        store: LocalStore,
        photos: PhotoStore,
        name: String,
    ): PickedFile =
        DefaultMakeSagaCopyUseCase(store.wholeSaga, offers, photos, files(name)).execute(madeAt) {}.file.picked()

    /** A phone that imported a copy, and the names its restore asked about. */
    private class Imported(
        val store: LocalStore,
        val photos: PhotoStore,
        val offers: FakeSagaOffers,
        val childNames: List<String>,
    )

    /** [file] opened and restored on a new phone named [name]. */
    private suspend fun imported(
        file: PickedFile,
        name: String,
    ): Imported {
        val other = LocalStore.at(storeFile(directory.resolve(name)))
        val otherPhotos = SpyPhotoStore()
        val otherOffers = FakeSagaOffers()
        val restore =
            DefaultRestoreSagaUseCase(
                other.wholeSaga,
                other.progress,
                otherPhotos,
                otherOffers,
                files(name),
                NoReminders(),
            )
        val opened = restore.open(file) {}
        restore.restore(opened, madeAt)
        return Imported(other, otherPhotos, otherOffers, opened.childNames)
    }

    private suspend fun remove(child: Child) = updateFamily.execute(FamilyEdit(removedIDs = setOf(child.id)), madeAt)

    /**
     * The dad, Λένα and the one not born yet; the dad's two quests with Λένα bring "t-new-to-the-journey" (2 cards,
     * 65 XP), one with a photo. Returns that photo's id.
     */
    private suspend fun family(): String {
        store.profiles.create(PlayerProfile(id = dadID, children = listOf(lena, unborn), heroClassID = "h-chef"))
        val photo = photos.save(bytes(1, 2, 3))
        store.progress.add(
            dads(ProgressEvent.Kind.Quest("q-w0-appointment"), lena.id, madeAt.minusSeconds(3_000), listOf(photo)),
        )
        store.progress.add(dads(ProgressEvent.Kind.Quest("q-w0-birth-partner"), lena.id, madeAt.minusSeconds(2_000)))
        return photo
    }

    /**
     * Swift's `fill` without the copy: Λένα and the one not born yet, a removed child, the dad's quest, boss and first
     * with Λένα and a quest with the other child, and the partner's first with the removed child.
     */
    private suspend fun sagaWithARemovedChild() {
        store.profiles.create(
            PlayerProfile(
                id = dadID,
                children = listOf(lena, unborn),
                heroClassID = "h-chef",
                removedChildren = listOf(removed),
            ),
        )
        listOf(
            dads(ProgressEvent.Kind.Quest("q-w2-car-seat"), lena.id, madeAt.minusSeconds(9_000)),
            dads(ProgressEvent.Kind.Boss("b-w1-first-fever"), lena.id, madeAt.minusSeconds(8_000)),
            dads(ProgressEvent.Kind.Quest("q-w1-tummy-time"), lena.id, madeAt.minusSeconds(7_000)),
            dads(ProgressEvent.Kind.First("f-steps"), lena.id, madeAt.minusSeconds(6_000)),
            dads(ProgressEvent.Kind.Quest("q-from-the-future"), unborn.id, madeAt.minusSeconds(5_000)),
            ProgressEvent(
                authorID = partnerID,
                kind = ProgressEvent.Kind.First("f-smile"),
                childID = removed.id,
                date = madeAt.minusSeconds(4_000),
            ),
        ).forEach { store.progress.add(it) }
    }

    @Test
    fun `given a removed child, when reading the family, home and the timeline, then they leave them out`() =
        runTest {
            sagaWithARemovedChild()

            assertEquals(
                listOf(lena.id, unborn.id),
                store.profiles
                    .fetchProfile()
                    ?.children
                    ?.map { it.id },
            )
            assertEquals(
                listOf(removed),
                store.wholeSaga
                    .readAll()
                    ?.profile
                    ?.removedChildren,
            )
            assertEquals(lena.id, home(removed.id)?.child?.id)
            val timeline = timeline()
            assertEquals(listOf(lena.id, unborn.id), timeline.children.map { it.id })
            assertTrue(timeline.entries.isNotEmpty())
            assertTrue(timeline.entries.none { it.childID == removed.id })
        }

    @Test
    fun `given a removed child, when reading home, then the dad's entries with them count, the partner's don't`() =
        runTest {
            sagaWithARemovedChild()
            val catalog = content.fetchCatalog()
            val fever = dads(ProgressEvent.Kind.Boss("b-w1-first-fever"), removed.id, madeAt.minusSeconds(3_000))
            val before = checkNotNull(home(null)).progress

            store.progress.add(fever)
            val after = checkNotNull(home(null)).progress

            assertTrue(after.totalXP > before.totalXP)
            assertEquals(setOf("b-w1-first-fever"), after.defeatedBossIDs(removed.id))
            // Every card in the timeline but the partner's first with the removed child.
            val listed = Timeline.entries(store.progress.fetchEvents(), catalog)
            assertTrue(listed.any { it.authorID == partnerID })
            assertEquals(listed.size - 1, after.cardsDone)
        }

    @Test
    fun `given four children and a removed one, when the family is renamed and saved, then the removed row stays`() =
        runTest {
            store.profiles.create(
                PlayerProfile(
                    id = dadID,
                    children = listOf(lena, unborn),
                    heroClassID = "h-chef",
                    removedChildren = listOf(removed),
                ),
            )
            store.progress.add(
                ProgressEvent(
                    authorID = partnerID,
                    kind = ProgressEvent.Kind.First("f-smile"),
                    childID = removed.id,
                    date = madeAt.minusSeconds(4_000),
                ),
            )
            val family =
                mutableListOf(
                    lena,
                    unborn,
                    Child(name = "Γιάννης", birthDay = null),
                    Child(name = "Μαρία", birthDay = null),
                )
            updateFamily.execute(FamilyEdit(added = family.takeLast(2)), madeAt)
            family[0] = family[0].copy(name = "Λενιώ")

            updateFamily.execute(FamilyEdit(changed = listOf(ChildEdit(family[0], setOf(ChildField.NAME)))), madeAt)

            val saga = checkNotNull(store.wholeSaga.readAll())
            assertEquals(family.map { it.name }, saga.profile.children.map { it.name })
            assertEquals(listOf(removed), saga.profile.removedChildren)
            assertTrue(saga.events.any { it.childID == removed.id })
        }

    @Test
    fun `given a child with entries, when removed and brought back, then no standing changes, they return in place`() =
        runTest {
            family()
            val before = standing()

            remove(lena)
            val removedStanding = standing()
            val profile = checkNotNull(store.profiles.fetchProfile())
            val timeline = timeline()
            val homeChild = home(lena.id)?.child?.id
            DefaultBringBackChildUseCase(store.profiles).execute(lena.id)
            val back = checkNotNull(store.profiles.fetchProfile())

            assertEquals("t-new-to-the-journey", before.titleID)
            assertEquals(before, removedStanding)
            assertEquals(listOf(unborn.id), profile.children.map { it.id })
            assertEquals(listOf(lena.id), profile.removedChildren.map { it.id })
            assertEquals(unborn.id, homeChild)
            assertTrue(timeline.entries.isEmpty())
            assertEquals(listOf(unborn.id), timeline.children.map { it.id })
            assertEquals(before, standing())
            assertEquals(listOf(lena.id, unborn.id), back.children.map { it.id })
            assertTrue(back.removedChildren.isEmpty())
            val timelineBack = timeline()
            assertEquals(2, timelineBack.entries.size)
            assertEquals(listOf(lena.id, unborn.id), timelineBack.children.map { it.id })
        }

    @Test
    fun `given four in the family and a removed child, when bringing them back, then refused and nothing written`() =
        runTest {
            family()
            remove(lena)
            val others = listOf("Γιάννης", "Μαρία", "Άρης").map { Child(name = it, birthDay = null) }
            updateFamily.execute(FamilyEdit(added = others), madeAt)

            val thrown =
                assertThrows<ProfileValidationException> {
                    DefaultBringBackChildUseCase(
                        store.profiles,
                    ).execute(lena.id)
                }

            assertEquals(ProfileValidationError.TooManyChildren, thrown.error)
            val profile = checkNotNull(store.profiles.fetchProfile())
            assertEquals(4, profile.children.size)
            assertEquals(listOf(lena.id), profile.removedChildren.map { it.id })
        }

    @Test
    fun `given a title from a removed child's entries, when deleted for good, then their XP goes, the title stays`() =
        runTest {
            val photo = family()
            store.progress.add(
                ProgressEvent(
                    authorID = partnerID,
                    kind = ProgressEvent.Kind.First("f-smile"),
                    childID = lena.id,
                    date = madeAt,
                ),
            )
            val keptPhoto = photos.save(bytes(4, 5, 6))
            val other =
                dads(ProgressEvent.Kind.Quest("q-w0-go-bag"), unborn.id, madeAt.minusSeconds(1_000), listOf(keptPhoto))
            store.progress.add(other)
            remove(lena)

            deleteForGood.execute(lena.id, madeAt)

            val after = standing()
            assertEquals(20, after.totalXP)
            assertEquals("t-apprentice-dad", after.titleID)
            assertEquals(listOf(other.id), store.progress.fetchEvents().map { it.id })
            assertTrue(
                store.profiles
                    .fetchProfile()
                    ?.removedChildren
                    ?.isEmpty() == true,
            )
            assertEquals(
                listOf(unborn.id),
                store.profiles
                    .fetchProfile()
                    ?.children
                    ?.map { it.id },
            )
            assertEquals(setOf(keptPhoto), photos.stored.keys)
            assertEquals(setOf(keptPhoto), store.progress.referencedPhotoIDs())
            assertTrue(photo !in photos.stored)
        }

    @Test
    fun `given a child in the family or an unknown id, when deleting for good, then notRemoved, nothing written`() =
        runTest {
            val photo = family()
            val before = checkNotNull(store.wholeSaga.readAll())

            val inFamily = assertThrows<ProfileEditException> { deleteForGood.execute(lena.id, madeAt) }
            val direct = assertThrows<ProfileEditException> { store.profiles.deleteForGood(lena.id) }
            val unknown = assertThrows<ProfileEditException> { deleteForGood.execute(UUID.randomUUID(), madeAt) }

            assertEquals(
                List(3) { ProfileEditError.NotRemoved },
                listOf(inFamily.error, direct.error, unknown.error),
            )
            assertEquals(before, store.wholeSaga.readAll())
            assertTrue(photo in photos.stored)
        }

    // Copies (ADR-0057, ADR-0091)

    @Test
    fun `given a copy with a removed child, when it is opened, then the restore's question names only the family`() =
        runTest {
            sagaWithARemovedChild()

            val new = imported(copyOf(store, photos, "this"), "new")

            assertEquals(listOf(lena.name, unborn.name), new.childNames)
            assertEquals(
                listOf(removed),
                new.store.wholeSaga
                    .readAll()
                    ?.profile
                    ?.removedChildren,
            )
        }

    @Test
    fun `given an imported removed child, when a copy is made again and read, then it carries them, still removed`() =
        runTest {
            sagaWithARemovedChild()
            val original = checkNotNull(store.wholeSaga.readAll())
            val new = imported(copyOf(store, photos, "this"), "new")

            val other = imported(copyOf(new.store, new.photos, "new"), "other")

            val again = checkNotNull(other.store.wholeSaga.readAll())
            assertEquals(listOf(removed), again.profile.removedChildren)
            assertEquals(original.profile.children, again.profile.children)
            assertEquals(original.events.map { it.authorID }, again.events.map { it.authorID })
        }

    @Test
    fun `given a removed child, when a copy is made, then it carries them removed, deleted for good, not at all`() =
        runTest {
            family()
            remove(lena)
            val lenas = "${lena.id.uuidString}/birthday/1"
            val unborns = "${unborn.id.uuidString}/world/w0"
            offers.markAnswered(lenas)
            offers.markAnswered(unborns)

            val first = imported(copyOf(store, photos, "this"), "first")
            deleteForGood.execute(lena.id, madeAt)
            val second = imported(copyOf(store, photos, "this"), "second")

            assertEquals(
                listOf(lena.id),
                first.store.profiles
                    .fetchProfile()
                    ?.removedChildren
                    ?.map { it.id },
            )
            assertEquals(1, first.photos.storedPhotos().size)
            assertEquals(setOf(lenas, unborns), first.offers.answered)
            val afterDeletion = checkNotNull(second.store.wholeSaga.readAll())
            assertTrue(afterDeletion.profile.removedChildren.isEmpty())
            assertEquals(listOf(unborn.id), afterDeletion.profile.children.map { it.id })
            assertTrue(afterDeletion.events.isEmpty())
            assertTrue(second.photos.storedPhotos().isEmpty())
            assertEquals(setOf(unborns), second.offers.answered)
        }
}
