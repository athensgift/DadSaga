package app.dadsaga.presentation.film

import app.dadsaga.application.ChooseSagaFilmPhotosUseCase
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
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.io.IOException
import java.time.Duration

/** The Swift core's `SagaFilmMakingTests`: making, cancelling, failing, leaving the app (ADR-0036 §10, ADR-0123 §8). */
@OptIn(ExperimentalCoroutinesApi::class)
class SagaFilmMakingTests {
    private val fixture = SagaFilmFixture()
    private val renderer = FakeSagaFilmRendering()
    private val clock = FilmClock(fixture.date(months = 12))

    private suspend fun TestScope.sheet(
        choosePhotos: ChooseSagaFilmPhotosUseCase = ChooseSagaFilmPhotosUseCase { it },
    ): SagaFilmViewModel {
        fixture.family()
        fixture.record(ProgressEvent.Kind.Quest("q1"), months = 1)
        return filmSheet(fixture, renderer = renderer, clock = clock, choosePhotos = choosePhotos)
    }

    private fun TestScope.make(sut: SagaFilmViewModel) {
        sut.makeFilm(reduceMotion = false)
        runCurrent()
    }

    @Test
    fun `given a film being made, then its progress only rises, and the made film holds its file and name`() =
        runTest {
            val sut = sheet()
            make(sut)
            assertEquals(0.0, sut.making.progress)
            assertEquals(Strings.makingYourFilm, sut.making.title)
            assertEquals(Strings.keepOpenWhileFilmMade, sut.making.note)

            renderer.report(0.4)
            renderer.report(0.2)
            assertEquals(0.4, sut.making.progress)
            renderer.report(1.5)
            assertEquals(1.0, sut.making.progress)

            val file = File("DadSaga-Anna.mp4")
            renderer.finish(file)
            runCurrent()

            assertEquals(file, sut.made.file)
            assertEquals("DadSaga-Anna", sut.made.title)
            assertEquals(SagaFilmFormat.VERTICAL, sut.made.format)
            assertEquals(SagaFilmSave.Idle, sut.made.save)
            assertEquals(Strings.shareTheFilm, sut.made.shareTitle)
            assertEquals(Strings.saveToGallery, sut.made.saveTitle)
            assertEquals(Strings.makeAnother, sut.made.anotherTitle)
        }

    @Test
    fun `given a film being made, when cancelled, then the choices come back without a word`() =
        runTest {
            val sut = sheet()
            make(sut)

            sut.cancel()
            runCurrent()

            assertNull(sut.ready.notice)
            assertEquals(1, renderer.cancels)
        }

    @Test
    fun `given a film being made, when the app leaves the screen, then it stops and the choices say why`() =
        runTest {
            val sut = sheet()
            make(sut)

            sut.appWentToBackground()
            runCurrent()

            assertEquals(Strings.filmInterrupted, sut.ready.notice)
            assertEquals(Strings.makeItAgain, sut.ready.makeTitle)
        }

    @Test
    fun `given a film that failed, then the choices say so, and the app leaving soon after explains it`() =
        runTest {
            val sut = sheet()
            make(sut)
            renderer.fail(IOException("the encoder stopped"))
            runCurrent()
            assertEquals(Strings.filmFailed, sut.ready.notice)
            assertEquals(Strings.makeItAgain, sut.ready.makeTitle)

            clock.now = clock.now.plus(Duration.ofSeconds(2))
            sut.appWentToBackground()

            assertEquals(Strings.filmInterrupted, sut.ready.notice)
        }

    @Test
    fun `given a film that failed a while ago, when the app leaves, then the notice stays the failure's`() =
        runTest {
            val sut = sheet()
            make(sut)
            renderer.fail(IOException("the encoder stopped"))
            runCurrent()

            clock.now = clock.now.plus(Duration.ofSeconds(4))
            sut.appWentToBackground()

            assertEquals(Strings.filmFailed, sut.ready.notice)
        }

    @Test
    fun `given a full disk, then the choices say so, also after leaving the app`() =
        runTest {
            val sut = sheet()
            make(sut)
            renderer.fail(SagaFilmRenderException.NotEnoughSpace(IOException("ENOSPC")))
            runCurrent()
            assertEquals(Strings.notEnoughSpace, sut.ready.notice)

            sut.appWentToBackground()

            assertEquals(Strings.notEnoughSpace, sut.ready.notice)
        }

    @Test
    fun `given a failure, when another choice is made, then the notice goes`() =
        runTest {
            val sut = sheet()
            make(sut)
            renderer.fail(IOException("the encoder stopped"))
            runCurrent()

            sut.selectFormat(SagaFilmFormat.WIDE)

            assertNull(sut.ready.notice)
            assertEquals(Strings.makeTheFilm, sut.ready.makeTitle)
        }

    @Test
    fun `given photos that can't be read, when nothing is left to show, then the film can't be made`() =
        runTest {
            // Νίκος did nothing: his film is what is left once Άννα's photos are left out.
            val sut =
                sheet(
                    choosePhotos = {
                        checkNotNull(fixture.sut().execute(fixture.niko.id, null, fixture.date(months = 12)))
                    },
                )
            make(sut)

            assertEquals(Strings.theFilmCantBeMade, sut.ready.notice)
            assertTrue(renderer.scripts.isEmpty())
        }

    @Test
    fun `given the photos still being chosen, when cancelled, then the renderer never starts`() =
        runTest {
            val choosing = CompletableDeferred<Unit>()
            val sut =
                sheet(
                    choosePhotos = { film ->
                        choosing.await()
                        film
                    },
                )
            make(sut)

            sut.cancel()
            runCurrent()

            assertTrue(renderer.scripts.isEmpty())
            assertNull(sut.ready.notice)
        }

    @Test
    fun `given a made film, when the sheet appears again from under the share sheet, then nothing changes`() =
        runTest {
            val sut = sheet()
            make(sut)
            renderer.finish()
            runCurrent()

            assertNull(sut.onAppear())
            assertTrue(sut.state.value is SagaFilmViewState.Made)
        }

    @Test
    fun `given a made film, when "Make another", then the film is deleted and the choices come back`() =
        runTest {
            val sut = sheet()
            make(sut)
            renderer.finish()
            runCurrent()

            sut.makeAnother()
            runCurrent()

            assertTrue(renderer.films.isEmpty())
            assertNull(sut.ready.notice)
        }

    @Test
    fun `given a film being made, when the sheet closes, then the film stops and none is left`() =
        runTest {
            val sut = sheet()
            make(sut)

            sut.close()

            assertEquals(1, renderer.cancels)
            assertTrue(renderer.films.isEmpty())
            assertNull(sut.ready.notice)
            // Progress that comes late, from a film already stopped, shows nothing.
            assertTrue(sut.state.value is SagaFilmViewState.Ready)
        }

    @Test
    fun `given a period still loading, when the film is made, then it is the film on screen, and isn't interrupted`() =
        runTest {
            fixture.family()
            fixture.record(ProgressEvent.Kind.Quest("q1"), months = 1)
            val getFilm = GatedGetSagaFilm(fixture.sut())
            val sut = filmSheet(fixture, renderer = renderer, clock = clock, getFilm = getFilm)
            getFilm.holds = true
            sut.selectPeriod("everything")
            runCurrent()

            make(sut)
            getFilm.release(0)
            runCurrent()

            assertTrue(sut.state.value is SagaFilmViewState.Making)
            renderer.finish()
            runCurrent()
            assertEquals("DadSaga-Anna", sut.made.title)
            assertEquals(1, renderer.scripts.size)
        }

    @Test
    fun `given the choices with no notice, when the app leaves, then nothing changes`() =
        runTest {
            val sut = sheet()
            val before = sut.ready

            sut.appWentToBackground()

            assertEquals(before, sut.ready)
        }

    @Test
    fun `given a made film, when the sheet closes, then it is deleted`() =
        runTest {
            val sut = sheet()
            make(sut)
            renderer.finish()
            runCurrent()

            sut.close()

            assertTrue(renderer.films.isEmpty())
        }

    @Test
    fun `given a film finished too late for its cancel, when the sheet closes, then its file is gone`() =
        runTest {
            val sut = sheet()
            renderer.finishesDespiteCancel = true
            make(sut)

            sut.cancel()
            renderer.finish()
            runCurrent()
            assertTrue(sut.state.value is SagaFilmViewState.Ready)
            assertEquals(1, renderer.films.size)
            sut.close()

            assertTrue(renderer.films.isEmpty())
        }

    @Test
    fun `given a film finished too late for its cancel, when another is made, then only the new one is left`() =
        runTest {
            val sut = sheet()
            renderer.finishesDespiteCancel = true
            make(sut)
            sut.cancel()
            renderer.finish(File("late/DadSaga-Anna.mp4"))
            runCurrent()

            make(sut)
            renderer.finish(File("new/DadSaga-Anna.mp4"))
            runCurrent()

            assertEquals(listOf(File("new/DadSaga-Anna.mp4")), renderer.films)
            assertEquals(File("new/DadSaga-Anna.mp4"), sut.made.file)
        }

    @Test
    fun `given a film finished as the sheet closes, when close returns, then its file is gone`() =
        runTest {
            val sut = sheet()
            renderer.finishesDespiteCancel = true
            make(sut)

            val closing = backgroundScope.launch { sut.close() }
            runCurrent()
            renderer.finish()
            closing.join()

            assertTrue(renderer.films.isEmpty())
        }
}
