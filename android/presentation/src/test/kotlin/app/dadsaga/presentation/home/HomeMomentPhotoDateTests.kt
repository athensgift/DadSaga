package app.dadsaga.presentation.home

import app.dadsaga.domain.ProgressEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.LocalDate

/**
 * A first's date from its photos on home (ADR-0101, ADR-0103 §5), iOS's `HomeMomentPhotoDateTests`: the taken time is
 * read only for a pick into a first's page that may still be dated.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeMomentPhotoDateTests {
    private val stores = HomeStores(HomeStub.profile)
    private val recording = ControlledRecording(stores)
    private val photos = FakeLoadPhotos()
    private val lastWeek = HomeStub.today.minus(Duration.ofDays(7))

    private fun HomeViewModel.date() = checkNotNull(page).date.date(checkNotNull(sheet).journal.photos)

    @Test
    fun `given a new first, when a dated photo is picked, then it dates the page, from the photo, and is saved so`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.startCapture()
            sut.pickFirst("f1")

            sut.photosPicked(listOf(photos.file("a", 1, takenAt = lastWeek)))
            runCurrent()

            assertEquals(listOf(true), photos.reads.map { it.second })
            assertEquals(lastWeek, sut.date())
            assertTrue(checkNotNull(sut.page).date.isFromPhoto(checkNotNull(sut.sheet).journal.photos))
            sut.saveMoment()
            runCurrent()
            assertEquals(
                lastWeek,
                stores.progress
                    .fetchEvents()
                    .single()
                    .date,
            )
        }

    @Test
    fun `given a day set by hand, when a photo is picked after, then its time isn't read and the day stays`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.startCapture()
            sut.pickFirst("f1")
            sut.setMomentDay(LocalDate.of(1970, 1, 10))

            sut.photosPicked(listOf(photos.file("a", 1, takenAt = lastWeek)))
            runCurrent()

            assertEquals(listOf(false), photos.reads.map { it.second })
            assertEquals(LocalDate.of(1970, 1, 10), sut.date().atZone(java.time.ZoneOffset.UTC).toLocalDate())
        }

    @Test
    fun `given a first saved with no photo, then with one, when opened, then only the first time may photos date it`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            saveFirst(sut)
            val id =
                sut.loaded.moments.cards
                    .single()
                    .id

            sut.editMoment(id)
            assertTrue(checkNotNull(sut.page).date.photosMayDate)
            sut.photosPicked(listOf(photos.file("a", 1)))
            runCurrent()
            sut.saveMoment()
            runCurrent()

            sut.editMoment(id)
            assertFalse(checkNotNull(sut.page).date.photosMayDate)
            sut.photosPicked(listOf(photos.file("b", 2, takenAt = lastWeek)))
            runCurrent()
            assertEquals(listOf(true, false), photos.reads.map { it.second })
            assertEquals(HomeStub.today, sut.date())
        }

    @Test
    fun `given a quest's sheet, when a photo is picked, then its time isn't read`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")

            sut.photosPicked(listOf(photos.file("a", 1, takenAt = lastWeek)))
            runCurrent()

            assertEquals(listOf(false), photos.reads.map { it.second })
        }

    @Test
    fun `given a new first's page, when a camera shot comes back, then nothing is read and it dates nothing`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.startCapture()
            sut.pickFirst("f1")

            sut.takePhoto()
            runCurrent()
            sut.cameraLaunched()
            sut.cameraClosed(saved = true)
            runCurrent()

            assertTrue(photos.reads.isEmpty())
            assertNull(
                checkNotNull(sut.sheet)
                    .journal.photos.items
                    .single()
                    .takenAt,
            )
            assertEquals(HomeStub.today, sut.date())
        }

    @Test
    fun `given a pick still loading, when the page goes back to the grid, then the load writes nothing into it`() =
        runTest {
            photos.holds = true
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.startCapture()
            sut.pickFirst("f1")
            val file = photos.file("a", 1, takenAt = lastWeek)
            sut.photosPicked(listOf(file))
            runCurrent()

            // Photos on their way count as a change: Back asks first.
            sut.backToFirsts()
            assertEquals(DiscardAsk.BACK, sut.sheet?.discardAsk)
            sut.discardChanges()
            runCurrent()
            photos.release()
            runCurrent()

            assertEquals(listOf(file), photos.cancelled)
            assertTrue(
                checkNotNull(sut.sheet)
                    .journal.photos.items
                    .isEmpty(),
            )
            assertEquals(0, checkNotNull(sut.sheet).journal.photos.loadingCount)
            sut.pickFirst("f2")
            assertEquals(HomeStub.today, sut.date())
        }

    @Test
    fun `given a recorded first with photos, when a dated photo is picked, then its time isn't read`() =
        runTest {
            val moment = HomeStub.entry(ProgressEvent.Kind.First("f1")).copy(photoIDs = listOf("photo-1"))
            stores.add(moment)
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.editMoment(moment.id)

            sut.photosPicked(listOf(photos.file("a", 1, takenAt = lastWeek)))
            runCurrent()

            assertEquals(listOf(false), photos.reads.map { it.second })
        }
}
