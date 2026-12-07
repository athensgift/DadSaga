package app.dadsaga.presentation.shared

import app.dadsaga.application.PickedFile
import app.dadsaga.presentation.home.FakeLoadPhotos
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

/** A journal's note and photos, edited for whichever view model holds the draft (ADR-0103 §9, ADR-0105 §4). */
@OptIn(ExperimentalCoroutinesApi::class)
class JournalWorkTests {
    private val photos = FakeLoadPhotos()

    /** A host holding a plain draft, as a view model holds its sheet's or editor's. */
    private class Draft : JournalWork.Host {
        var draft: JournalDraft? = JournalDraft()
        var editable = true
        var readsDate = false

        override fun journal() = draft

        override fun isEditable() = editable

        override fun readsTakenDate() = readsDate

        override fun update(change: (JournalDraft) -> JournalDraft) {
            draft = draft?.let(change)
        }
    }

    private val host = Draft()

    private fun TestScope.work() = JournalWork(photos, backgroundScope, host)

    private fun file(name: String) = PickedFile("content://picker/$name")

    private fun readable(vararg names: String) = names.map(::file).onEach { photos.bytes[it] = byteArrayOf(1) }

    private val draft: JournalDraft get() = checkNotNull(host.draft)

    @Test
    fun `given picked photos, when read, then each is read in order and those that can't be are counted`() =
        runTest {
            val sut = work()
            val files = readable("a", "b") + file("gone")

            sut.photosPicked(files)
            assertEquals(3, draft.photos.loadingCount)
            runCurrent()

            assertEquals(files, photos.reads.map { it.first })
            assertEquals(2, draft.photos.items.size)
            assertEquals(1, draft.unreadCount)
            assertFalse(draft.photos.isLoading)
        }

    @Test
    fun `given a batch on its way, when a second is picked, then it waits for the first`() =
        runTest {
            val sut = work()
            photos.holds = true
            val first = readable("a")
            val second = readable("b")

            sut.photosPicked(first)
            runCurrent()
            sut.photosPicked(second)
            runCurrent()
            assertEquals(first, photos.reads.map { it.first })

            photos.release()
            runCurrent()
            photos.release()
            runCurrent()
            assertEquals(first + second, photos.finished)
            assertEquals(2, draft.photos.items.size)
        }

    @Test
    fun `given a load on its way, when the draft ends, then its late finish reaches nothing`() =
        runTest {
            val sut = work()
            photos.holds = true
            sut.photosPicked(readable("a"))
            runCurrent()

            sut.end()
            host.draft = JournalDraft()
            photos.release()
            runCurrent()

            assertEquals(file("a"), photos.cancelled.single())
            assertEquals(JournalDraft(), draft)
        }

    @Test
    fun `given the camera, when it comes back with a shot, then the shot becomes a photo, never dated`() =
        runTest {
            val sut = work()
            sut.takePhoto()
            runCurrent()
            val shot = checkNotNull(draft.camera).shot

            sut.cameraLaunched()
            assertTrue(checkNotNull(draft.camera).isLaunched)
            sut.cameraClosed(saved = true)
            runCurrent()

            assertNull(draft.camera)
            assertNull(
                draft.photos.items
                    .single()
                    .takenAt,
            )
            assertEquals(emptyList<Any>(), photos.discarded)
            assertEquals(photos.shotsMade.single(), shot)
        }

    @Test
    fun `given the camera, when it comes back with nothing, then the shot is discarded and nothing is said`() =
        runTest {
            val sut = work()
            sut.takePhoto()
            runCurrent()

            sut.cameraClosed(saved = false)
            runCurrent()

            assertNull(draft.camera)
            assertTrue(draft.photos.isEmpty)
            assertFalse(draft.cameraFailed)
            assertEquals(photos.shotsMade, photos.discarded)
        }

    @Test
    fun `given a draft that may not change, when edited, then nothing changes, but the camera's reports still count`() =
        runTest {
            val sut = work()
            sut.takePhoto()
            runCurrent()
            host.editable = false
            val before = draft

            sut.noteChanged("νέο")
            sut.photosPicked(readable("a"))
            sut.takePhoto()
            sut.makeCover("x")
            sut.removePhoto("x")
            runCurrent()
            assertEquals(before, draft)
            assertTrue(photos.reads.isEmpty())

            sut.cameraLaunched()
            sut.cameraClosed(saved = true)
            runCurrent()
            assertEquals(1, draft.photos.items.size)
        }

    @Test
    fun `given more photos than room, when picked, then only as many as fit are read`() =
        runTest {
            val sut = work()
            val files = readable(*Array(PhotoDrafts.LIMIT + 2) { "p$it" })

            sut.photosPicked(files)
            runCurrent()

            assertEquals(files.take(PhotoDrafts.LIMIT), photos.reads.map { it.first })
            assertTrue(draft.photos.isFull)
        }

    @Test
    fun `given a host that reads taken dates, when photos are picked, then their dates are asked for`() =
        runTest {
            val sut = work()
            host.readsDate = true
            val dated = readable("a").single()
            photos.takenDates[dated] = Instant.ofEpochSecond(1_000)

            sut.photosPicked(listOf(dated))
            runCurrent()

            assertEquals(listOf(dated to true), photos.reads)
            assertEquals(
                Instant.ofEpochSecond(1_000),
                draft.photos.items
                    .single()
                    .takenAt,
            )
        }

    @Test
    fun `given the same note again, when reported, then the draft doesn't change`() =
        runTest {
            val sut = work()
            sut.noteChanged("")
            assertEquals(JournalDraft(), draft)
            sut.noteChanged("μια μέρα")
            assertEquals("μια μέρα", draft.note)
        }
}
