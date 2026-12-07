package app.dadsaga.presentation.home

import app.dadsaga.domain.ProgressEvent
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.MomentEntry
import app.dadsaga.presentation.shared.MomentPageMaker
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

/** The grid of firsts and a first's page on home (ADR-0104 §1-§5, §8), iOS's `HomeMomentsTests`. */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeMomentCaptureTests {
    private val stores = HomeStores(HomeStub.profile)
    private val recording = ControlledRecording(stores)
    private val photos = FakeLoadPhotos()
    private val steps = HomeStub.catalog.firsts.first { it.id == "f1" }

    private suspend fun events(): List<ProgressEvent> = stores.progress.fetchEvents()

    /** A first captured with Nikos before home opens; its photos' ids are only names. */
    private suspend fun seed(
        photoIDs: List<String> = emptyList(),
        note: String? = null,
        author: UUID? = null,
    ): ProgressEvent {
        val entry =
            HomeStub.entry(ProgressEvent.Kind.First("f1"), note = note).let { entry ->
                entry.copy(photoIDs = photoIDs, authorID = author ?: entry.authorID)
            }
        stores.add(entry)
        return entry
    }

    @Test
    fun `given the grid, when picking first steps, then their page opens dated now and nothing is recorded`() =
        runTest {
            val sut = home(stores.overview(), recording = recording)
            sut.startCapture()
            val id = checkNotNull(sut.capture).id
            assertEquals(LocalizedText.Verbatim(HomeStub.niko.name), sut.capture?.title)
            assertEquals(listOf("f1", "f2"), sut.firsts?.map { it.id })

            sut.pickFirst("f1")

            assertEquals(id, sut.capture?.id)
            val page = checkNotNull(sut.page)
            assertEquals(MomentEntry.New("f1"), page.page.entry)
            assertEquals(MomentPageMaker.title(steps), page.page.title)
            assertEquals(HomeStub.today, page.date.date(checkNotNull(sut.sheet).journal.photos))
            assertTrue(page.date.photosMayDate)
            assertTrue(events().isEmpty())
            assertTrue(
                sut.loaded.moments.cards
                    .isEmpty(),
            )
        }

    @Test
    fun `given a first's page open, when its tile is tapped again, then the page keeps its date`() =
        runTest {
            var clock = HomeStub.today
            val sut = home(stores.overview(), recording = recording, now = { clock })
            sut.startCapture()
            sut.pickFirst("f1")
            val page = sut.page
            clock = clock.plusSeconds(60)

            sut.pickFirst("f1")

            assertEquals(page, sut.page)
        }

    @Test
    fun `given a first's page saving slowly, when going back meanwhile, then the page stays until the save ends`() =
        runTest {
            val sut = home(stores.overview(), recording = recording)
            sut.startCapture()
            sut.pickFirst("f1")
            recording.holds = true
            sut.saveMoment()
            runCurrent()

            sut.backToFirsts()
            sut.dismissSheet()
            assertNotNull(sut.page)
            assertNull(sut.sheet?.discardAsk)

            recording.release()
            runCurrent()
            assertNull(sut.sheet)
            assertEquals(1, events().size)
        }

    @Test
    fun `given a first's page saving, when the dad leaves home meanwhile, then it is saved and celebrated, no Undo`() =
        runTest {
            val shown = MutableStateFlow(true)
            val sut = home(stores.overview(), shown = shown, recording = recording)
            sut.startCapture()
            sut.pickFirst("f1")
            recording.holds = true
            sut.saveMoment()
            runCurrent()

            shown.value = false
            runCurrent()
            recording.release()
            runCurrent()

            assertEquals(1, events().size)
            assertEquals(MomentPageMaker.title(steps), sut.loadedState.celebration?.moment)
            assertNull(sut.loadedState.undo)
        }

    @Test
    fun `given a first's page with nothing changed, when going back, then the grid shows again, nothing recorded`() =
        runTest {
            val sut = home(stores.overview(), recording = recording)
            sut.startCapture()
            val id = sut.capture?.id
            sut.pickFirst("f1")

            sut.backToFirsts()

            assertEquals(id, sut.capture?.id)
            assertEquals(listOf("f1", "f2"), sut.firsts?.map { it.id })
            assertNull(sut.sheet?.discardAsk)
            assertTrue(events().isEmpty())
        }

    @Test
    fun `given a first's page with nothing changed, when closing it, then nothing is recorded, nothing celebrates`() =
        runTest {
            val sut = home(stores.overview(), recording = recording)
            sut.startCapture()
            sut.pickFirst("f1")

            sut.dismissSheet()

            assertNull(sut.sheet)
            assertNull(sut.loadedState.celebration)
            assertNull(sut.loadedState.undo)
            assertTrue(events().isEmpty())
        }

    @Test
    fun `given a note on a new first's page, when going back, then it asks, and Discard returns to the grid`() =
        runTest {
            val sut = home(stores.overview(), recording = recording)
            sut.startCapture()
            sut.pickFirst("f1")
            sut.noteChanged("x")

            sut.backToFirsts()
            assertEquals(DiscardAsk.BACK, sut.sheet?.discardAsk)
            assertNotNull(sut.page)

            sut.keepEditing()
            assertNull(sut.sheet?.discardAsk)
            assertEquals("x", sut.sheet?.journal?.note)

            sut.backToFirsts()
            sut.discardChanges()
            assertEquals(listOf("f1", "f2"), sut.firsts?.map { it.id })
            assertEquals("", sut.sheet?.journal?.note)
            assertNull(sut.sheet?.discardAsk)
        }

    @Test
    fun `given a day set by hand on a new first's page, when closing it, then it asks, and Discard closes it`() =
        runTest {
            val sut = home(stores.overview(), recording = recording)
            sut.startCapture()
            sut.pickFirst("f1")
            sut.setMomentDay(LocalDate.of(1970, 1, 5))
            assertTrue(checkNotNull(sut.sheet).hasUnsavedChanges)

            sut.dismissSheet()
            assertEquals(DiscardAsk.CLOSE, sut.sheet?.discardAsk)

            sut.discardChanges()
            assertNull(sut.sheet)
            assertTrue(events().isEmpty())
        }

    @Test
    fun `given a first's page, when saving a note and three photos, then it is recorded with them in one write`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.startCapture()
            sut.pickFirst("f1")
            sut.photosPicked(listOf(photos.file("a", 1), photos.file("b", 2), photos.file("c", 3)))
            runCurrent()
            val journal = checkNotNull(sut.sheet).journal
            sut.makeCover(
                journal.photos.items
                    .last()
                    .key,
            )
            sut.noteChanged("Τρία βήματα!")

            sut.saveMoment()
            runCurrent()

            assertNull(sut.sheet)
            assertEquals(
                "Τρία βήματα!" to listOf(listOf<Byte>(3), listOf<Byte>(1), listOf<Byte>(2)),
                recording.journals.single(),
            )
            val event = events().single()
            assertEquals(ProgressEvent.Kind.First("f1"), event.kind)
            assertEquals("Τρία βήματα!", event.note)
            val card =
                sut.loaded.moments.cards
                    .single()
            assertEquals(event.photoIDs, card.photoIDs)
            assertEquals(Strings.photosCount(3), card.photoCount)
        }

    @Test
    fun `given a first's page, when an earlier day is chosen and saved, then the first is recorded on that day`() =
        runTest {
            val sut = home(stores.overview(), recording = recording)
            sut.startCapture()
            sut.pickFirst("f1")

            sut.setMomentDay(LocalDate.of(1970, 1, 5))
            sut.saveMoment()
            runCurrent()

            val time = HomeStub.today.atZone(ZoneOffset.UTC).toLocalTime()
            assertEquals(LocalDate.of(1970, 1, 5).atTime(time).toInstant(ZoneOffset.UTC), events().single().date)
        }

    @Test
    fun `given a captured first with photos, when editing it, its page opens alone, with Delete, no celebration`() =
        runTest {
            val moment = seed(photoIDs = listOf("photo-1", "photo-2"))
            val sut = home(stores.overview(), recording = recording)

            sut.editMoment(moment.id)

            assertNull(sut.firsts)
            val page = checkNotNull(sut.page)
            assertTrue(page.page.entry is MomentEntry.Recorded)
            assertEquals(listOf("photo-1", "photo-2"), page.page.photoIDs)
            assertFalse(page.date.photosMayDate)
            assertFalse(checkNotNull(sut.sheet).hasUnsavedChanges)

            sut.makeCover("photo-2")
            sut.noteChanged("μετά")
            sut.saveMoment()
            runCurrent()

            assertNull(sut.sheet)
            assertNull(sut.loadedState.celebration)
            assertNull(sut.loadedState.undo)
            assertEquals(
                listOf("photo-2", "photo-1"),
                sut.loaded.moments.cards
                    .single()
                    .photoIDs,
            )
            assertEquals("μετά", events().single().note)
        }

    @Test
    fun `given a recorded first's page with a change, when closing it, then it asks, and Discard closes it`() =
        runTest {
            val moment = seed()
            val sut = home(stores.overview(), recording = recording)
            sut.editMoment(moment.id)
            sut.noteChanged("x")

            sut.dismissSheet()
            assertEquals(DiscardAsk.CLOSE, sut.sheet?.discardAsk)
            // A recorded first has no Back to the grid.
            sut.backToFirsts()
            assertEquals(DiscardAsk.CLOSE, sut.sheet?.discardAsk)

            sut.discardChanges()
            assertNull(sut.sheet)
            assertNull(events().single().note)
        }

    @Test
    fun `given saving fails, when saving a first's page, then the page stays with an error and its draft`() =
        runTest {
            val sut = home(stores.overview(), recording = recording)
            sut.startCapture()
            sut.pickFirst("f1")
            sut.noteChanged("x")
            recording.fails = true

            sut.saveMoment()
            runCurrent()

            assertEquals(MomentEntry.New("f1"), sut.page?.page?.entry)
            assertEquals(Strings.saveFailed, sut.sheet?.error)
            assertEquals("x", sut.sheet?.journal?.note)
            assertNull(sut.loadedState.celebration)
            assertTrue(events().isEmpty())
        }

    @Test
    fun `given a first the partner captured meanwhile, when saving, then the page stays with an error and its draft`() =
        runTest {
            val sut = home(stores.overview(), recording = recording)
            sut.startCapture()
            sut.pickFirst("f1")
            sut.noteChanged("x")
            seed(author = UUID.randomUUID())

            sut.saveMoment()
            runCurrent()

            assertEquals(Strings.saveFailed, sut.sheet?.error)
            assertEquals("x", sut.sheet?.journal?.note)
            assertEquals(1, events().size)
        }

    @Test
    fun `given saving an edited first fails, when saving, then its page stays open with an error`() =
        runTest {
            val moment = seed()
            val sut = home(stores.overview(), recording = recording)
            sut.editMoment(moment.id)
            recording.fails = true

            sut.noteChanged("x")
            sut.saveMoment()
            runCurrent()

            assertNotNull(sut.page)
            assertEquals(Strings.saveFailed, sut.sheet?.error)
        }

    @Test
    fun `given every first captured, when opening the grid, then nothing is left to choose`() =
        runTest {
            seed()
            stores.add(HomeStub.entry(ProgressEvent.Kind.First("f2")))
            val sut = home(stores.overview(), recording = recording)

            sut.startCapture()

            assertEquals(emptyList<MomentOption>(), sut.firsts)
        }

    @Test
    fun `given a first not on the grid, when picking it, then no page opens`() =
        runTest {
            seed()
            val sut = home(stores.overview(), recording = recording)
            sut.startCapture()

            sut.pickFirst("f1")

            assertNull(sut.page)
        }

    @Test
    fun `given a first the partner captured, when opening the grid, then it shows captured and isn't offered`() =
        runTest {
            seed(author = UUID.randomUUID())
            val sut = home(stores.overview(), recording = recording)

            sut.startCapture()

            assertEquals(1, sut.loaded.moments.count)
            assertEquals(listOf("f2"), sut.firsts?.map { it.id })
        }

    @Test
    fun `given an edited first, when deleting it, then the card goes, the sheet closes and the bar's Undo ends`() =
        runTest {
            val moment = seed(photoIDs = listOf("photo-1"))
            val sut = home(stores.overview(), recording = recording)
            record(sut)
            assertNotNull(sut.loadedState.undo)
            sut.editMoment(moment.id)

            sut.deleteMoment()
            runCurrent()

            assertNull(sut.sheet)
            assertTrue(
                sut.loaded.moments.cards
                    .isEmpty(),
            )
            assertEquals(listOf(moment.id), recording.deleted)
            assertNull(sut.loadedState.undo)
        }

    @Test
    fun `given an edited first, when deleting it fails, then the page stays open and says it wasn't deleted`() =
        runTest {
            val moment = seed()
            val sut = home(stores.overview(), recording = recording)
            sut.editMoment(moment.id)
            recording.fails = true

            sut.deleteMoment()
            runCurrent()

            assertNotNull(sut.page)
            assertEquals(Strings.deleteFailed, sut.sheet?.error)
            assertEquals(1, sut.loaded.moments.cards.size)
        }

    @Test
    fun `given home fails to read again, when a first's page saves, then it still celebrates and offers its Undo`() =
        runTest {
            val overview = ControlledOverview(stores.overview())
            val sut = home(overview, recording = recording)
            sut.startCapture()
            sut.pickFirst("f1")
            overview.fails = true

            sut.saveMoment()
            runCurrent()

            assertNull(sut.sheet)
            assertEquals(MomentPageMaker.title(steps), sut.loadedState.celebration?.moment)
            assertNotNull(sut.loadedState.undo)
            assertEquals(1, events().size)
        }

    @Test
    fun `given a first just saved from its page, when the bar's Undo is tapped, then the first is gone`() =
        runTest {
            val sut = home(stores.overview(), recording = recording)
            sut.startCapture()
            sut.pickFirst("f1")
            sut.saveMoment()
            runCurrent()
            assertNotNull(sut.loadedState.undo)

            sut.undoLastRecord()
            runCurrent()

            assertTrue(events().isEmpty())
            assertTrue(
                sut.loaded.moments.cards
                    .isEmpty(),
            )
            assertNull(sut.loadedState.undo)
        }

    @Test
    fun `given a save under way, when the grid or a moment is asked for, then the open sheet stays`() =
        runTest {
            val moment = seed()
            val sut = home(stores.overview(), recording = recording)
            sut.editMoment(moment.id)
            sut.noteChanged("x")
            recording.holds = true
            sut.saveMoment()
            runCurrent()

            sut.startCapture()
            sut.editMoment(moment.id)
            sut.noteChanged("y")
            sut.deleteMoment()

            assertEquals("x", sut.sheet?.journal?.note)
            assertTrue(sut.page?.page?.entry is MomentEntry.Recorded)
            recording.release()
            runCurrent()
            assertTrue(recording.deleted.isEmpty())
        }

    @Test
    fun `given a photo still loading on a first's page, when saving, then nothing is recorded yet`() =
        runTest {
            photos.holds = true
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.startCapture()
            sut.pickFirst("f1")
            sut.photosPicked(listOf(photos.file("a", 1)))
            runCurrent()

            sut.saveMoment()
            runCurrent()

            assertNotNull(sut.page)
            assertTrue(events().isEmpty())
        }
}
