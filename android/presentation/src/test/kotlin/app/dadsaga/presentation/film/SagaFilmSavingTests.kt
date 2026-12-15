package app.dadsaga.presentation.film

import app.dadsaga.application.SagaFilmFixture
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.localization.Strings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/** Android's own: saving a made film to the gallery (ADR-0123 §6), which iOS leaves to its share sheet. */
@OptIn(ExperimentalCoroutinesApi::class)
class SagaFilmSavingTests {
    private val fixture = SagaFilmFixture()
    private val renderer = FakeSagaFilmRendering()
    private val previewer = FakeMusicPreviewing()
    private val saver = FakeFilmSaving()

    private suspend fun TestScope.sheet(): SagaFilmViewModel {
        fixture.family()
        fixture.record(ProgressEvent.Kind.Quest("q1"), months = 1)
        return filmSheet(fixture, renderer = renderer, previewer = previewer, saver = saver)
    }

    private suspend fun TestScope.madeSheet(): SagaFilmViewModel {
        val sut = sheet()
        sut.makeFilm(reduceMotion = false)
        runCurrent()
        renderer.finish(File("DadSaga-Anna.mp4"))
        runCurrent()
        return sut
    }

    @Test
    fun `given a made film, when saved to the gallery, then it says so under its name`() =
        runTest {
            val sut = madeSheet()

            sut.saveToGallery()
            runCurrent()
            assertEquals(SagaFilmSave.Saving, sut.made.save)
            // A second tap while it saves does nothing.
            assertNull(sut.saveToGallery())

            saver.end(SagaFilmSaveResult.SAVED)
            runCurrent()

            assertEquals(SagaFilmSave.Saved(Strings.filmSaved), sut.made.save)
            assertEquals(listOf(File("DadSaga-Anna.mp4") to "DadSaga-Anna"), saver.saved)
            assertNull(sut.saveToGallery())
        }

    @Test
    fun `given a full disk, when saved, then it says so, and the dad can try again`() =
        runTest {
            val sut = madeSheet()
            sut.saveToGallery()
            runCurrent()

            saver.end(SagaFilmSaveResult.NOT_ENOUGH_SPACE)
            runCurrent()
            assertEquals(SagaFilmSave.Failed(Strings.notEnoughSpace), sut.made.save)

            sut.saveToGallery()
            runCurrent()
            saver.end(SagaFilmSaveResult.FAILED)
            runCurrent()
            assertEquals(SagaFilmSave.Failed(Strings.filmSaveFailed), sut.made.save)
        }

    @Test
    fun `given a save under way, when "Make another", then the save ends before the film is deleted`() =
        runTest {
            val sut = madeSheet()
            sut.saveToGallery()
            runCurrent()

            sut.makeAnother()
            runCurrent()
            assertEquals(1, renderer.films.size)

            saver.end(SagaFilmSaveResult.SAVED)
            runCurrent()

            assertEquals(0, saver.cancels)
            assertTrue(renderer.films.isEmpty())
            assertTrue(sut.state.value is SagaFilmViewState.Ready)
        }

    @Test
    fun `given a save under way, when the sheet closes, then the save ends before the film is deleted`() =
        runTest {
            val sut = madeSheet()
            sut.saveToGallery()
            runCurrent()

            val closing = backgroundScope.launch { sut.close() }
            runCurrent()
            assertEquals(1, renderer.films.size)

            saver.end(SagaFilmSaveResult.SAVED)
            closing.join()

            assertEquals(0, saver.cancels)
            assertTrue(renderer.films.isEmpty())
        }

    @Test
    fun `given "Make another" waiting for a save, when the sheet closes, then the save and the film go first`() =
        runTest {
            val sut = madeSheet()
            sut.saveToGallery()
            sut.makeAnother()
            runCurrent()

            val closing = backgroundScope.launch { sut.close() }
            runCurrent()
            assertEquals(1, renderer.films.size)

            val deleting = CompletableDeferred<Unit>().also { renderer.deleting = it }
            saver.end(SagaFilmSaveResult.SAVED)
            runCurrent()
            // "Make another" deletes the film: the close waits for that too.
            assertTrue(closing.isActive)
            deleting.complete(Unit)
            closing.join()

            assertEquals(0, saver.cancels)
            assertTrue(renderer.films.isEmpty())
        }

    @Test
    fun `given "Make another" waiting for a save, when tapped again, then it waits with the first`() =
        runTest {
            val sut = madeSheet()
            sut.saveToGallery()
            val first = sut.makeAnother()
            runCurrent()

            val second = sut.makeAnother()
            runCurrent()

            assertSame(first, second)
            assertEquals(1, renderer.films.size)
            saver.end(SagaFilmSaveResult.SAVED)
            runCurrent()
            assertEquals(0, saver.cancels)
            assertTrue(renderer.films.isEmpty())
        }
}
