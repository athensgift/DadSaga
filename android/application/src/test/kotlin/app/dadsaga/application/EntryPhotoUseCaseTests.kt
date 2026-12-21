package app.dadsaga.application

import app.dadsaga.domain.ProgressEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.time.Instant
import java.util.UUID

/**
 * The Swift core's `EntryPhotoUseCaseTests`: several photos on one entry, the order, the limit, editing them, and that
 * no file is left behind or lost (ADR-0042 §1).
 */
class EntryPhotoUseCaseTests {
    private val today = Instant.ofEpochSecond(1_000_000)
    private val content = StubContentRepository(Stub.catalog)
    private val repository = SpyProgressRepository()
    private val child = UUID.randomUUID()

    private fun photoData(count: Int): List<ByteArray> = List(count) { bytes(it) }

    private suspend fun completeQuest(
        photos: List<ByteArray>,
        store: SpyPhotoStore,
        progress: ProgressRepository = repository,
    ): ProgressChange =
        DefaultCompleteQuestUseCase(content, progress, TheDad(), store)
            .execute("q1", child, today, JournalInput(photos = photos), today)

    private suspend fun questWithThreePhotos(store: SpyPhotoStore): ProgressEvent {
        completeQuest(photoData(3), store)
        return repository.fetchEvents().first()
    }

    private fun journal(
        store: PhotoStore,
        progress: ProgressRepository = repository,
    ) = DefaultUpdateJournalUseCase(content, TheDad(), progress, store)

    @Test
    fun `given three photos, when recording, then they are kept in the dad's order with the first as cover`() =
        runTest {
            val store = SpyPhotoStore()

            completeQuest(photoData(3), store)

            val event = repository.fetchEvents().first()
            assertEquals(3, event.photoIDs.size)
            assertEquals(photoData(3).map { it.toList() }, event.photoIDs.map { store.stored[it] })
            assertEquals(event.photoIDs.first(), event.coverPhotoID)
        }

    @Test
    fun `given one photo more than the limit, when recording, then it throws and nothing is written`() =
        runTest {
            val store = SpyPhotoStore()

            val thrown =
                assertThrows<ProgressException> { completeQuest(photoData(ProgressEvent.PHOTO_LIMIT + 1), store) }

            assertEquals(ProgressError.TooManyPhotos, thrown.error)
            assertEquals(0, store.saveCount)
            assertEquals(emptyList<ProgressEvent>(), repository.fetchEvents())
        }

    @Test
    fun `given the second photo can't be stored, when recording, then the first is removed and no event is stored`() =
        runTest {
            val store = SpyPhotoStore(failingOnSave = 2)

            assertThrows<SpyPhotoStore.Failure> { completeQuest(photoData(3), store) }

            assertEquals(2, store.saveCount)
            assertEquals(emptyMap<String, List<Byte>>(), store.stored)
            assertEquals(emptyList<ProgressEvent>(), repository.fetchEvents())
        }

    @Test
    fun `given the event can't be stored, when recording three photos, then every photo is removed`() =
        runTest {
            val store = SpyPhotoStore()

            assertThrows<FailingUpdates.Failure> { completeQuest(photoData(3), store, FailingUpdates(repository)) }

            assertEquals(3, store.saveCount)
            assertEquals(emptyMap<String, List<Byte>>(), store.stored)
        }

    @Test
    fun `given another save of the same boss landed first, when defeating it with photos, then no photo is kept`() =
        runTest {
            val store = SpyPhotoStore()

            val change =
                DefaultDefeatBossUseCase(content, LosesRace(), TheDad(), store)
                    .execute("b1", child, today, JournalInput(photos = photoData(2)), today)

            assertNull(change.eventID)
            assertEquals(2, store.saveCount)
            assertEquals(emptyMap<String, List<Byte>>(), store.stored)
        }

    @Test
    fun `given an entry with three photos, when deleting it, then every photo is removed`() =
        runTest {
            val store = SpyPhotoStore()
            completeQuest(photoData(3), store)
            val event = repository.fetchEvents().first()

            DefaultDeleteEventUseCase(content, TheDad(), repository, InMemoryStanding(), store).execute(event.id)

            assertEquals(emptyMap<String, List<Byte>>(), store.stored)
        }

    @Test
    fun `given three photos, when one is added, one removed and the last made cover, then those are kept`() =
        runTest {
            val store = SpyPhotoStore()
            val event = questWithThreePhotos(store)
            val (first, removed, last) = event.photoIDs

            journal(store).execute(
                event.id,
                event.date,
                null,
                listOf(EntryPhoto.Kept(last), EntryPhoto.Added(bytes(9)), EntryPhoto.Kept(first)),
                today,
            )

            val updated = repository.fetchEvents().first()
            assertEquals(3, updated.photoIDs.size)
            assertEquals(last, updated.coverPhotoID)
            assertEquals(first, updated.photoIDs.last())
            assertFalse(removed in updated.photoIDs)
            assertEquals(updated.photoIDs.toSet(), store.stored.keys)
            assertEquals(listOf<Byte>(9), store.stored[updated.photoIDs[1]])
        }

    @Test
    fun `given the event can't be saved, when editing photos, then the old ones stay and the new one is removed`() =
        runTest {
            val store = SpyPhotoStore()
            val event = questWithThreePhotos(store)

            assertThrows<FailingUpdates.Failure> {
                journal(store, FailingUpdates(repository))
                    .execute(
                        event.id,
                        event.date,
                        null,
                        listOf(EntryPhoto.Added(bytes(9)), EntryPhoto.Kept(event.photoIDs[0])),
                        today,
                    )
            }

            assertEquals(event.photoIDs.toSet(), store.stored.keys)
            assertEquals(event.photoIDs, repository.fetchEvents().first().photoIDs)
        }

    @Test
    fun `given a kept id the entry lacks, or a photo over the limit, when editing, then it throws, writing nothing`() =
        runTest {
            val store = SpyPhotoStore()
            val event = questWithThreePhotos(store)
            val sut = journal(store)
            val other = store.save(bytes(7))

            val unknown =
                assertThrows<ProgressException> {
                    sut.execute(
                        event.id,
                        event.date,
                        null,
                        listOf(EntryPhoto.Added(bytes(9)), EntryPhoto.Kept(other)),
                        today,
                    )
                }
            val tooMany =
                assertThrows<ProgressException> {
                    sut.execute(event.id, event.date, null, photoData(11).map { EntryPhoto.Added(it) }, today)
                }

            assertEquals(ProgressError.UnknownPhoto, unknown.error)
            assertEquals(ProgressError.TooManyPhotos, tooMany.error)
            assertEquals(4, store.saveCount)
            assertEquals(event, repository.fetchEvents().first())
        }

    @Test
    fun `given the same kept id twice, when editing, then it throws unknownPhoto and nothing is written`() =
        runTest {
            val store = SpyPhotoStore()
            val event = questWithThreePhotos(store)
            val cover = checkNotNull(event.coverPhotoID)

            val thrown =
                assertThrows<ProgressException> {
                    journal(store).execute(
                        event.id,
                        event.date,
                        null,
                        listOf(EntryPhoto.Kept(cover), EntryPhoto.Added(bytes(9)), EntryPhoto.Kept(cover)),
                        today,
                    )
                }

            assertEquals(ProgressError.UnknownPhoto, thrown.error)
            assertEquals(3, store.saveCount)
            assertEquals(event, repository.fetchEvents().first())
        }

    @Test
    fun `given the entry is deleted while it is edited, when saving new photos, then they are removed again`() =
        runTest {
            val store = SpyPhotoStore()
            val event = questWithThreePhotos(store)

            val thrown =
                assertThrows<ProgressException> {
                    journal(store, DeletedBeforeUpdate(repository))
                        .execute(event.id, event.date, null, listOf(EntryPhoto.Added(bytes(9))), today)
                }

            assertEquals(ProgressError.UnknownEvent, thrown.error)
            assertEquals(4, store.saveCount)
            assertEquals(event.photoIDs.toSet(), store.stored.keys)
        }

    /**
     * Kotlin only: a save that has started finishes (ADR-0087 §4). A store that committed the entry and is cancelled on
     * its way back must not see the entry's photos deleted, as Swift's cooperative cancellation never would.
     */
    @Test
    fun `given a recording cancelled while its entry is stored, when the store finishes, then entry and photo stay`() =
        runTest {
            val store = SpyPhotoStore()
            val gate = CompletableDeferred<Unit>()

            val job = launch { completeQuest(photoData(1), store, CommitsThenWaits(repository, gate)) }
            runCurrent()
            job.cancel()
            gate.complete(Unit)
            job.join()

            val events = repository.fetchEvents()
            assertEquals(1, events.size)
            assertEquals(events.first().photoIDs.toSet(), store.stored.keys)
            assertTrue(store.stored.isNotEmpty())
        }

    /** Kotlin only: the same for a boss, stored through `addUnlessRecorded` (ADR-0087 §4). */
    @Test
    fun `given a boss cancelled while its entry is stored, when the store finishes, then entry and photo stay`() =
        runTest {
            val store = SpyPhotoStore()
            val gate = CompletableDeferred<Unit>()
            val sut = DefaultDefeatBossUseCase(content, CommitsThenWaits(repository, gate), TheDad(), store)

            val job = launch { sut.execute("b1", child, today, JournalInput(photos = photoData(1)), today) }
            runCurrent()
            job.cancel()
            gate.complete(Unit)
            job.join()

            val events = repository.fetchEvents()
            assertEquals(1, events.size)
            assertEquals(events.first().photoIDs.toSet(), store.stored.keys)
            assertTrue(store.stored.isNotEmpty())
        }

    /**
     * Kotlin only: an edit that has started finishes (ADR-0087 §4). A store that saved the entry and is cancelled on
     * its way back must not see the new photo deleted, and the removed ones still go. Run over a photo store that
     * deletes at once, which a `finally` outside the block would use to delete the new photo, and over one that yields
     * before it deletes, as a real one suspends, which a deletion of the removed ones outside the block would see
     * cancelled.
     */
    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `given an edit cancelled while its entry is updated, when the store ends, then new photo stays, removed go`(
        yields: Boolean,
    ) = runTest {
        val store = SpyPhotoStore()
        val event = questWithThreePhotos(store)
        val gate = CompletableDeferred<Unit>()
        val sut = journal(if (yields) YieldingPhotos(store) else store, CommitsThenWaits(repository, gate))

        val job =
            launch {
                sut.execute(
                    event.id,
                    event.date,
                    null,
                    listOf(EntryPhoto.Kept(event.photoIDs[0]), EntryPhoto.Added(bytes(9))),
                    today,
                )
            }
        runCurrent()
        job.cancel()
        gate.complete(Unit)
        job.join()

        val updated = repository.fetchEvents().first()
        assertEquals(2, updated.photoIDs.size)
        assertEquals(updated.photoIDs.toSet(), store.stored.keys)
        assertEquals(listOf<Byte>(9), store.stored[updated.photoIDs[1]])
    }
}
