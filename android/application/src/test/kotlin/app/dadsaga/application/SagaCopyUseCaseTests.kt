package app.dadsaga.application

import app.dadsaga.domain.Child
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.OutfitChoice
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.SagaCopy
import app.dadsaga.domain.Skill
import app.dadsaga.domain.StoredSaga
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDateTime
import kotlin.coroutines.cancellation.CancellationException

/**
 * Exporting the saga to a file and importing one in its place (ADR-0057 §6, §7, ADR-0091), against doubles for the
 * store and the file: Swift's `SagaCopyUseCaseTests`, then the cancellations Kotlin adds. The file is tested in Data.
 */
class SagaCopyUseCaseTests {
    private val lena = Child(name = "Λένα", birthDay = day(2023, 11, 14))
    private val nikos = Child(name = "Νίκος", birthDay = day(2024, 2, 1))
    private val today: Instant = Instant.ofEpochSecond(1_790_000_000)
    private val picked = PickedFile("content://picked/copy.dadsaga-android")

    private fun saga(
        child: Child,
        photos: List<List<String>>,
    ) = StoredSaga(
        profile = profile(listOf(child)),
        events =
            photos.mapIndexed { index, ids ->
                event(ProgressEvent.Kind.Quest("q$index"), child.id, today).copy(photoIDs = ids)
            },
        outfit = Outfit(mapOf(Skill.PLAY to OutfitChoice.Hidden)),
        kept = KeptStanding(titleID = "t-rookie"),
    )

    private val StoredSaga.children get() = profile.children

    private fun SpyPhotoStore.texts() = stored.values.map { it.toByteArray().decodeToString() }

    // Exporting

    @Test
    fun `Given a saga and answered film offers, when exporting, then the file gets them with every stored photo`() =
        runTest {
            val photos = SpyPhotoStore()
            val first = photos.save("one".encodeToByteArray())
            val second = photos.save("two".encodeToByteArray())
            val stored = saga(lena, listOf(listOf(first, second)))
            val files = ScriptedCopyFiles()
            val sut =
                DefaultMakeSagaCopyUseCase(MemorySaga(stored), FakeSagaOffers(setOf("lena/birthday/1")), photos, files)

            val made = sut.execute(today) {}

            assertEquals(6, made.byteCount)
            assertEquals(SagaCopy(stored, setOf("lena/birthday/1"), today), files.written)
            assertEquals(listOf("one", "two"), files.photoBytes)
        }

    @Test
    fun `Given an entry whose photo file is gone, when exporting, then the entry goes without it`() =
        runTest {
            val photos = SpyPhotoStore()
            val kept = photos.save("kept".encodeToByteArray())
            val files = ScriptedCopyFiles()
            val sut =
                DefaultMakeSagaCopyUseCase(
                    MemorySaga(saga(lena, listOf(listOf("gone", kept)))),
                    FakeSagaOffers(),
                    photos,
                    files,
                )

            sut.execute(today) {}

            assertEquals(
                listOf(listOf(kept)),
                files.written
                    ?.saga
                    ?.events
                    ?.map { it.photoIDs },
            )
        }

    @Test
    fun `Given an entry with a damaged photo file, when exporting, then the entry goes without it, the rest written`() =
        runTest {
            val photos = SpyPhotoStore()
            val kept = photos.save("kept".encodeToByteArray())
            val broken = photos.save("broken".encodeToByteArray())
            photos.damage(broken)
            val files = ScriptedCopyFiles()
            val sut =
                DefaultMakeSagaCopyUseCase(
                    MemorySaga(saga(lena, listOf(listOf(broken, kept)))),
                    FakeSagaOffers(),
                    photos,
                    files,
                )

            sut.execute(today) {}

            assertEquals(
                listOf(listOf(kept)),
                files.written
                    ?.saga
                    ?.events
                    ?.map { it.photoIDs },
            )
            assertEquals(listOf("kept"), files.photoBytes)
        }

    @Test
    fun `Given no saga yet, when exporting, then there is nothing to export`() =
        runTest {
            val sut =
                DefaultMakeSagaCopyUseCase(MemorySaga(null), FakeSagaOffers(), SpyPhotoStore(), ScriptedCopyFiles())

            val thrown = assertThrows<SagaCopyException> { sut.execute(today) {} }

            assertEquals(SagaCopyError.NothingToCopy, thrown.error)
        }

    @Test
    fun `Given a disk that fills up while writing, when exporting, then it says there isn't enough space`() =
        runTest {
            val files = ScriptedCopyFiles(writeFails = SagaCopyException(SagaCopyError.NotEnoughSpace))
            val sut =
                DefaultMakeSagaCopyUseCase(
                    MemorySaga(saga(lena, emptyList())),
                    FakeSagaOffers(),
                    SpyPhotoStore(),
                    files,
                )

            val thrown = assertThrows<SagaCopyException> { sut.execute(today) {} }

            assertEquals(SagaCopyError.NotEnoughSpace, thrown.error)
        }

    @Test
    fun `Given two children with one id, when exporting, then no copy is written that couldn't come back`() =
        runTest {
            val files = ScriptedCopyFiles()
            val stored = saga(lena, emptyList())
            val broken = stored.copy(profile = stored.profile.copy(children = listOf(lena, lena)))
            val sut = DefaultMakeSagaCopyUseCase(MemorySaga(broken), FakeSagaOffers(), SpyPhotoStore(), files)

            val thrown = assertThrows<SagaCopyException> { sut.execute(today) {} }

            assertEquals(SagaCopyError.Failed, thrown.error)
            assertNull(files.written)
        }

    @Test
    fun `Given a store that can't be read or a write that fails, when exporting, then it failed, the cause kept`() =
        runTest {
            val unreadable =
                DefaultMakeSagaCopyUseCase(UnreadableSaga(), FakeSagaOffers(), SpyPhotoStore(), ScriptedCopyFiles())
            val writeFails = IOException("write failed")
            val failing =
                DefaultMakeSagaCopyUseCase(
                    MemorySaga(saga(lena, emptyList())),
                    FakeSagaOffers(),
                    SpyPhotoStore(),
                    ScriptedCopyFiles(writeFails = writeFails),
                )

            val unread = assertThrows<SagaCopyException> { unreadable.execute(today) {} }
            val unwritten = assertThrows<SagaCopyException> { failing.execute(today) {} }

            assertEquals(SagaCopyError.Failed, unread.error)
            assertTrue(unread.cause is UnreadableSaga.Failure)
            assertEquals(SagaCopyError.Failed, unwritten.error)
            assertSame(writeFails, unwritten.cause)
        }

    @Test
    fun `Given an export being cancelled, when it stops, then it says cancelled, never failed`() =
        runTest {
            val files = ScriptedCopyFiles(writeFails = CancellationException("stopped"))
            val sut =
                DefaultMakeSagaCopyUseCase(
                    MemorySaga(saga(lena, emptyList())),
                    FakeSagaOffers(),
                    SpyPhotoStore(),
                    files,
                )

            assertThrows<CancellationException> { sut.execute(today) {} }
        }

    @Test
    fun `Given copies made, when they are discarded, then the files are told to delete them`() =
        runTest {
            val files = ScriptedCopyFiles()

            DefaultMakeSagaCopyUseCase(MemorySaga(null), FakeSagaOffers(), SpyPhotoStore(), files).discardCopies()

            assertEquals(1, files.discards)
        }

    // Saving (Kotlin only: iOS's ShareLink saves, ADR-0109 §8)

    @Test
    fun `Given a made copy, when saving it to the picked document, then the file saves it there`() =
        runTest {
            val files = ScriptedCopyFiles()
            val made = MadeSagaCopy(File("/cache/copy.dadsaga-android"), 6)

            DefaultMakeSagaCopyUseCase(MemorySaga(null), FakeSagaOffers(), SpyPhotoStore(), files).save(made, picked) {}

            assertEquals(listOf(made to picked), files.saved)
        }

    @Test
    fun `Given the document fails to write, when saving, then it is Failed, and a full disk stays NotEnoughSpace`() =
        runTest {
            val made = MadeSagaCopy(File("/cache/copy.dadsaga-android"), 6)

            val failed =
                assertThrows<SagaCopyException> {
                    DefaultMakeSagaCopyUseCase(
                        MemorySaga(null),
                        FakeSagaOffers(),
                        SpyPhotoStore(),
                        ScriptedCopyFiles(saveFails = IOException("broken pipe")),
                    ).save(made, picked) {}
                }
            val full =
                assertThrows<SagaCopyException> {
                    DefaultMakeSagaCopyUseCase(
                        MemorySaga(null),
                        FakeSagaOffers(),
                        SpyPhotoStore(),
                        ScriptedCopyFiles(saveFails = SagaCopyException(SagaCopyError.NotEnoughSpace)),
                    ).save(made, picked) {}
                }

            assertEquals(SagaCopyError.Failed, failed.error)
            assertEquals(SagaCopyError.NotEnoughSpace, full.error)
        }

    // Importing

    private class Restore(
        val sut: DefaultRestoreSagaUseCase,
        val store: MemorySaga,
        val photos: SpyPhotoStore,
        val offers: FakeSagaOffers,
        val scheduler: FakeNotificationScheduler,
        val schedule: CountingSchedule,
    )

    /** Counts the reschedules a restore asks for. */
    private class CountingSchedule : ScheduleWeeklyRemindersUseCase {
        var runs = 0
            private set

        override suspend fun execute(date: Instant) {
            runs += 1
        }
    }

    /** A phone with Λένα's saga and one photo, about to import a copy of Νίκος's with two photos. */
    private suspend fun restore(
        files: ScriptedCopyFiles,
        replaceFails: Boolean = false,
    ): Restore {
        val photos = SpyPhotoStore()
        val old = photos.save("old".encodeToByteArray())
        val store = MemorySaga(saga(lena, listOf(listOf(old))), replaceFails)
        val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)
        scheduler.deliver(
            PendingReminder(
                time = LocalDateTime.of(2026, 12, 1, 9, 0),
                due = Instant.parse("2026-12-01T07:00:00Z"),
                title = "Λένα",
                body = "",
                link = AppLink.Quest("q1", lena.id),
            ),
        )
        val schedule = CountingSchedule()
        val offers = FakeSagaOffers(setOf("lena/birthday/1"))
        val sut =
            DefaultRestoreSagaUseCase(
                store,
                store,
                photos,
                offers,
                files,
                DefaultRenewWeeklyRemindersUseCase(schedule, scheduler),
            )
        return Restore(sut, store, photos, offers, scheduler, schedule)
    }

    private val nikosCopy get() = SagaCopy(saga(nikos, listOf(listOf("p1", "p2"))), setOf("nikos/world/w1"), today)

    private fun nikosFile(
        failsAt: Int? = null,
        failure: Exception = SagaCopyException(SagaCopyError.Damaged),
    ) = ScriptedCopyFiles(copy = nikosCopy, photos = listOf("a", "b"), failsAt = failsAt, failure = failure)

    @Test
    fun `Given a copy, when opening it, then its photos are stored and it waits, showing whose it is`() =
        runTest {
            val restore = restore(nikosFile())

            val opened = restore.sut.open(picked) {}

            assertEquals(listOf("Νίκος"), opened.childNames)
            assertEquals(today, opened.madeAt)
            assertEquals(3, restore.photos.stored.size)
            assertEquals(listOf(lena), restore.store.saga?.children)
        }

    @Test
    fun `Given an opened copy, when the dad confirms, then it replaces the saga, photos, film answers and notes`() =
        runTest {
            val restore = restore(nikosFile())
            val opened = restore.sut.open(picked) {}

            restore.sut.restore(opened, today)

            val restored = checkNotNull(restore.store.saga)
            assertEquals(listOf(nikos), restored.children)
            assertEquals(restored.photoIDs.toSet(), restore.photos.stored.keys)
            assertEquals(listOf("a", "b"), restored.photoIDs.map { restore.photos.storedData(it).decodeToString() })
            assertEquals(setOf("nikos/world/w1"), restore.offers.answered)
            assertEquals(1, restore.schedule.runs)
            assertTrue(restore.scheduler.delivered.isEmpty())
        }

    @Test
    fun `Given a file that fails half way, when opening it, then every photo it stored is gone, the saga untouched`() =
        runTest {
            val restore = restore(nikosFile(failsAt = 1, failure = SagaCopyException(SagaCopyError.Incomplete)))

            val thrown = assertThrows<SagaCopyException> { restore.sut.open(picked) {} }

            assertEquals(SagaCopyError.Incomplete, thrown.error)
            assertEquals(listOf("old"), restore.photos.texts())
            assertEquals(0, restore.store.replaceCount)
            assertEquals(setOf("lena/birthday/1"), restore.offers.answered)
        }

    @Test
    fun `Given an iPhone's copy, when opening it, then it is refused as one and no photo is stored`() =
        runTest {
            val restore = restore(nikosFile(failsAt = 0, failure = SagaCopyException(SagaCopyError.MadeOnIPhone)))

            val thrown = assertThrows<SagaCopyException> { restore.sut.open(picked) {} }

            assertEquals(SagaCopyError.MadeOnIPhone, thrown.error)
            assertEquals(listOf("old"), restore.photos.texts())
            assertEquals(listOf(lena), restore.store.saga?.children)
        }

    @Test
    fun `Given a failure the file doesn't name, when opening it, then it failed and no photo is kept`() =
        runTest {
            val restore = restore(nikosFile(failsAt = 1, failure = IllegalStateException("odd")))

            val thrown = assertThrows<SagaCopyException> { restore.sut.open(picked) {} }

            assertEquals(SagaCopyError.Failed, thrown.error)
            assertEquals(listOf("old"), restore.photos.texts())
        }

    @Test
    fun `Given an import being cancelled, when opening, then it stops, says cancelled and keeps no photo`() =
        runTest {
            val restore = restore(nikosFile(failsAt = 1, failure = CancellationException("stopped")))

            assertThrows<CancellationException> { restore.sut.open(picked) {} }

            assertEquals(listOf("old"), restore.photos.texts())
        }

    @Test
    fun `Given a replace that fails, when the dad confirms, then the old saga, photos, offers and notes stay`() =
        runTest {
            val restore = restore(nikosFile(), replaceFails = true)
            val opened = restore.sut.open(picked) {}
            val before = restore.store.saga

            val thrown = assertThrows<SagaCopyException> { restore.sut.restore(opened, today) }

            assertEquals(SagaCopyError.Failed, thrown.error)
            assertEquals(before, restore.store.saga)
            assertEquals(listOf("old"), restore.photos.texts())
            assertEquals(setOf("lena/birthday/1"), restore.offers.answered)
            assertEquals(0, restore.schedule.runs)
            assertEquals(1, restore.scheduler.delivered.size)
        }

    @Test
    fun `Given a restored copy, when it is discarded afterwards, then the saga keeps its photos`() =
        runTest {
            val restore = restore(nikosFile())
            val opened = restore.sut.open(picked) {}
            restore.sut.restore(opened, today)

            restore.sut.discard(opened)

            assertEquals(checkNotNull(restore.store.saga).photoIDs.toSet(), restore.photos.stored.keys)
        }

    @Test
    fun `Given a discarded copy, when the dad confirms it anyway, then it is refused and the saga stays`() =
        runTest {
            val restore = restore(nikosFile())
            val opened = restore.sut.open(picked) {}
            restore.sut.discard(opened)

            val thrown = assertThrows<SagaCopyException> { restore.sut.restore(opened, today) }

            assertEquals(SagaCopyError.Failed, thrown.error)
            assertEquals(listOf(lena), restore.store.saga?.children)
            assertEquals(listOf("old"), restore.photos.texts())
        }

    @Test
    fun `Given an opened copy, when the dad says no, then its photos go and nothing else changes`() =
        runTest {
            val restore = restore(nikosFile())
            val opened = restore.sut.open(picked) {}

            restore.sut.discard(opened)

            assertEquals(listOf("old"), restore.photos.texts())
            assertEquals(listOf(lena), restore.store.saga?.children)
        }

    @Test
    fun `Given entries that can't be read, when a copy is discarded, then no photo is deleted`() =
        runTest {
            val photos = SpyPhotoStore()
            val sut =
                DefaultRestoreSagaUseCase(
                    MemorySaga(null),
                    UnreadableProgress(),
                    photos,
                    FakeSagaOffers(),
                    nikosFile(),
                    NoReminders(),
                )
            val opened = sut.open(picked) {}

            sut.discard(opened)

            assertEquals(2, photos.stored.size)
        }

    // Cancelling, which Kotlin adds: a cancel never leaves a photo named by nothing, nor a restore half done.

    @Test
    fun `Given a cancel while a photo is being stored, when opening, then that photo is deleted with the rest`() =
        runTest {
            val photos = SpyPhotoStore()
            val gate = CompletableDeferred<Unit>()
            val store = AdoptsThenWaits(YieldingPhotos(photos), gate)
            val sut =
                DefaultRestoreSagaUseCase(
                    MemorySaga(null),
                    MemorySaga(null),
                    store,
                    FakeSagaOffers(),
                    nikosFile(),
                    NoReminders(),
                )
            val opening = launch { sut.open(picked) {} }
            runCurrent()
            assertEquals(1, photos.stored.size)

            opening.cancel()
            gate.complete(Unit)

            opening.join()

            assertTrue(opening.isCancelled)
            assertEquals(emptyMap<String, List<Byte>>(), photos.stored)
        }

    @Test
    fun `Given a cancel before the replace, when confirming, then the saga stays and the copy's photos go`() =
        runTest {
            val photos = SpyPhotoStore()
            val old = photos.save("old".encodeToByteArray())
            val store = MemorySaga(saga(lena, listOf(listOf(old))))
            val gate = CompletableDeferred<Unit>()
            val sut =
                DefaultRestoreSagaUseCase(
                    store,
                    ReferencesAfter(store, gate),
                    photos,
                    FakeSagaOffers(),
                    nikosFile(),
                    NoReminders(),
                )
            val opened = sut.open(picked) {}
            val confirming = launch { sut.restore(opened, today) }
            runCurrent()

            confirming.cancel()
            gate.complete(Unit)
            confirming.join()

            assertEquals(0, store.replaceCount)
            assertEquals(listOf(lena), store.saga?.children)
            assertEquals(listOf("old"), photos.texts())
        }

    @Test
    fun `Given a cancel once the replace has committed, when confirming, then old photos and film answers still go`() =
        runTest {
            val photos = SpyPhotoStore()
            val old = photos.save("old".encodeToByteArray())
            val store = MemorySaga(saga(lena, listOf(listOf(old))))
            val gate = CompletableDeferred<Unit>()
            val offers = FakeSagaOffers(setOf("lena/birthday/1"))
            val sut =
                DefaultRestoreSagaUseCase(
                    ReplacesThenWaits(store, gate),
                    store,
                    photos,
                    offers,
                    nikosFile(),
                    NoReminders(),
                )
            val opened = sut.open(picked) {}
            val confirming = launch { sut.restore(opened, today) }
            runCurrent()

            confirming.cancel()
            gate.complete(Unit)
            confirming.join()

            assertEquals(listOf(nikos), store.saga?.children)
            assertEquals(opened.adoptedPhotoIDs.toSet(), photos.stored.keys)
            assertEquals(setOf("nikos/world/w1"), offers.answered)
        }

    @Test
    fun `Given a restore about to commit, when the copy is discarded meanwhile, then the saga keeps its photos`() =
        runTest {
            val photos = SpyPhotoStore()
            val old = photos.save("old".encodeToByteArray())
            val store = MemorySaga(saga(lena, listOf(listOf(old))))
            val gate = CompletableDeferred<Unit>()
            val sut =
                DefaultRestoreSagaUseCase(
                    WaitsThenReplaces(store, gate),
                    store,
                    photos,
                    FakeSagaOffers(),
                    nikosFile(),
                    NoReminders(),
                )
            val opened = sut.open(picked) {}
            val confirming = launch { sut.restore(opened, today) }
            runCurrent()
            val discarding = launch { sut.discard(opened) }
            runCurrent()

            gate.complete(Unit)
            confirming.join()
            discarding.join()

            assertEquals(listOf(nikos), store.saga?.children)
            assertEquals(checkNotNull(store.saga).photoIDs.toSet(), photos.stored.keys)
        }
}
