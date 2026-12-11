package app.dadsaga.presentation.film

import app.dadsaga.application.SagaFilmFixture
import app.dadsaga.domain.ProgressEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.ZoneOffset

/** Android's own: the one film sheet the root draws, opened by home and the timeline (ADR-0123 §1). */
@OptIn(ExperimentalCoroutinesApi::class)
class SagaFilmSheetHostTests {
    private val fixture = SagaFilmFixture()
    private val renderer = FakeSagaFilmRendering()
    private val requests = mutableListOf<SagaFilmRequest>()

    private suspend fun TestScope.host(): SagaFilmSheetHost {
        fixture.family()
        fixture.record(ProgressEvent.Kind.Quest("q1"), months = 1)
        val scope =
            CoroutineScope(backgroundScope.coroutineContext + SupervisorJob(backgroundScope.coroutineContext.job))
        return SagaFilmSheetHost(
            makeViewModel = { request ->
                requests += request
                SagaFilmViewModel(
                    request,
                    SagaFilmUseCases(fixture.sut(), {}, {}, { it }),
                    renderer,
                    FakeMusicPreviewing(),
                    FakeFilmSaving(),
                    zone = { ZoneOffset.UTC },
                    now = { fixture.date(months = 12) },
                    scope = CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext.job)),
                )
            },
            filmUri = { error("Nothing is shared here.") },
            scope = scope,
        )
    }

    @Test
    fun `given no sheet, when a film is asked for, then the sheet opens on it`() =
        runTest {
            val host = host()
            val request = SagaFilmRequest(childID = fixture.niko.id)

            host.open(request)

            assertEquals(listOf(request), requests)
            assertEquals(1, host.sheet.value?.id)
        }

    @Test
    fun `given a sheet making a film, when another film is asked for, then the first stops and a new sheet opens`() =
        runTest {
            val host = host()
            host.open(SagaFilmRequest())
            val first = checkNotNull(host.sheet.value).viewModel
            first.onAppear()
            runCurrent()
            first.makeFilm(reduceMotion = false)
            runCurrent()

            host.open(SagaFilmRequest(childID = fixture.niko.id))
            runCurrent()

            assertEquals(1, renderer.cancels)
            assertEquals(1, renderer.discards)
            assertEquals(2, host.sheet.value?.id)
            assertNotSame(first, host.sheet.value?.viewModel)
        }

    @Test
    fun `given a sheet, when closed, then it goes at once, and its film stops and is deleted after`() =
        runTest {
            val host = host()
            host.open(SagaFilmRequest())
            val sheet = checkNotNull(host.sheet.value).viewModel
            sheet.onAppear()
            runCurrent()
            sheet.makeFilm(reduceMotion = false)
            runCurrent()

            val cleanUp = host.close()
            // Gone from the screen at once; the film stops and is deleted after.
            assertNull(host.sheet.value)
            runCurrent()

            assertTrue(checkNotNull(cleanUp).isCompleted)
            assertEquals(1, renderer.cancels)
            assertEquals(1, renderer.discards)
        }

    @Test
    fun `given a sheet making a film, when the app leaves the screen, then its film stops`() =
        runTest {
            val host = host()
            host.open(SagaFilmRequest())
            val sheet = checkNotNull(host.sheet.value).viewModel
            sheet.onAppear()
            runCurrent()
            sheet.makeFilm(reduceMotion = false)
            runCurrent()

            host.appWentToBackground()
            runCurrent()

            assertEquals(1, renderer.cancels)
            assertTrue(sheet.state.value is SagaFilmViewState.Ready)
        }

    @Test
    fun `given no sheet, when closed, then nothing happens`() =
        runTest {
            assertNull(host().close())
        }
}
