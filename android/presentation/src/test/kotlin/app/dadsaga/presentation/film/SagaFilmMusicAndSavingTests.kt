package app.dadsaga.presentation.film

import app.dadsaga.application.SagaFilmFixture
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.localization.Strings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * The Swift core's `SagaFilmMusicTests` (ADR-0046 §2–§4), and Android's saving to the gallery (ADR-0123 §6), which
 * iOS leaves to its share sheet.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SagaFilmMusicAndSavingTests {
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
        renderer.finish(File("Άννα – DadSaga.mp4"))
        runCurrent()
        return sut
    }

    @Test
    fun `given the choices, when the dad listens, then the chosen track plays until it ends`() =
        runTest {
            val sut = sheet()

            sut.listenToMusic()
            runCurrent()
            assertEquals(listOf("theme"), previewer.played)
            assertTrue(sut.ready.music.isPlaying)
            assertEquals(Strings.stopTheMusic, sut.ready.music.actionTitle)

            previewer.end()
            runCurrent()
            assertFalse(sut.ready.music.isPlaying)
        }

    @Test
    fun `given a track playing, when another is chosen, then it plays from its start, and the choice is remembered`() =
        runTest {
            val sut = sheet()
            sut.listenToMusic()
            runCurrent()

            sut.selectMusic("lullaby")?.join()

            assertEquals(listOf("theme", "lullaby"), previewer.played)
            assertEquals(1, previewer.stopped)
            assertEquals("lullaby", sut.ready.music.selectedID)
            assertEquals("lullaby", fixture.choices.soundtrackID())
            // The next sheet opens on it.
            assertEquals("lullaby", filmSheet(fixture).ready.music.selectedID)
        }

    @Test
    fun `given nothing playing, when a track is chosen, then nothing starts playing`() =
        runTest {
            val sut = sheet()

            sut.selectMusic("lullaby")?.join()

            assertTrue(previewer.played.isEmpty())
            assertFalse(sut.ready.music.isPlaying)
        }

    @Test
    fun `given dates and music chosen one after another, then both are kept, the newest last`() =
        runTest {
            val sut = sheet()

            sut.setShowsDates(false)
            sut.selectMusic("lullaby")
            sut.setShowsDates(true)?.join()

            assertTrue(fixture.choices.showsDates())
            assertEquals("lullaby", fixture.choices.soundtrackID())
        }

    @Test
    fun `given a track playing, when the film is made, the app leaves or the sheet closes, then it stops`() =
        runTest {
            val sut = sheet()
            sut.listenToMusic()
            runCurrent()
            sut.makeFilm(reduceMotion = false)
            runCurrent()
            assertEquals(1, previewer.stopped)
            sut.cancel()
            runCurrent()

            sut.listenToMusic()
            runCurrent()
            sut.appWentToBackground()
            runCurrent()
            assertEquals(2, previewer.stopped)
            assertFalse(sut.ready.music.isPlaying)

            sut.listenToMusic()
            runCurrent()
            sut.close()
            assertEquals(3, previewer.stopped)
        }

    @Test
    fun `given a notice, when the dad listens, then it stays, and goes once he chooses`() =
        runTest {
            val sut = sheet()
            sut.makeFilm(reduceMotion = false)
            runCurrent()
            sut.appWentToBackground()
            runCurrent()

            sut.listenToMusic()
            runCurrent()
            assertEquals(Strings.filmInterrupted, sut.ready.notice)

            sut.selectMusic("lullaby")
            assertNull(sut.ready.notice)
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
            assertEquals(listOf(File("Άννα – DadSaga.mp4") to "Άννα – DadSaga"), saver.saved)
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
    fun `given a save under way, when "Make another" or the sheet closes, then the save stops first`() =
        runTest {
            val sut = madeSheet()
            sut.saveToGallery()
            runCurrent()

            sut.makeAnother()
            runCurrent()

            assertEquals(1, saver.cancels)
            assertEquals(1, renderer.discards)
            assertTrue(sut.state.value is SagaFilmViewState.Ready)
        }
}
