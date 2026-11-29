package app.dadsaga.application

import app.dadsaga.domain.ProgressEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant
import java.util.UUID

/**
 * The Swift core's `EntryPhotoUseCaseTests` (only the tests of 2.1a's use cases): several photos on one entry, the
 * order, the limit, and that no file is left behind or lost (ADR-0042 §1).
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
            .execute("q1", child, today, JournalInput(photos = photos))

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
                    .execute("b1", child, today, JournalInput(photos = photoData(2)))

            assertNull(change.eventID)
            assertEquals(2, store.saveCount)
            assertEquals(emptyMap<String, List<Byte>>(), store.stored)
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

            val job = launch { sut.execute("b1", child, today, JournalInput(photos = photoData(1))) }
            runCurrent()
            job.cancel()
            gate.complete(Unit)
            job.join()

            val events = repository.fetchEvents()
            assertEquals(1, events.size)
            assertEquals(events.first().photoIDs.toSet(), store.stored.keys)
            assertTrue(store.stored.isNotEmpty())
        }

    /** Stores through [base], then waits at [gate]: a store that has committed and is on its way back. */
    private class CommitsThenWaits(
        private val base: ProgressRepository,
        private val gate: CompletableDeferred<Unit>,
    ) : ProgressRepository {
        override suspend fun fetchEvents(): List<ProgressEvent> = base.fetchEvents()

        override suspend fun add(event: ProgressEvent) {
            base.add(event)
            gate.await()
        }

        override suspend fun addUnlessRecorded(event: ProgressEvent): Boolean {
            val added = base.addUnlessRecorded(event)
            gate.await()
            return added
        }
    }
}
