package app.dadsaga.application

import app.dadsaga.domain.StoredSaga
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant

/**
 * The Swift core's `WeeklyReminderUseCaseTests`: so far only its start-over tests, without the reminder's lines, which
 * come with 3.1a; the film answers' with 4.1b.
 */
class WeeklyReminderUseCaseTests {
    private val today = Instant.ofEpochSecond(1_000_000)

    private fun startOver(
        wholeSaga: WholeSagaRepository,
        photos: PhotoStore,
    ) = DefaultStartOverUseCase(wholeSaga, photos)

    /** Swift's `startOverErasesEverything`; its reminder's lines, and its name, come with 3.1a. */
    @Test
    fun `given photos, when starting over, then the store is erased once and every photo is gone`() =
        runTest {
            val photos = SpyPhotoStore()
            photos.save(bytes(1))
            val wholeSaga = SpyWholeSaga()

            startOver(wholeSaga, photos).execute(today)

            assertEquals(1, wholeSaga.callCount)
            assertEquals(emptyMap<String, List<Byte>>(), photos.stored)
        }

    /** Swift's `failedEraseKeepsTheRest`; its reminder's lines, and its name, come with 3.1a. */
    @Test
    fun `given the store cannot be erased, when starting over, then it throws and the photos stay`() =
        runTest {
            val photos = SpyPhotoStore()
            photos.save(bytes(1))

            assertThrows<SpyWholeSaga.Failure> { startOver(SpyWholeSaga(fails = true), photos).execute(today) }

            assertEquals(1, photos.stored.size)
        }

    /**
     * Kotlin only: a start over that has started finishes (ADR-0087 §4). A store that erased the saga and is cancelled
     * on its way back must still see the photos go. The photo store yields before it deletes, as a real one suspends,
     * so a deletion outside the block would see the cancel.
     */
    @Test
    fun `given start over cancelled while the store is erased, when the store finishes, then the photos go too`() =
        runTest {
            val photos = SpyPhotoStore()
            photos.save(bytes(1))
            val wholeSaga = SpyWholeSaga()
            val gate = CompletableDeferred<Unit>()

            val job = launch { startOver(ErasesThenWaits(wholeSaga, gate), YieldingPhotos(photos)).execute(today) }
            runCurrent()
            job.cancel()
            gate.complete(Unit)
            job.join()

            assertEquals(1, wholeSaga.callCount)
            assertEquals(emptyMap<String, List<Byte>>(), photos.stored)
        }

    /** Erases through [base], then waits at [gate]: a store that has committed and is on its way back. */
    private class ErasesThenWaits(
        private val base: SpyWholeSaga,
        private val gate: CompletableDeferred<Unit>,
    ) : WholeSagaRepository {
        override suspend fun readAll(): StoredSaga? = base.readAll()

        override suspend fun eraseAll() {
            base.eraseAll()
            gate.await()
        }

        override suspend fun replaceAll(saga: StoredSaga): Unit = error("Not expected")
    }
}
