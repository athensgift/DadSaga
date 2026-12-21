package app.dadsaga.application

import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.FirstMoment
import app.dadsaga.domain.ProgressEvent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/**
 * The Swift core's `MomentUseCaseTests` and its `+Days`: capturing, editing and deleting a first, the day it can have
 * (ADR-0053 §3, ADR-0078 §4), who it is offered to, from which day, and an entry's photo at the size it is shown.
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

    private val dad = TheDad(listOf(lena, iris, coming))
    private val content =
        StubContentRepository(ContentCatalog(emptyList(), emptyList(), emptyList(), listOf(first, picture, retired)))

    private val capture = DefaultCaptureMomentUseCase(content, repository, dad, photos) { ZoneOffset.UTC }

    private fun update(progress: ProgressRepository = repository) =
        DefaultUpdateMomentUseCase(content, dad, progress, photos) { ZoneOffset.UTC }

    /** A moment captured today with a note and photos, in one Save as its page does (ADR-0104 §3). */
    private suspend fun captured(
        note: String? = null,
        photos: List<ByteArray> = emptyList(),
    ): ProgressEvent {
        capture.execute(request(journal = JournalInput(note, photos)), today)
        return repository.fetchEvents().first()
    }

    private suspend fun editRefusal(
        moment: ProgressEvent,
        date: Instant,
        note: String? = null,
    ): MomentError = assertThrows<MomentException> { update().execute(moment.id, date, note, emptyList(), today) }.error

    private fun request(
        child: UUID = this.child,
        date: Instant = today,
        firstID: String = first.id,
        journal: JournalInput = JournalInput.EMPTY,
    ) = CaptureMomentRequest(firstID, child, date, journal)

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
    fun `given a first not yet captured, when capturing it with a note and photos, then they are stored in order`() =
        runTest {
            val event = captured(note = "  Γέλασε! ", photos = listOf(bytes(1, 2, 3), bytes(4)))

            assertEquals("Γέλασε!", event.note)
            assertEquals(2, event.photoIDs.size)
            assertEquals(listOf<Byte>(1, 2, 3), photos.stored[checkNotNull(event.coverPhotoID)])
            assertEquals(listOf<Byte>(4), photos.stored[event.photoIDs[1]])
        }

    @Test
    fun `given a capture refused by a rule, when it carries photos, then no photo is written`() =
        runTest {
            val journal = JournalInput("x", listOf(bytes(1)))
            val tooMany = JournalInput(photos = List(ProgressEvent.PHOTO_LIMIT + 1) { bytes(1) })

            assertEquals(
                MomentError.DateInFuture,
                refusal(request(date = today + Duration.ofDays(1), journal = journal)),
            )
            assertEquals(
                MomentError.DateBeforeBirth,
                refusal(request(date = birth - Duration.ofDays(1), journal = journal)),
            )
            val thrown = assertThrows<ProgressException> { capture.execute(request(journal = tooMany), today) }
            assertEquals(ProgressError.TooManyPhotos, thrown.error)
            assertEquals(0, photos.saveCount)
            assertEquals(emptyList<ProgressEvent>(), repository.fetchEvents())
        }

    @Test
    fun `given a first already captured, when capturing it again with photos, then the new photos are not kept`() =
        runTest {
            capture.execute(request(), today)

            assertEquals(
                MomentError.AlreadyCaptured(first.id),
                refusal(request(journal = JournalInput(photos = listOf(bytes(1))))),
            )
            // Stopped before any photo is written.
            assertEquals(0, photos.saveCount)
            assertEquals(1, repository.fetchEvents().size)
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
    fun `given a moment with a photo, when replacing it and changing date and note, then the old photo is deleted`() =
        runTest {
            val moment = captured(note = "πριν", photos = listOf(bytes(1)))
            val yesterday = today - Duration.ofDays(1)

            update().execute(moment.id, yesterday, "μετά", listOf(EntryPhoto.Added(bytes(2))), today)

            val updated = repository.fetchEvents().first()
            assertEquals(moment.id, updated.id)
            assertEquals(moment.kind, updated.kind)
            assertEquals(child, updated.childID)
            assertEquals(yesterday, updated.date)
            assertEquals("μετά", updated.note)
            assertEquals(1, updated.photoIDs.size)
            assertNotEquals(moment.photoIDs, updated.photoIDs)
            assertEquals(mapOf(checkNotNull(updated.coverPhotoID) to listOf<Byte>(2)), photos.stored)
        }

    @Test
    fun `given a moment captured by the dad, when he edits it, then it stays his`() =
        runTest {
            val moment = captured()
            assertEquals(testDad, moment.authorID)

            update().execute(moment.id, moment.date, "x", emptyList(), today)

            val edited = repository.fetchEvents().first { it.id == moment.id }
            assertEquals(testDad, edited.authorID)
            assertEquals("x", edited.note)
        }

    @Test
    fun `given saving fails, when replacing a moment's photo, then the new photo is removed and the old one stays`() =
        runTest {
            val moment = captured(photos = listOf(bytes(1)))

            assertThrows<FailingUpdates.Failure> {
                update(FailingUpdates(repository))
                    .execute(moment.id, today, null, listOf(EntryPhoto.Added(bytes(2))), today)
            }

            assertEquals(mapOf(checkNotNull(moment.coverPhotoID) to listOf<Byte>(1)), photos.stored)
        }

    @Test
    fun `given saving fails, when replacing an entry's photo from the journal, then no new photo is left behind`() =
        runTest {
            val moment = captured(photos = listOf(bytes(1)))
            val sut = DefaultUpdateJournalUseCase(content, TheDad(), FailingUpdates(repository), photos)

            assertThrows<FailingUpdates.Failure> {
                sut.execute(moment.id, moment.date, "x", listOf(EntryPhoto.Added(bytes(2))), today)
            }

            assertEquals(mapOf(checkNotNull(moment.coverPhotoID) to listOf<Byte>(1)), photos.stored)
        }

    @Test
    fun `given a moment with a photo, when keeping or removing the photo, then it stays or is deleted`() =
        runTest {
            val moment = captured(photos = listOf(bytes(1)))

            update().execute(moment.id, today, null, moment.photoIDs.map { EntryPhoto.Kept(it) }, today)
            assertEquals(moment.photoIDs, repository.fetchEvents().first().photoIDs)
            assertEquals(1, photos.stored.size)

            update().execute(moment.id, today, null, emptyList(), today)
            assertEquals(emptyList<String>(), repository.fetchEvents().first().photoIDs)
            assertEquals(emptyMap<String, List<Byte>>(), photos.stored)
        }

    @Test
    fun `given a quest's id, when updating it as a moment, then unknownMoment is thrown`() =
        runTest {
            val quest = event(ProgressEvent.Kind.Quest("q1"), UUID.randomUUID(), today)
            repository.add(quest)

            assertEquals(MomentError.UnknownMoment, editRefusal(quest, today))
            assertEquals(1, repository.fetchEvents().size)
        }

    @Test
    fun `given a captured moment, when moved to the day before the birth, then refused, to the birth day moved`() =
        runTest {
            val moment = captured()

            assertEquals(MomentError.DateBeforeBirth, editRefusal(moment, birth - Duration.ofSeconds(1)))
            assertEquals(listOf(moment), repository.fetchEvents())

            update().execute(moment.id, birth, null, emptyList(), today)
            assertEquals(listOf(birth), repository.fetchEvents().map { it.date })
        }

    @Test
    fun `given a moment dated before the birth, when its note changes or it moves later, then kept, earlier no`() =
        runTest {
            val early = birth - Duration.ofDays(10)
            val moment = event(ProgressEvent.Kind.First(first.id), child, early)
            repository.add(moment)

            update().execute(moment.id, early, "νωρίς", emptyList(), today)

            val stored = repository.fetchEvents().first()
            assertEquals(early, stored.date)
            assertEquals("νωρίς", stored.note)
            assertEquals(MomentError.DateBeforeBirth, editRefusal(moment, early - Duration.ofDays(1)))
            update().execute(moment.id, early + Duration.ofDays(1), null, emptyList(), today)
            assertEquals(listOf(early + Duration.ofDays(1)), repository.fetchEvents().map { it.date })
        }

    @Test
    fun `given a captured moment, when moving it to a day after today, then it is refused and stays as it was`() =
        runTest {
            val moment = captured(note = "πριν")

            assertEquals(MomentError.DateInFuture, editRefusal(moment, today + Duration.ofDays(1), "μετά"))

            assertEquals(listOf(moment), repository.fetchEvents())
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
    fun `given a moment, when deleting it, then the event, its photo and its XP are gone`() =
        runTest {
            val moment = captured(photos = listOf(bytes(1)))

            delete().execute(moment.id)

            assertEquals(emptyList<ProgressEvent>(), repository.fetchEvents())
            assertEquals(emptyMap<String, List<Byte>>(), photos.stored)
        }

    @Test
    fun `given a quest, when deleting it, then the event and its XP are gone`() =
        runTest {
            repository.add(event(ProgressEvent.Kind.Quest("q1"), UUID.randomUUID(), today))
            val quest = repository.fetchEvents().first()

            delete().execute(quest.id)

            assertEquals(emptyList<ProgressEvent>(), repository.fetchEvents())
        }

    @Test
    fun `given an unknown id, when deleting, then unknownEvent is thrown and nothing changes`() =
        runTest {
            repository.add(event(ProgressEvent.Kind.Quest("q1"), UUID.randomUUID(), today))

            val thrown = assertThrows<ProgressException> { delete().execute(UUID.randomUUID()) }

            assertEquals(ProgressError.UnknownEvent, thrown.error)
            assertEquals(1, repository.fetchEvents().size)
        }

    @Test
    fun `given a stored photo, when getting it for a small frame, then a thumbnail of that size is returned`() =
        runTest {
            val id = photos.save(byteArrayOf(7))
            val sut = DefaultGetPhotoUseCase(photos)
            assertEquals("thumb192:".toByteArray().toList() + 7.toByte(), sut.execute(id, 192)?.toList())
            assertNull(sut.execute("missing", 192))
        }
}
