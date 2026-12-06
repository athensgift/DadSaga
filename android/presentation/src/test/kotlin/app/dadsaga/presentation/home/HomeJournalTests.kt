package app.dadsaga.presentation.home

import app.dadsaga.application.PickedFile
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.CameraRequest
import app.dadsaga.presentation.shared.JournalDraft
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The note and photos on the quest and boss sheets (ADR-0103 §9) and the question before a close loses them (§10),
 * iOS's `HomeJournalPhotosTests` and the sheets' `UnsavedChangesGuard` cases, with Android's camera and batches.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeJournalTests {
    private val stores = HomeStores(HomeStub.profile)
    private val recording = ControlledRecording(stores)
    private val photos = FakeLoadPhotos()

    private fun file(name: String) = PickedFile("content://picker/$name")

    /** Files the fake reads as one byte each, [first] upwards. */
    private fun readable(
        count: Int,
        first: Int = 1,
    ): List<PickedFile> =
        (first until first + count).map { n -> file("p$n").also { photos.bytes[it] = byteArrayOf(n.toByte()) } }

    private val HomeViewModel.journal: JournalDraft get() = sheet?.journal ?: error("No sheet open")

    @Test
    fun `given a note, when the quest is done, then the save gets it and the entry keeps it`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")
            sut.noteChanged("First bath, he laughed")

            sut.completeSelectedQuest()
            runCurrent()

            assertNull(sut.sheet)
            assertEquals("First bath, he laughed" to emptyList<List<Byte>>(), recording.journals.single())
            assertEquals(
                "First bath, he laughed",
                stores.progress
                    .fetchEvents()
                    .single()
                    .note,
            )
        }

    @Test
    fun `given an empty draft, when the quest is done, then the entry has no note and no photo`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")

            sut.completeSelectedQuest()
            runCurrent()

            val event = stores.progress.fetchEvents().single()
            assertNull(event.note)
            assertTrue(event.photoIDs.isEmpty())
        }

    @Test
    fun `given three picked photos, when the boss is beaten, then their bytes go in pick order and three are stored`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("b1")
            sut.photosPicked(readable(3))
            runCurrent()

            sut.defeatSelectedBoss()
            runCurrent()

            assertEquals(listOf(listOf<Byte>(1), listOf<Byte>(2), listOf<Byte>(3)), recording.journals.single().second)
            assertEquals(3, stores.photos.stored.size)
            assertEquals(
                3,
                stores.progress
                    .fetchEvents()
                    .single()
                    .photoIDs.size,
            )
        }

    @Test
    fun `given photos loading, when the quest is done, then nothing is recorded until they have arrived`() =
        runTest {
            photos.holds = true
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")
            sut.photosPicked(readable(2))
            runCurrent()
            assertTrue(sut.journal.photos.isLoading)

            sut.completeSelectedQuest()
            runCurrent()
            assertTrue(recording.recordedWith.isEmpty())

            photos.release()
            runCurrent()
            assertFalse(sut.journal.photos.isLoading)
            sut.completeSelectedQuest()
            runCurrent()

            assertEquals(
                2,
                recording.journals
                    .single()
                    .second.size,
            )
            assertTrue(photos.reads.none { it.second }, "A quest's photo reads no date (ADR-0101 §1)")
        }

    @Test
    fun `given three picked with one unreadable, when they arrive, then two are added and one is reported`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")
            val files = readable(2) + file("broken")
            sut.photosPicked(files)
            runCurrent()

            assertEquals(2, sut.journal.photos.items.size)
            assertEquals(1, sut.journal.unreadCount)

            sut.removePhoto(
                sut.journal.photos.items[0]
                    .key,
            )
            sut.removePhoto(
                sut.journal.photos.items[0]
                    .key,
            )
            assertEquals(0, sut.journal.unreadCount)
            assertFalse(sut.journal.hasUnsavedChanges, "The unread note alone is no change to lose")
        }

    @Test
    fun `given a pick that throws, when it arrives, then it counts as unread`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")
            val throws = file("throws").also { photos.throwing += it }
            sut.photosPicked(readable(1) + throws)
            runCurrent()

            assertEquals(1, sut.journal.photos.items.size)
            assertEquals(1, sut.journal.unreadCount)
        }

    @Test
    fun `given seven picked with room for five, when read, then only five are read`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")
            sut.photosPicked(readable(7))
            runCurrent()

            assertEquals(5, photos.reads.size)
            assertEquals(5, sut.journal.photos.items.size)
            assertEquals(0, sut.journal.unreadCount)
        }

    @Test
    fun `given a pick loading, when a second is picked, then it waits for the first and the order is kept`() =
        runTest {
            photos.holds = true
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")
            sut.photosPicked(readable(2))
            runCurrent()
            sut.photosPicked(readable(2, first = 3))
            runCurrent()

            assertEquals(4, sut.journal.photos.loadingCount)
            assertEquals(listOf(file("p1")), photos.reads.map { it.first }, "The second batch waits for the first")

            photos.holds = false
            photos.held.forEach { it.complete(Unit) }
            photos.held.clear()
            runCurrent()

            assertEquals(
                listOf(1, 2, 3, 4),
                sut.journal.photos
                    .pickedPhotos()
                    .map { it[0].toInt() },
            )
            assertEquals(0, sut.journal.photos.loadingCount)
        }

    @Test
    fun `given nothing to lose, when dismissed, then the sheet closes without asking`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")
            sut.dismissSheet()
            assertNull(sut.sheet)
        }

    @Test
    fun `given a note, a photo or a load, when dismissed, then it asks and the sheet stays`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            assertAsks(sut) { noteChanged("x") }
            assertAsks(sut) { photosPicked(readable(1)) }
            photos.holds = true
            assertAsks(sut) { photosPicked(readable(1, first = 2)) }
            photos.release()
        }

    /** A sheet changed by [change] asks on a close, and again changes nothing; then it is discarded. */
    private fun TestScope.assertAsks(
        sut: HomeViewModel,
        change: HomeViewModel.() -> Unit,
    ) {
        sut.selectCard("q1")
        sut.change()
        runCurrent()
        sut.dismissSheet()
        assertNotNull(sut.sheet)
        assertTrue(sut.sheet?.discardAsk == DiscardAsk.CLOSE)
        sut.dismissSheet()
        assertTrue(sut.sheet?.discardAsk == DiscardAsk.CLOSE, "Asking again changes nothing")
        sut.discardChanges()
        runCurrent()
    }

    @Test
    fun `given the question, when Keep editing, then it goes and the draft stays`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")
            sut.noteChanged("kept")
            sut.dismissSheet()

            sut.keepEditing()

            assertFalse(sut.sheet?.discardAsk == DiscardAsk.CLOSE)
            assertEquals("kept", sut.journal.note)
        }

    @Test
    fun `given a load under way, when discarded, then the sheet closes, the load is cancelled and writes nowhere`() =
        runTest {
            photos.holds = true
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")
            sut.photosPicked(readable(1))
            runCurrent()
            sut.dismissSheet()

            sut.discardChanges()
            runCurrent()

            assertNull(sut.sheet)
            assertEquals(listOf(file("p1")), photos.cancelled)
            sut.selectCard("b1")
            photos.release()
            runCurrent()
            assertEquals(JournalDraft(), sut.journal, "Another card opens with an empty draft")
        }

    @Test
    fun `given no question, when Discard comes, then nothing closes`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")
            sut.noteChanged("x")
            sut.discardChanges()
            assertNotNull(sut.sheet)
        }

    @Test
    fun `given a sheet saving, when dismissed or discarded, then it neither closes nor asks`() =
        runTest {
            recording.holds = true
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")
            sut.noteChanged("x")
            sut.completeSelectedQuest()
            runCurrent()

            sut.dismissSheet()
            assertFalse(sut.sheet?.discardAsk == DiscardAsk.CLOSE)
            sut.discardChanges()
            assertNotNull(sut.sheet)
            recording.release()
            runCurrent()
        }

    @Test
    fun `given a save that fails, when it ends, then the error and the whole draft stay, and a retry records it`() =
        runTest {
            recording.fails = true
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")
            sut.noteChanged("again")
            sut.photosPicked(readable(2))
            runCurrent()
            val draft = sut.journal

            sut.completeSelectedQuest()
            runCurrent()
            assertEquals(Strings.saveFailed, sut.sheet?.error)
            assertEquals(draft, sut.journal)

            recording.fails = false
            sut.completeSelectedQuest()
            runCurrent()
            assertNull(sut.sheet)
            assertEquals("again" to listOf(listOf<Byte>(1), listOf<Byte>(2)), recording.journals.last())
        }

    @Test
    fun `given a draft and the question, when home reads again, then both stay`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")
            sut.noteChanged("note")
            sut.photosPicked(readable(1))
            runCurrent()
            sut.dismissSheet()
            val before = sut.sheet

            // The picker and the camera stop the screen; coming back reads again.
            sut.screenStopped(false)
            sut.screenStarted()
            runCurrent()
            sut.onForeground()
            runCurrent()

            assertEquals(before, sut.sheet)
        }

    @Test
    fun `given Take a photo, when the camera comes back with one, then it is added, undated`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")
            sut.takePhoto()
            runCurrent()
            val shot = photos.shotsMade.single()
            assertEquals(CameraRequest(shot), sut.journal.camera)

            sut.cameraLaunched()
            assertEquals(CameraRequest(shot, isLaunched = true), sut.journal.camera)
            sut.cameraClosed(saved = true)
            runCurrent()

            assertNull(sut.journal.camera)
            assertEquals(
                listOf<Byte>(42),
                sut.journal.photos
                    .pickedPhotos()
                    .single()
                    .toList(),
            )
            assertNull(
                sut.journal.photos.items
                    .single()
                    .takenAt,
            )
            assertFalse(sut.journal.cameraFailed)
        }

    @Test
    fun `given the camera, when it comes back with nothing, then the shot is discarded and nothing says so`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")
            sut.takePhoto()
            runCurrent()

            sut.cameraClosed(saved = false)
            runCurrent()

            assertEquals(photos.shotsMade, photos.discarded)
            assertEquals(JournalDraft(), sut.journal)
        }

    @Test
    fun `given a shot that can't be read or made, when it ends, then That photo couldn't be kept shows`() =
        runTest {
            photos.cameraBytes = null
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")
            sut.takePhoto()
            runCurrent()
            sut.cameraClosed(saved = true)
            runCurrent()
            assertTrue(sut.journal.cameraFailed)
            assertTrue(sut.journal.photos.isEmpty)
            assertFalse(sut.journal.photos.isLoading)

            photos.shot = null
            sut.takePhoto()
            runCurrent()
            assertTrue(sut.journal.cameraFailed)
            assertNull(sut.journal.camera)
            assertTrue(sut.journal.canRecord, "A shot that couldn't be made leaves the sheet recordable")
        }

    @Test
    fun `given a shot being made, when the quest is done, then nothing is recorded and the shot opens the camera`() =
        runTest {
            photos.shotHolds = true
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")
            sut.noteChanged("first bath")
            sut.takePhoto()
            runCurrent()

            sut.completeSelectedQuest()
            runCurrent()
            assertTrue(recording.recordedWith.isEmpty(), "The save waits for the shot being made")
            assertTrue(sut.journal.isPreparingShot)
            assertFalse(sut.journal.canRecord)

            photos.release()
            runCurrent()
            assertFalse(sut.journal.isPreparingShot)
            assertEquals(CameraRequest(photos.shotsMade.single()), sut.journal.camera)
            assertFalse(sut.loadedState.isSaving)
        }

    @Test
    fun `given the camera out, when the quest is done, then nothing is recorded until it comes back`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")
            sut.takePhoto()
            runCurrent()
            sut.cameraLaunched()
            assertFalse(sut.journal.canRecord)

            sut.completeSelectedQuest()
            runCurrent()
            assertTrue(recording.recordedWith.isEmpty(), "The save waits for an open camera (ADR-0103, D7)")

            sut.cameraClosed(saved = true)
            runCurrent()
            assertTrue(sut.journal.canRecord)
            sut.completeSelectedQuest()
            runCurrent()
            assertEquals(
                1,
                recording.journals
                    .single()
                    .second.size,
            )
        }

    @Test
    fun `given the camera open or a full field, when Take a photo or a pick comes, then nothing happens`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")
            sut.takePhoto()
            sut.takePhoto()
            runCurrent()
            assertEquals(1, photos.shotsMade.size, "A second tap while one is made")
            sut.takePhoto()
            sut.photosPicked(readable(1))
            runCurrent()
            assertEquals(1, photos.shotsMade.size, "A second tap while the camera is out")
            assertTrue(photos.reads.isEmpty())

            sut.cameraClosed(saved = false)
            sut.photosPicked(readable(5, first = 10))
            runCurrent()
            sut.takePhoto()
            runCurrent()
            assertEquals(1, photos.shotsMade.size, "No room at five")
        }

    @Test
    fun `given no camera open, when a result comes, then nothing changes`() =
        runTest {
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")
            sut.cameraClosed(saved = true)
            sut.cameraLaunched()
            runCurrent()
            assertEquals(JournalDraft(), sut.journal)
        }

    @Test
    fun `given a sheet saving, when any journal edit comes, then nothing changes`() =
        runTest {
            recording.holds = true
            val sut = home(stores.overview(), recording = recording, loadPhotos = photos)
            sut.selectCard("q1")
            sut.photosPicked(readable(2))
            runCurrent()
            val key =
                sut.journal.photos.items[1]
                    .key
            sut.completeSelectedQuest()
            runCurrent()
            val before = sut.journal

            sut.noteChanged("late")
            sut.photosPicked(readable(1, first = 9))
            sut.takePhoto()
            sut.makeCover(key)
            sut.removePhoto(key)
            runCurrent()

            assertEquals(before, sut.journal)
            assertTrue(photos.shotsMade.isEmpty())
            recording.release()
            runCurrent()
        }
}
