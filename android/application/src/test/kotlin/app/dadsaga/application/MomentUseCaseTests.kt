package app.dadsaga.application

import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.FirstMoment
import app.dadsaga.domain.ProgressEvent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/**
 * The Swift core's `MomentUseCaseTests` and its `+Days` (only the tests of 2.1a's and 2.1b's use cases): the day a
 * first can have (ADR-0053 §3, ADR-0078 §4), who it is offered to, and from which day.
 */
class MomentUseCaseTests {
    private val first = FirstMoment("f-steps", 1, "👣", Stub.text, xp = 30, companionTrait = "walk")
    private val picture =
        FirstMoment("f-picture", 2, "🖼️", Stub.text, xp = 30, companionTrait = null, isBeforeBirth = true)
    private val retired = FirstMoment("f-old", 3, "🧸", Stub.text, xp = 30, companionTrait = null, isRetired = true)

    /** 12 January 1970, 13:46 UTC. */
    private val today = Instant.ofEpochSecond(1_000_000)

    /** Born on 1 October 1969, her sister a month later; one more is on the way. */
    private val lena = Child(name = "Λένα", birthDay = day(1969, 10, 1))
    private val iris = Child(name = "Ίρις", birthDay = day(1969, 11, 1))
    private val coming = Child(name = "Μικρό", birthDay = null)
    private val birth = day(1969, 10, 1).start(ZoneOffset.UTC)
    private val repository = SpyProgressRepository()
    private val photos = SpyPhotoStore()
    private val child = lena.id

    private val capture =
        DefaultCaptureMomentUseCase(
            StubContentRepository(
                ContentCatalog(emptyList(), emptyList(), emptyList(), listOf(first, picture, retired)),
            ),
            repository,
            TheDad(listOf(lena, iris, coming)),
            photos,
        ) { ZoneOffset.UTC }

    private fun request(
        child: UUID = this.child,
        date: Instant = today,
        firstID: String = first.id,
    ) = CaptureMomentRequest(firstID, child, date)

    private suspend fun refusal(request: CaptureMomentRequest): MomentError =
        assertThrows<MomentException> { capture.execute(request, today) }.error

    @Test
    fun `given a first not yet captured, when capturing it on a past day, then it is stored with its XP alone`() =
        runTest {
            val lastWeek = today - Duration.ofDays(7)

            val change = capture.execute(request(date = lastWeek), today)

            assertEquals(30, change.gainedXP)
            val event = repository.fetchEvents().first()
            assertEquals(event.id, change.eventID)
            assertEquals(ProgressEvent.Kind.First(first.id), event.kind)
            assertEquals(child, event.childID)
            assertEquals(lastWeek, event.date)
            assertNull(event.note)
            assertEquals(emptyList<String>(), event.photoIDs)
            assertEquals(0, photos.saveCount)
        }

    @Test
    fun `given a first captured for this child, when capturing again, then it throws, and another child is fine`() =
        runTest {
            capture.execute(request(), today)

            assertEquals(MomentError.AlreadyCaptured(first.id), refusal(request()))
            capture.execute(request(child = iris.id), today)
            assertEquals(2, repository.fetchEvents().size)
        }

    @Test
    fun `given a date after today or an unknown first, when capturing, then it throws and nothing is stored`() =
        runTest {
            assertEquals(MomentError.DateInFuture, refusal(request(date = today + Duration.ofDays(1))))
            assertEquals(MomentError.UnknownFirst("nope"), refusal(request(firstID = "nope")))
            assertEquals(emptyList<ProgressEvent>(), repository.fetchEvents())
        }

    @Test
    fun `given a first of after the birth, when captured on the birth day, then stored, and the day before refused`() =
        runTest {
            assertEquals(MomentError.DateBeforeBirth, refusal(request(date = birth - Duration.ofSeconds(1))))
            assertEquals(emptyList<ProgressEvent>(), repository.fetchEvents())

            capture.execute(request(date = birth), today)
            assertEquals(listOf(birth), repository.fetchEvents().map { it.date })
        }

    @Test
    fun `given a first before birth, when capturing it for a born child a year before the birth, then it is stored`() =
        runTest {
            val before = birth - Duration.ofDays(365)

            capture.execute(request(date = before, firstID = picture.id), today)

            assertEquals(listOf(before), repository.fetchEvents().map { it.date })
        }

    @Test
    fun `given a child not born yet, when capturing, then a first before birth is stored and no other is offered`() =
        runTest {
            assertEquals(MomentError.NotOffered(first.id), refusal(request(child = coming.id)))
            assertEquals(emptyList<ProgressEvent>(), repository.fetchEvents())

            capture.execute(request(child = coming.id, firstID = picture.id), today)
            assertEquals(listOf(ProgressEvent.Kind.First(picture.id)), repository.fetchEvents().map { it.kind })
        }

    @Test
    fun `given a retired first, or a child not in the family, when capturing, then it is refused and none stored`() =
        runTest {
            assertEquals(MomentError.NotOffered(retired.id), refusal(request(firstID = retired.id)))
            assertEquals(MomentError.UnknownChild, refusal(request(child = UUID.randomUUID())))
            assertEquals(emptyList<ProgressEvent>(), repository.fetchEvents())
        }

    private fun delete() =
        DefaultDeleteEventUseCase(StubContentRepository(Stub.catalog), TheDad(), repository, InMemoryStanding(), photos)

    @Test
    fun `given a quest, when deleting it, then the event and its XP are gone`() =
        runTest {
            repository.add(event(ProgressEvent.Kind.Quest("q1"), UUID.randomUUID(), today))
            val quest = repository.fetchEvents().first()

            delete().execute(quest.id)

            assertEquals(emptyList<ProgressEvent>(), repository.fetchEvents())
            assertEquals(0, testDadsProgress(repository.fetchEvents(), Stub.catalog).totalXP)
        }

    @Test
    fun `given an unknown id, when deleting, then unknownEvent is thrown and nothing changes`() =
        runTest {
            repository.add(event(ProgressEvent.Kind.Quest("q1"), UUID.randomUUID(), today))

            val thrown = assertThrows<ProgressException> { delete().execute(UUID.randomUUID()) }

            assertEquals(ProgressError.UnknownEvent, thrown.error)
            assertEquals(1, repository.fetchEvents().size)
        }
}
