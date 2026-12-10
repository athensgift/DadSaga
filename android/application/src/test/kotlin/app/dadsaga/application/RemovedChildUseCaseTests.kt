package app.dadsaga.application

import app.dadsaga.domain.Child
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProfileValidationError
import app.dadsaga.domain.ProfileValidationException
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.uuidString
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant
import java.util.UUID

/** The Swift core's `RemovedChildUseCaseTests`: bringing back and deleting for good, through fakes (ADR-0065 §4). */
class RemovedChildUseCaseTests {
    private val now = Instant.ofEpochSecond(1_000_000)
    private val lena = Child(name = "Λένα", birthDay = null)
    private val iris = Child(name = "Ίρις", birthDay = null)
    private val photos = SpyPhotoStore()
    private val content = StubContentRepository(StandingUseCaseTests.catalog)

    private fun profiles(
        family: List<Child>,
        removed: List<Child>,
    ): SpyProfileRepository =
        SpyProfileRepository().apply {
            seed(PlayerProfile(testDad, family, "h1", removedChildren = removed))
        }

    private fun deleteForGood(
        profiles: ProfileRepository,
        progress: ProgressRepository,
        standing: StandingRepository,
        photoStore: PhotoStore = photos,
        offers: SagaOfferRepository = FakeSagaOffers(),
    ) = DefaultDeleteChildForGoodUseCase(content, profiles, progress, standing, offers, photoStore, NoReminders())

    @Test
    fun `Given film offers answered for two children, when one is deleted for good, then no answer names them`() =
        runTest {
            val repository = profiles(family = listOf(lena), removed = listOf(iris))
            val lenas = "${lena.id.uuidString}/birthday/1"
            val offers =
                FakeSagaOffers(setOf(lenas, "${iris.id.uuidString}/birthday/2", "${iris.id.uuidString}/world/w1"))

            deleteForGood(repository, SpyProgressRepository(), InMemoryStanding(), offers = offers)
                .execute(iris.id, now)

            assertEquals(setOf(lenas), offers.answered)
        }

    @Test
    fun `Given a removed child the store fails to delete, when deleting for good, then their film answers stay`() =
        runTest {
            val repository = profiles(family = listOf(lena), removed = listOf(iris))
            val answer = "${iris.id.uuidString}/birthday/1"
            val offers = FakeSagaOffers(setOf(answer))
            val sut =
                deleteForGood(CannotDelete(repository), SpyProgressRepository(), InMemoryStanding(), offers = offers)

            assertThrows<StubError> { sut.execute(iris.id, now) }

            assertEquals(setOf(answer), offers.answered)
        }

    @Test
    fun `Given a removed child, when bringing them back, then they are in the family and no longer removed`() =
        runTest {
            val repository = profiles(family = listOf(lena), removed = listOf(iris))

            DefaultBringBackChildUseCase(repository).execute(iris.id)

            val stored = checkNotNull(repository.fetchProfile())
            assertEquals(listOf(lena.id, iris.id), stored.children.map { it.id })
            assertTrue(stored.removedChildren.isEmpty())
        }

    /** The store refuses, in its own write (ADR-0068 §3); the use case passes its answer on. */
    @Test
    fun `Given four in the family, when bringing a removed child back, then the store's refusal is passed on`() =
        runTest {
            val four = (1..4).map { Child(name = "Παιδί $it", birthDay = null) }
            val repository = profiles(family = four, removed = listOf(iris))

            val thrown =
                assertThrows<ProfileValidationException> { DefaultBringBackChildUseCase(repository).execute(iris.id) }

            assertEquals(ProfileValidationError.TooManyChildren, thrown.error)
            assertEquals(0, repository.editCount)
        }

    @Test
    fun `Given a child in the family or an unknown id, when bringing back, then notRemoved, and noProfile with none`() =
        runTest {
            val repository = profiles(family = listOf(lena), removed = listOf(iris))
            val sut = DefaultBringBackChildUseCase(repository)

            assertEquals(ProfileEditError.NotRemoved, assertThrows<ProfileEditException> { sut.execute(lena.id) }.error)
            assertEquals(
                ProfileEditError.NotRemoved,
                assertThrows<ProfileEditException> { sut.execute(UUID.randomUUID()) }.error,
            )
            assertEquals(
                ProfileEditError.NoProfile,
                assertThrows<ProfileEditException> {
                    DefaultBringBackChildUseCase(SpyProfileRepository()).execute(iris.id)
                }.error,
            )
            assertEquals(0, repository.editCount)
        }

    @Test
    fun `Given the title came from a removed child's entries, when deleting for good, then the title is kept first`() =
        runTest {
            val repository = profiles(family = listOf(lena), removed = listOf(iris))
            val progress = SpyProgressRepository()
            progress.add(event(ProgressEvent.Kind.Quest("q1"), iris.id, now))
            val standing = InMemoryStanding()

            deleteForGood(repository, progress, standing).execute(iris.id, now)

            assertEquals("t1", standing.kept.titleID)
            val stored = checkNotNull(repository.fetchProfile())
            assertTrue(stored.removedChildren.isEmpty())
            assertEquals(listOf(lena), stored.children)
        }

    @Test
    fun `Given the title can't be kept, when deleting a removed child for good, then nothing is deleted`() =
        runTest {
            val repository = profiles(family = listOf(lena), removed = listOf(iris))
            val progress = SpyProgressRepository()
            progress.add(event(ProgressEvent.Kind.Quest("q1"), iris.id, now))
            val standing = InMemoryStanding()
            standing.failKeeping()

            assertThrows<StubError> { deleteForGood(repository, progress, standing).execute(iris.id, now) }

            assertEquals(listOf(iris), repository.fetchProfile()?.removedChildren)
            assertEquals(0, repository.editCount)
        }

    @Test
    fun `Given a removed child with photos, when deleting them for good, then every photo file is deleted`() =
        runTest {
            val repository = profiles(family = listOf(lena), removed = listOf(iris))
            val theirs = photos.save("a".toByteArray())
            val ours = photos.save("b".toByteArray())
            repository.photosOfRemoved = listOf(theirs)

            deleteForGood(repository, SpyProgressRepository(), InMemoryStanding()).execute(iris.id, now)

            assertEquals(listOf(ours), photos.stored.keys.sorted())
        }

    @Test
    fun `Given a child in the family, when deleting them for good, then notRemoved and nothing is kept or deleted`() =
        runTest {
            val repository = profiles(family = listOf(lena, iris), removed = emptyList())
            val progress = SpyProgressRepository()
            progress.add(event(ProgressEvent.Kind.Quest("q1"), iris.id, now))
            val standing = InMemoryStanding()

            val thrown =
                assertThrows<ProfileEditException> {
                    deleteForGood(
                        repository,
                        progress,
                        standing,
                    ).execute(iris.id, now)
                }

            assertEquals(ProfileEditError.NotRemoved, thrown.error)
            assertEquals(0, standing.writes)
            assertEquals(0, repository.editCount)
            assertEquals(1, progress.fetchEvents().size)
        }

    /**
     * Kotlin only: a deletion that has started finishes (ADR-0087 §4). A store that kept the title and is cancelled
     * on its way back must still see the child, their film answers and their photos deleted. Both stores yield before
     * they delete, as real ones suspend, so the store's deletion or the photo loop outside the block would see the
     * cancel.
     */
    @Test
    fun `Given a deletion for good cancelled as the title is kept, when the store ends, then all of them goes`() =
        runTest {
            val repository = profiles(family = listOf(lena), removed = listOf(iris))
            val progress = SpyProgressRepository()
            progress.add(event(ProgressEvent.Kind.Quest("q1"), iris.id, now))
            repository.photosOfRemoved = listOf(photos.save(bytes(1)))
            val standing = InMemoryStanding()
            val offers = FakeSagaOffers(setOf("${iris.id.uuidString}/birthday/1"))
            val gate = CompletableDeferred<Unit>()

            val job =
                launch {
                    deleteForGood(
                        YieldsBeforeDeleting(repository),
                        progress,
                        KeepsThenWaits(standing, gate),
                        YieldingPhotos(photos),
                        offers,
                    ).execute(iris.id, now)
                }
            runCurrent()
            job.cancel()
            gate.complete(Unit)
            job.join()

            assertTrue(checkNotNull(repository.fetchProfile()).removedChildren.isEmpty())
            assertEquals(emptySet<String>(), offers.answered)
            assertEquals(emptyMap<String, List<Byte>>(), photos.stored)
            assertEquals("t1", standing.kept.titleID)
        }

    /** A store whose deletion fails. */
    private class CannotDelete(
        private val base: SpyProfileRepository,
    ) : ProfileRepository by base {
        override suspend fun deleteForGood(childID: UUID): List<String> = throw StubError()
    }

    /** Suspends before deleting through [base], as a store on disk does. */
    private class YieldsBeforeDeleting(
        private val base: SpyProfileRepository,
    ) : ProfileRepository by base {
        override suspend fun deleteForGood(childID: UUID): List<String> {
            yield()
            return base.deleteForGood(childID)
        }
    }
}
