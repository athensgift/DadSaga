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

/** The Swift core's `SagaFilmMusicTests`: choosing and hearing the film's music (ADR-0046 §2–§4). */
@OptIn(ExperimentalCoroutinesApi::class)
class SagaFilmMusicTests {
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
    fun `given a track that isn't bundled, when chosen, then nothing changes`() =
        runTest {
            val sut = sheet()

            assertNull(sut.selectMusic("not-bundled"))
            assertEquals("theme", sut.ready.music.selectedID)
        }

    @Test
    fun `given a preview stopped and another started, when the first ends late, then the second still plays`() =
        runTest {
            previewer.returnsOnCancel = true
            val sut = sheet()
            sut.listenToMusic()
            runCurrent()
            sut.stopMusic()
            sut.listenToMusic()
            runCurrent()

            assertTrue(sut.ready.music.isPlaying)
            assertEquals(listOf("theme", "theme"), previewer.played)
        }

    @Test
    fun `given a track playing, when another child's film can't be read, then the music stops`() =
        runTest {
            fixture.family()
            fixture.record(ProgressEvent.Kind.Quest("q1"), months = 1)
            var reads = 0
            val base = fixture.sut()
            val sut =
                filmSheet(
                    fixture,
                    previewer = previewer,
                    getFilm = { childID, period, date ->
                        if (reads++ ==
                            0
                        ) {
                            base.execute(childID, period, date)
                        } else {
                            null
                        }
                    },
                )
            sut.listenToMusic()
            runCurrent()

            sut.selectChild(fixture.niko.id)
            runCurrent()

            assertTrue(sut.state.value is SagaFilmViewState.Unavailable)
            assertEquals(1, previewer.stopped)
        }
}
