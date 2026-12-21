package app.dadsaga.application

import app.dadsaga.domain.BossFight
import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DadTitle
import app.dadsaga.domain.FirstMoment
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Quest
import app.dadsaga.domain.Skill
import app.dadsaga.domain.World
import app.dadsaga.domain.WorldSpan
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

/**
 * The Swift core's `TwoPlayersUseCaseTests`: two parents in one family, what is the dad's own and what is the family's
 * (ADR-0065 §3).
 */
class TwoPlayersUseCaseTests {
    private val text = Stub.text
    private val first = FirstMoment("f-steps", 1, "👣", text, xp = 30, companionTrait = null)
    private val catalog =
        ContentCatalog(
            worlds = listOf(World("w1", 1, text, text, WorldSpan.Months(min = 0, max = 24))),
            quests = listOf(Quest("q1", "w1", text, text, Skill.CARE, xp = 20, minAgeMonths = 0)),
            bosses =
                listOf(
                    BossFight("b1", "w1", text, text, emptyList(), text, Skill.CARE, xp = 100, minAgeMonths = 0),
                ),
            firsts = listOf(first),
            titles = listOf(DadTitle(id = "t0", order = 0, minCards = 0, minXP = 0, name = text)),
        )
    private val today = Instant.ofEpochSecond(400L * 86_400)
    private val dad = TheDad(listOf(Child(name = "Λένα", birthDay = day(1970, 6, 1))))
    private val child = dad.profile.children[0]
    private val content = StubContentRepository(catalog)
    private val progress = SpyProgressRepository()
    private val photos = SpyPhotoStore()
    private val capture = DefaultCaptureMomentUseCase(content, progress, dad, photos) { ZoneOffset.UTC }

    private fun partners(kind: ProgressEvent.Kind) =
        event(kind, child.id, today - Duration.ofDays(1), authorID = partner)

    private val home =
        DefaultGetHomeOverviewUseCase(
            content,
            dad,
            progress,
            SpyOutfitRepository(),
            InMemoryStanding(),
            FakeSagaOffers(),
        ) { ZoneOffset.UTC }

    @Test
    fun `given the partner's entries, when reading home, then the progress is the dad's and the firsts are all`() =
        runTest {
            progress.add(partners(ProgressEvent.Kind.First(first.id)))
            progress.add(partners(ProgressEvent.Kind.Boss("b1")))
            progress.add(partners(ProgressEvent.Kind.Quest("q1")))

            val overview = checkNotNull(home.execute(null, null, today))

            assertEquals(testDadsProgress(emptyList(), catalog), overview.progress)
            assertTrue(overview.defeatedBossIDs.isEmpty())
            assertEquals(setOf(first.id), overview.moments.capturedFirstIDs(child.id))
        }

    @Test
    fun `given a first the partner captured, when the dad captures it, then it is already captured, none kept`() =
        runTest {
            progress.add(partners(ProgressEvent.Kind.First(first.id)))

            val thrown =
                assertThrows<MomentException> {
                    capture.execute(
                        CaptureMomentRequest(first.id, child.id, today, JournalInput.EMPTY),
                        today,
                    )
                }

            assertEquals(MomentError.AlreadyCaptured(first.id), thrown.error)
            assertEquals(1, progress.fetchEvents().size)
        }

    @Test
    fun `given a first nobody captured, when the dad captures it, then the stored first is his`() =
        runTest {
            val change = capture.execute(CaptureMomentRequest(first.id, child.id, today, JournalInput.EMPTY), today)

            val event = progress.fetchEvents().first { it.id == change.eventID }
            assertEquals(dad.profile.id, event.authorID)
            assertEquals(ProgressEvent.Kind.First(first.id), event.kind)
        }

    @Test
    fun `given a boss the partner beat with the child, when the dad beats it too, then it counts for him`() =
        runTest {
            progress.add(partners(ProgressEvent.Kind.Boss("b1")))
            val defeat = DefaultDefeatBossUseCase(content, progress, dad, photos)

            val change = defeat.execute("b1", child.id, today, JournalInput.EMPTY, today)
            val again = defeat.execute("b1", child.id, today, JournalInput.EMPTY, today)

            assertEquals(100, change.gainedXP)
            assertEquals(setOf("b1"), change.after.defeatedBossIDs(child.id))
            assertNull(again.eventID)
            assertEquals(2, progress.fetchEvents().size)
        }

    @Test
    fun `given an entry the partner recorded, when the dad deletes or undoes it, then it is refused and stays`() =
        runTest {
            val theirs = partners(ProgressEvent.Kind.Quest("q1"))
            progress.add(theirs)
            val standing = InMemoryStanding()
            val delete = DefaultDeleteEventUseCase(content, dad, progress, standing, photos)
            val undo = DefaultUndoRecordUseCase(content, dad, progress, standing, photos)

            assertEquals(
                ProgressError.NotYourEntry,
                assertThrows<ProgressException> { delete.execute(theirs.id) }.error,
            )
            assertEquals(ProgressError.NotYourEntry, assertThrows<ProgressException> { undo.execute(theirs.id) }.error)

            assertEquals(listOf(theirs), progress.fetchEvents())
            assertEquals(0, standing.writes)
        }

    @Test
    fun `given entries the partner recorded, when the dad edits a quest's note or a moment's day, then both refused`() =
        runTest {
            val quest = partners(ProgressEvent.Kind.Quest("q1"))
            val moment = partners(ProgressEvent.Kind.First(first.id))
            progress.add(quest)
            progress.add(moment)
            val journal = DefaultUpdateJournalUseCase(content, dad, progress, photos)
            val moments = DefaultUpdateMomentUseCase(content, dad, progress, photos) { ZoneOffset.UTC }

            val journalRefusal =
                assertThrows<ProgressException> {
                    journal.execute(quest.id, quest.date, "μαζί", listOf(EntryPhoto.Added(bytes(3))), today)
                }
            val momentRefusal =
                assertThrows<ProgressException> { moments.execute(moment.id, today, "x", emptyList(), today) }

            assertEquals(ProgressError.NotYourEntry, journalRefusal.error)
            assertEquals(ProgressError.NotYourEntry, momentRefusal.error)
            assertEquals(listOf(quest, moment), progress.fetchEvents())
            assertTrue(photos.stored.isEmpty())
        }

    @Test
    fun `given the dad's own quest beside the partner's, when he edits its note, then it saves`() =
        runTest {
            val mine = event(ProgressEvent.Kind.Quest("q1"), child.id, today)
            progress.add(partners(ProgressEvent.Kind.Quest("q1")))
            progress.add(mine)

            DefaultUpdateJournalUseCase(
                content,
                dad,
                progress,
                photos,
            ).execute(mine.id, mine.date, "δικό μου", emptyList(), today)

            assertEquals("δικό μου", progress.fetchEvents().first { it.id == mine.id }.note)
        }
}
