package app.dadsaga.application

import app.dadsaga.domain.Child
import app.dadsaga.domain.ProgressEvent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Duration
import java.time.Instant
import java.util.UUID

/**
 * The Swift core's `SweepOrphanPhotosUseCaseTests`: the launch sweep of photos no entry points to (ADR-0048 §6). A
 * wrongly deleted photo is lost for good, so every doubt keeps the file: an unreadable saga, no saga at all, a recent
 * file, a file without a date.
 */
class SweepOrphanPhotosUseCaseTests {
    private val now = Instant.ofEpochSecond(2_000_000_000)
    private val child = UUID.randomUUID()
    private val twoDaysAgo = now - Duration.ofDays(2)

    private fun sweep(
        profiles: ProfileRepository,
        progress: ProgressRepository,
        photos: DatedPhotoStore,
    ) = DefaultSweepOrphanPhotosUseCase(profiles, progress, photos)

    private fun profiles(children: List<UUID>): SpyProfileRepository {
        val profiles = SpyProfileRepository()
        profiles.seed(profile(children.map { Child(id = it, name = "Kid", birthDay = day(2024, 1, 1)) }))
        return profiles
    }

    @Test
    fun `given a saga whose entries can't be read, when sweeping, then no photo is deleted`() =
        runTest {
            val photos = DatedPhotoStore(mapOf("old" to twoDaysAgo))

            assertThrows<UnreadableProgress.Failure> {
                sweep(profiles(listOf(child)), UnreadableProgress(), photos).execute(now)
            }

            assertEquals(listOf("old"), photos.ids)
        }

    @Test
    fun `given a saga whose profile can't be read, when sweeping, then no photo is deleted`() =
        runTest {
            val photos = DatedPhotoStore(mapOf("old" to twoDaysAgo))

            assertThrows<UnreadableProfiles.Failure> {
                sweep(UnreadableProfiles(), SpyProgressRepository(), photos).execute(now)
            }

            assertEquals(listOf("old"), photos.ids)
        }

    @Test
    fun `given no saga yet, when sweeping, then no photo is deleted`() =
        runTest {
            val photos = DatedPhotoStore(mapOf("old" to twoDaysAgo))

            val deleted = sweep(SpyProfileRepository(), SpyProgressRepository(), photos).execute(now)

            assertEquals(0, deleted)
            assertEquals(listOf("old"), photos.ids)
        }

    @Test
    fun `given a photo written a minute ago that no entry points to yet, when sweeping, then it is kept`() =
        runTest {
            val photos =
                DatedPhotoStore(mapOf("new" to now.minusSeconds(60), "almost" to now.minusSeconds(86_399)))

            val deleted = sweep(profiles(listOf(child)), SpyProgressRepository(), photos).execute(now)

            assertEquals(0, deleted)
            assertEquals(listOf("almost", "new"), photos.ids)
        }

    @Test
    fun `given a photo without a date or dated in the future, when sweeping, then it is kept`() =
        runTest {
            val photos = DatedPhotoStore(mapOf("undated" to null, "future" to now + Duration.ofDays(30)))

            val deleted = sweep(profiles(listOf(child)), SpyProgressRepository(), photos).execute(now)

            assertEquals(0, deleted)
            assertEquals(listOf("future", "undated"), photos.ids)
        }

    @Test
    fun `given old photos of children, a removed one, unknown content and an orphan, when sweeping, then it goes`() =
        runTest {
            val second = UUID.randomUUID()
            val removed = UUID.randomUUID()
            val progress = SpyProgressRepository()
            progress.add(old(ProgressEvent.Kind.Quest("q1"), child, "a", "b"))
            progress.add(old(ProgressEvent.Kind.First("f1"), second, "c"))
            progress.add(old(ProgressEvent.Kind.Quest("q1"), removed, "d"))
            progress.add(old(ProgressEvent.Kind.Boss("gone"), child, "e"))
            val names = listOf("a", "b", "c", "d", "e", "orphan")
            val photos = DatedPhotoStore(names.associateWith { twoDaysAgo })

            val deleted = sweep(profiles(listOf(child, second)), progress, photos).execute(now)

            assertEquals(1, deleted)
            assertEquals(listOf("a", "b", "c", "d", "e"), photos.ids)
        }

    /** Kotlin only: Swift's `savedAt <= cutoff`, which a file a second short of a day alone doesn't pin. */
    @Test
    fun `given an orphan exactly a day old and one a second younger, when sweeping, then only the first is deleted`() =
        runTest {
            val day = DefaultSweepOrphanPhotosUseCase.DEFAULT_MINIMUM_AGE
            val photos = DatedPhotoStore(mapOf("day" to now - day, "younger" to now - day + Duration.ofSeconds(1)))

            val deleted = sweep(profiles(listOf(child)), SpyProgressRepository(), photos).execute(now)

            assertEquals(1, deleted)
            assertEquals(listOf("younger"), photos.ids)
        }

    private fun old(
        kind: ProgressEvent.Kind,
        childID: UUID,
        vararg photoIDs: String,
    ): ProgressEvent = event(kind, childID, twoDaysAgo).copy(photoIDs = photoIDs.toList())
}
