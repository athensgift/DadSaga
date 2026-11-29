package app.dadsaga.application

import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DadStanding
import app.dadsaga.domain.DadTitle
import app.dadsaga.domain.GearItem
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Skill
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.time.Instant
import java.util.UUID

/**
 * The Swift core's `StandingUseCaseTests`: what the store keeps so a deletion never lowers the title (ADR-0055 §3),
 * and gear only with titles (ADR-0060 §3).
 */
class StandingUseCaseTests {
    private val today = Instant.ofEpochSecond(1_000_000)
    private val child = UUID.randomUUID()
    private val photos = SpyPhotoStore()
    private val content = StubContentRepository(catalog)

    private fun quest(progress: ProgressRepository) = DefaultCompleteQuestUseCase(content, progress, TheDad(), photos)

    private suspend fun record(
        progress: ProgressRepository,
        journal: JournalInput = JournalInput.EMPTY,
    ): ProgressChange = quest(progress).execute("q1", child, today, journal)

    private fun delete(
        progress: ProgressRepository,
        standing: StandingRepository,
    ) = DefaultDeleteEventUseCase(content, TheDad(), progress, standing, photos)

    /** Undo, as home does it: of the entry the recording returned. */
    private suspend fun undo(
        change: ProgressChange,
        progress: ProgressRepository,
        standing: StandingRepository,
    ): DadTitle? =
        DefaultUndoRecordUseCase(content, TheDad(), progress, standing, photos).execute(checkNotNull(change.eventID))

    private suspend fun standing(
        progress: ProgressRepository,
        standing: InMemoryStanding,
    ): DadStanding = DadStanding.of(testDadsProgress(progress.fetchEvents(), catalog), catalog, standing.kept)

    @Test
    fun `given care XP growing with every quest, when reading the hero, then he has only what his title brings`() =
        runTest {
            val progress = SpyProgressRepository()
            val standing = InMemoryStanding()

            repeat(3) { record(progress) }

            assertEquals(listOf("g-mug"), standing(progress, standing).gear.map { it.id })
        }

    @Test
    fun `given a higher title kept between a deletion's read and its write, when deleting, then the higher stays`() =
        runTest {
            val progress = SpyProgressRepository()
            val standing = InMemoryStanding()
            val change = record(progress)
            standing.keepAfterNextRead("t2")

            delete(progress, standing).execute(checkNotNull(change.eventID))

            assertEquals("t2", standing.kept.titleID)
            assertEquals(emptyList<ProgressEvent>(), progress.fetchEvents())
        }

    @Test
    fun `given a quest that brought a title, when it is undone, then the title, its gear and its card go with it`() =
        runTest {
            val progress = SpyProgressRepository()
            val standing = InMemoryStanding()
            val change = record(progress)
            assertEquals("t1", standing(progress, standing).title?.id)

            undo(change, progress, standing)
            val stand = standing(progress, standing)

            assertEquals(emptyList<ProgressEvent>(), progress.fetchEvents())
            assertEquals("t0", stand.title?.id)
            assertEquals(emptyList<GearItem>(), stand.gear)
            assertNull(stand.news)
        }

    @Test
    fun `given a title whose card was closed, when the quest is undone and done again, then its card comes again`() =
        runTest {
            val progress = SpyProgressRepository()
            val standing = InMemoryStanding()
            val change = record(progress)
            standing.markSeen("t1")

            undo(change, progress, standing)
            assertEquals("t0", standing.kept.seenTitleID)
            record(progress)

            assertEquals("t1", standing(progress, standing).news?.title?.id)
        }

    @Test
    fun `given two quests, the first bringing a title, when the second is undone, then the first's title stays`() =
        runTest {
            val progress = SpyProgressRepository()
            val standing = InMemoryStanding()
            val first = record(progress)
            val second = record(progress)

            val held = undo(second, progress, standing)

            assertEquals(1, progress.fetchEvents().size)
            assertEquals("t1", standing(progress, standing).title?.id)
            // The Undo says what he still holds, so home knows which closed cards may come again.
            assertEquals("t1", held?.id)
            assertEquals("t0", undo(first, progress, standing)?.id)
        }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `given two entries just recorded, the first bringing a title, when both are undone, then nothing is left`(
        lastFirst: Boolean,
    ) = runTest {
        val progress = SpyProgressRepository()
        val standing = InMemoryStanding()
        val first = record(progress)
        val second = record(progress)
        standing.markSeen("t1")

        for (change in if (lastFirst) listOf(second, first) else listOf(first, second)) {
            undo(change, progress, standing)
        }
        val stand = standing(progress, standing)

        assertEquals(emptyList<ProgressEvent>(), progress.fetchEvents())
        assertEquals("t0", stand.title?.id)
        assertEquals(emptyList<GearItem>(), stand.gear)
        assertEquals(KeptStanding(seenTitleID = "t0"), standing.kept)
    }

    @Test
    fun `given a later card deleted since, when the earlier one is undone, then the title the deletion kept stays`() =
        runTest {
            val progress = SpyProgressRepository()
            val standing = InMemoryStanding()
            val first = record(progress)
            val later = record(progress)

            delete(progress, standing).execute(checkNotNull(later.eventID))
            undo(first, progress, standing)

            // "Your title and what you got stay", the deletion said. Home ends the bar's Undo when the dad leaves for
            // the timeline or deletes a moment, so the two don't meet on screen; if they ever did, the title stays.
            assertEquals(emptyList<ProgressEvent>(), progress.fetchEvents())
            assertEquals("t1", standing(progress, standing).title?.id)
        }

    @Test
    fun `given a quest that brought a title, when it is deleted from the timeline later, then the title stays`() =
        runTest {
            val progress = SpyProgressRepository()
            val standing = InMemoryStanding()
            val change = record(progress)

            delete(progress, standing).execute(checkNotNull(change.eventID))
            val stand = standing(progress, standing)

            assertEquals(emptyList<ProgressEvent>(), progress.fetchEvents())
            assertEquals("t1", stand.title?.id)
            assertEquals(listOf("g-mug"), stand.gear.map { it.id })
        }

    @Test
    fun `given a title's card closed after a later quest, when that quest is undone, then the card stays closed`() =
        runTest {
            val progress = SpyProgressRepository()
            val standing = InMemoryStanding()
            record(progress)
            val later = record(progress)
            standing.markSeen("t1")

            undo(later, progress, standing)

            assertEquals("t1", standing.kept.seenTitleID)
            assertNull(standing(progress, standing).news)
        }

    @Test
    fun `given an entry that isn't there, when undoing it, then it throws before the kept record is touched`() =
        runTest {
            val standing = InMemoryStanding()
            val sut = DefaultUndoRecordUseCase(content, TheDad(), SpyProgressRepository(), standing, photos)

            val thrown = assertThrows<ProgressException> { sut.execute(UUID.randomUUID()) }

            assertEquals(ProgressError.UnknownEvent, thrown.error)
            assertEquals(0, standing.writes)
            assertEquals(KeptStanding(), standing.kept)
        }

    @Test
    fun `given an Undo whose delete fails, when tried again, then the entry stays the first time, goes the second`() =
        runTest {
            val progress = SpyProgressRepository()
            val standing = InMemoryStanding()
            val change = record(progress)
            standing.markSeen("t1")
            val keptBeforeUndo = standing.kept
            progress.failNextDelete()

            assertThrows<StubError> { undo(change, progress, standing) }
            assertEquals(1, progress.fetchEvents().size)
            assertEquals(keptBeforeUndo, standing.kept)

            undo(change, progress, standing)
            assertEquals(emptyList<ProgressEvent>(), progress.fetchEvents())
            assertEquals("t0", standing(progress, standing).title?.id)
        }

    @Test
    fun `given a quest saved with photos, when it is undone, then its photos are deleted too`() =
        runTest {
            val progress = SpyProgressRepository()
            val standing = InMemoryStanding()
            val change = record(progress, JournalInput(photos = listOf(bytes(1), bytes(2))))
            assertEquals(2, photos.stored.size)

            undo(change, progress, standing)

            assertEquals(emptyMap<String, List<Byte>>(), photos.stored)
        }

    @Test
    fun `given keeping the title fails, when deleting, then nothing is deleted`() =
        runTest {
            val progress = SpyProgressRepository()
            val entry = event(ProgressEvent.Kind.Quest("q1"), child, today)
            progress.add(entry)
            val standing = InMemoryStanding(KeptStanding())
            standing.failKeeping()

            assertThrows<StubError> { delete(progress, standing).execute(entry.id) }

            assertEquals(listOf(entry), progress.fetchEvents())
        }

    @Test
    fun `given quests that bring a title, when recording them, then nothing is kept`() =
        runTest {
            val progress = SpyProgressRepository()
            val standing = InMemoryStanding()

            repeat(3) { record(progress) }

            // The title is kept before a deletion only, so an Undo can take back the one a card brings.
            assertEquals(0, standing.writes)
            assertEquals(KeptStanding(), standing.kept)
        }

    @Test
    fun `given a title held, when entries are deleted one after another, then it is written once`() =
        runTest {
            val progress = SpyProgressRepository()
            val standing = InMemoryStanding()
            val first = record(progress)
            val second = record(progress)

            delete(progress, standing).execute(checkNotNull(first.eventID))
            delete(progress, standing).execute(checkNotNull(second.eventID))

            assertEquals(1, standing.writes)
            assertEquals("t1", standing.kept.titleID)
        }

    @Test
    fun `given a title card, when the dad closes it, then the title is remembered as seen`() =
        runTest {
            val standing = InMemoryStanding()

            DefaultMarkTitleSeenUseCase(standing).execute("t1")

            assertEquals("t1", standing.kept.seenTitleID)
        }

    /**
     * Kotlin only: an Undo that has started finishes (ADR-0087 §4). A store that deleted the entry and is cancelled on
     * its way back must not see the closed card put back, nor the entry's photo left behind.
     */
    @Test
    fun `given an Undo cancelled while its entry is deleted, when the store finishes, then entry, photo and card go`() =
        runTest {
            val progress = SpyProgressRepository()
            val standing = InMemoryStanding()
            val change = record(progress, JournalInput(photos = listOf(bytes(1))))
            standing.markSeen("t1")
            val gate = CompletableDeferred<Unit>()

            val job = launch { undo(change, CommitsThenWaits(progress, gate), standing) }
            runCurrent()
            job.cancel()
            gate.complete(Unit)
            job.join()

            assertEquals(emptyList<ProgressEvent>(), progress.fetchEvents())
            assertEquals(emptyMap<String, List<Byte>>(), photos.stored)
            assertEquals("t0", standing.kept.seenTitleID)
        }

    /**
     * Kotlin only: the put-back's own failure is dropped, as Swift's `try?` drops it, so the delete's is the one thrown
     * (ADR-0087 §4).
     */
    @Test
    fun `given an Undo whose delete and put-back both fail, when undoing, then the delete's failure is thrown`() =
        runTest {
            val progress = SpyProgressRepository()
            val base = InMemoryStanding()
            val change = record(progress)
            base.markSeen("t1")
            progress.failNextDelete()

            assertThrows<StubError> { undo(change, progress, FailsToPutBack(base)) }

            assertEquals(1, progress.fetchEvents().size)
        }

    /**
     * Kotlin only: a deletion that has started finishes (ADR-0087 §4). A store that kept the title and is cancelled on
     * its way back must still see the entry and its photo deleted.
     */
    @Test
    fun `given a deletion cancelled while its title is kept, when the store finishes, then the entry and photo go`() =
        runTest {
            val progress = SpyProgressRepository()
            val standing = InMemoryStanding()
            val change = record(progress, JournalInput(photos = listOf(bytes(1))))
            val gate = CompletableDeferred<Unit>()
            assertTrue(photos.stored.isNotEmpty())

            val job = launch { delete(progress, KeepsThenWaits(standing, gate)).execute(checkNotNull(change.eventID)) }
            runCurrent()
            job.cancel()
            gate.complete(Unit)
            job.join()

            assertEquals(emptyList<ProgressEvent>(), progress.fetchEvents())
            assertEquals(emptyMap<String, List<Byte>>(), photos.stored)
            assertEquals("t1", standing.kept.titleID)
        }

    /** Marks the first card seen through [base]; every later one fails, so an Undo's put-back can't be written. */
    private class FailsToPutBack(
        private val base: InMemoryStanding,
    ) : StandingRepository by base {
        class Failure : Exception()

        private var marked = false

        override suspend fun markSeen(titleID: String) {
            if (marked) throw Failure()
            marked = true
            base.markSeen(titleID)
        }
    }

    /** Keeps through [base], then waits at [gate]: a store that has committed the title and is on its way back. */
    private class KeepsThenWaits(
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

    companion object {
        /** Two titles: the first card of 20 XP brings the mug, the second the cloth. */
        val catalog =
            ContentCatalog(
                worlds = Stub.catalog.worlds,
                quests = Stub.catalog.quests,
                bosses = emptyList(),
                firsts = emptyList(),
                gear =
                    listOf(
                        GearItem("g-mug", Skill.PATIENCE, look = "mug", title = Stub.text),
                        GearItem("g-cloth", Skill.CARE, look = "burpCloth", title = Stub.text),
                    ),
                titles =
                    listOf(
                        DadTitle(id = "t0", order = 0, minCards = 0, minXP = 0, name = Stub.text),
                        DadTitle(
                            id = "t1",
                            order = 1,
                            minCards = 1,
                            minXP = 20,
                            gearIDs = listOf("g-mug"),
                            name = Stub.text,
                        ),
                        DadTitle(
                            id = "t2",
                            order = 2,
                            minCards = 5,
                            minXP = 500,
                            gearIDs = listOf("g-cloth"),
                            name = Stub.text,
                        ),
                    ),
            )
    }
}
