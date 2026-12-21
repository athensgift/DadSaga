package app.dadsaga.application

import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.FirstMoment
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Quest
import app.dadsaga.domain.Skill
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant
import java.time.ZoneOffset

/**
 * The Swift core's `FormerIDRecordingTests`: recording through an id the content no longer uses (an old widget link,
 * an old notification) stores the content's current id, and a first stored under its former id still counts once
 * (ADR-0048 §5).
 */
class FormerIDRecordingTests {
    private val quest =
        Quest("q-new", "w1", Stub.text, Stub.text, Skill.CARE, xp = 20, minAgeMonths = 0, formerIDs = listOf("q-old"))
    private val first =
        FirstMoment("f-new", 1, "👣", Stub.text, xp = 30, companionTrait = "walk", formerIDs = listOf("f-old"))
    private val today = Instant.ofEpochSecond(1_000_000)
    private val content = StubContentRepository(ContentCatalog(emptyList(), listOf(quest), emptyList(), listOf(first)))
    private val repository = SpyProgressRepository()
    private val photos = SpyPhotoStore()
    private val lena = Child(name = "Λένα", birthDay = day(1969, 10, 1))
    private val child = lena.id
    private val capture =
        DefaultCaptureMomentUseCase(content, repository, TheDad(listOf(lena)), photos) { ZoneOffset.UTC }

    @Test
    fun `given a quest renamed from q-old, when completing it as q-old, then it is stored as q-new with its XP`() =
        runTest {
            val change =
                DefaultCompleteQuestUseCase(content, repository, TheDad(), photos)
                    .execute("q-old", child, today, JournalInput.EMPTY, today)

            assertEquals(20, change.gainedXP)
            assertEquals(listOf(ProgressEvent.Kind.Quest("q-new")), repository.fetchEvents().map { it.kind })
        }

    @Test
    fun `given a first renamed from f-old, when capturing it as f-old, then it is stored as f-new`() =
        runTest {
            capture.execute(CaptureMomentRequest("f-old", child, today, JournalInput.EMPTY), today)

            assertEquals(listOf(ProgressEvent.Kind.First("f-new")), repository.fetchEvents().map { it.kind })
        }

    @Test
    fun `given a first stored under a former id, when captured under its current id, then it is already captured`() =
        runTest {
            repository.add(event(ProgressEvent.Kind.First("f-old"), child, today))

            val thrown =
                assertThrows<MomentException> {
                    capture.execute(CaptureMomentRequest("f-new", child, today, JournalInput.EMPTY), today)
                }

            assertEquals(MomentError.AlreadyCaptured("f-new"), thrown.error)
            assertEquals(1, repository.fetchEvents().size)
        }
}
