package app.dadsaga.application

import app.dadsaga.domain.Child
import app.dadsaga.domain.ProgressEvent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant
import java.util.UUID

/** The Swift core's `ProgressUseCaseTests`. */
class ProgressUseCaseTests {
    private val today = Instant.ofEpochSecond(1_000_000)
    private val content = StubContentRepository(Stub.catalog)
    private val child = UUID.randomUUID()
    private val photos = SpyPhotoStore()
    private val repository = SpyProgressRepository()

    private fun quest(
        progress: ProgressRepository = repository,
        profile: ProfileRepository = TheDad(),
        store: PhotoStore = photos,
    ) = DefaultCompleteQuestUseCase(content, progress, profile, store)

    private fun boss(
        progress: ProgressRepository = repository,
        profile: ProfileRepository = TheDad(),
    ) = DefaultDefeatBossUseCase(content, progress, profile, photos)

    @Test
    fun `given a note and a photo, when completing a quest, then both are on the event and are its last journal`() =
        runTest {
            val change =
                quest().execute(
                    "q1",
                    child,
                    today,
                    JournalInput(note = "  first bath!  ", photos = listOf(bytes(1))),
                    today,
                )

            val event = repository.fetchEvents().first()
            assertEquals("first bath!", event.note)
            assertEquals(1, event.photoIDs.size)
            assertEquals(1, photos.stored.size)
            assertEquals("first bath!", change.after.lastJournal(ProgressEvent.Kind.Quest("q1"), child)?.note)
            assertNull(change.after.lastJournal(ProgressEvent.Kind.Quest("q1"), UUID.randomUUID()))
        }

    @Test
    fun `given a quest with a photo, when updating its journal, then the note changes and the old photo is removed`() =
        runTest {
            quest().execute("q1", child, today, JournalInput(note = "a", photos = listOf(bytes(1))), today)
            val event = repository.fetchEvents().first()

            DefaultUpdateJournalUseCase(
                content,
                TheDad(),
                repository,
                photos,
            ).execute(event.id, event.date, "b", emptyList(), today)

            val updated = repository.fetchEvents().first()
            assertEquals("b", updated.note)
            assertEquals(emptyList<String>(), updated.photoIDs)
            assertEquals(event.date, updated.date)
            assertEquals(emptyMap<String, List<Byte>>(), photos.stored)
        }

    /**
     * Kotlin only: the note is trimmed as Foundation trims (contract/README.md, "Names"), never by `trim()`, which
     * keeps a zero width space and drops U+001F.
     */
    @Test
    fun `given notes of a zero width space and of 'a' then U+001F, when recorded, then the first is none`() =
        runTest {
            quest().execute("q1", child, today, JournalInput(note = "​"), today)
            quest().execute("q1", child, today, JournalInput(note = "a\u001F"), today)

            assertEquals(listOf(null, "a\u001F"), repository.fetchEvents().map { it.note })
        }

    @Test
    fun `given a known quest, when completing it, then an event is stored and its XP is gained`() =
        runTest {
            val change = quest().execute("q1", child, today, JournalInput.EMPTY, today)

            assertEquals(20, change.gainedXP)
            assertEquals(listOf(ProgressEvent.Kind.Quest("q1")), repository.fetchEvents().map { it.kind })
            assertEquals(listOf(child), repository.fetchEvents().map { it.childID })
        }

    @Test
    fun `given an unknown quest, when completing it, then it throws and nothing is stored`() =
        runTest {
            val thrown =
                assertThrows<ProgressException> { quest().execute("nope", child, today, JournalInput.EMPTY, today) }

            assertEquals(ProgressError.UnknownQuest("nope"), thrown.error)
            assertEquals(emptyList<ProgressEvent>(), repository.fetchEvents())
        }

    @Test
    fun `given an undefeated boss, when defeating it, then its XP is gained once and one event is stored`() =
        runTest {
            val change = boss().execute("b1", child, today, JournalInput.EMPTY, today)

            assertEquals(100, change.gainedXP)
            assertEquals(setOf("b1"), change.after.defeatedBossIDs(child))
            assertEquals(listOf(ProgressEvent.Kind.Boss("b1")), repository.fetchEvents().map { it.kind })
        }

    @Test
    fun `given a boss already defeated, when defeating it again with a photo, then nothing changes or is kept`() =
        runTest {
            val sut = boss()
            sut.execute("b1", child, today, JournalInput.EMPTY, today)

            val change = sut.execute("b1", child, today, JournalInput(photos = listOf(bytes(1))), today)

            assertEquals(0, change.gainedXP)
            assertNull(change.eventID)
            assertEquals(1, repository.fetchEvents().size)
            assertEquals(0, photos.saveCount)
        }

    @Test
    fun `given a boss defeated with one child, when defeating it with another, then it counts again`() =
        runTest {
            val sut = boss()
            sut.execute("b1", child, today, JournalInput.EMPTY, today)

            val change = sut.execute("b1", UUID.randomUUID(), today, JournalInput.EMPTY, today)

            assertEquals(100, change.gainedXP)
            assertEquals(2, repository.fetchEvents().size)
        }

    @Test
    fun `given a quest done once, when completing it again with the same child, then it is stored and counts again`() =
        runTest {
            val sut = quest()
            sut.execute("q1", child, today, JournalInput.EMPTY, today)

            val change = sut.execute("q1", child, today, JournalInput.EMPTY, today)

            assertEquals(20, change.gainedXP)
            assertEquals(2, repository.fetchEvents().size)
        }

    @Test
    fun `given a dad's profile, when he completes a quest and defeats a boss, then both entries are his`() =
        runTest {
            val dad = TheDad(profile(listOf(Child(name = "Λένα", birthDay = null)), id = UUID.randomUUID()))
            quest(profile = dad).execute("q1", child, today, JournalInput.EMPTY, today)
            boss(profile = dad).execute("b1", child, today, JournalInput.EMPTY, today)

            assertEquals(listOf(dad.profile.id, dad.profile.id), repository.fetchEvents().map { it.authorID })
        }

    @Test
    fun `given no profile, when recording a quest with a photo, then it throws noProfile and stores nothing`() =
        runTest {
            val store = SpyPhotoStore()
            val sut = quest(profile = SpyProfileRepository(), store = store)

            val thrown =
                assertThrows<ProgressException> {
                    sut.execute("q1", child, today, JournalInput(photos = listOf(bytes(1))), today)
                }

            assertEquals(ProgressError.NoProfile, thrown.error)
            assertEquals(emptyList<ProgressEvent>(), repository.fetchEvents())
            assertEquals(0, store.saveCount)
        }

    @Test
    fun `given another save of the boss landed first, when defeating it, then nothing is added and no photo kept`() =
        runTest {
            val change =
                boss(
                    progress = LosesRace(),
                ).execute("b1", child, today, JournalInput(photos = listOf(bytes(1))), today)

            assertNull(change.eventID)
            assertEquals(0, change.gainedXP)
            assertEquals(emptyMap<String, List<Byte>>(), photos.stored)
        }

    @Test
    fun `given storing fails, when recording a quest or a boss with a photo, then it throws and removes the photo`() =
        runTest {
            val failing = FailingUpdates(SpyProgressRepository())

            assertThrows<FailingUpdates.Failure> {
                quest(progress = failing).execute("q1", child, today, JournalInput(photos = listOf(bytes(1))), today)
            }
            assertThrows<FailingUpdates.Failure> {
                boss(progress = failing).execute("b1", child, today, JournalInput(photos = listOf(bytes(2))), today)
            }
            assertEquals(2, photos.saveCount)
            assertEquals(emptyMap<String, List<Byte>>(), photos.stored)
        }

    @Test
    fun `given an unknown boss, when defeating it, then it throws and nothing is stored`() =
        runTest {
            val thrown =
                assertThrows<ProgressException> { boss().execute("nope", child, today, JournalInput.EMPTY, today) }

            assertEquals(ProgressError.UnknownBoss("nope"), thrown.error)
            assertEquals(emptyList<ProgressEvent>(), repository.fetchEvents())
        }
}
