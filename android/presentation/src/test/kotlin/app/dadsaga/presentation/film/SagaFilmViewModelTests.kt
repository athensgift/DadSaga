package app.dadsaga.presentation.film

import app.dadsaga.application.GetSagaFilmUseCase
import app.dadsaga.application.SagaFilmFixture
import app.dadsaga.application.Soundtrack
import app.dadsaga.application.profile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.SagaPeriod
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The Swift core's `SagaFilmViewModelTests` and `SagaFilmSheetTests`: what the sheet offers (ADR-0037 §4). */
@OptIn(ExperimentalCoroutinesApi::class)
class SagaFilmViewModelTests {
    private val fixture = SagaFilmFixture()
    private val quest = ProgressEvent.Kind.Quest("q1")

    private suspend fun familyWithAQuest() {
        fixture.family()
        fixture.record(quest, months = 1)
    }

    @Test
    fun `given a family on a first birthday, when the sheet opens, then it offers the year, the formats and the music`() =
        runTest {
            familyWithAQuest()

            val setup = filmSheet(fixture).ready

            assertEquals(listOf(fixture.anna.id, fixture.niko.id), setup.children.map { it.id })
            assertEquals(fixture.anna.id, setup.selectedChildID)
            assertEquals("year-1", setup.selectedPeriodID)
            assertTrue("everything" in setup.periods.map { it.id })
            assertEquals(listOf(SagaFilmFormat.VERTICAL, SagaFilmFormat.WIDE), setup.formats.map { it.id })
            assertEquals(
                listOf(R.drawable.symbol_crop_portrait, R.drawable.symbol_crop_landscape),
                setup.formats.map { it.icon },
            )
            assertEquals(SagaFilmFormat.VERTICAL, setup.selectedFormat)
            assertEquals(listOf("theme", "lullaby"), setup.music.choices.map { it.id })
            assertEquals("theme", setup.music.selectedID)
            assertFalse(setup.music.isPlaying)
            assertEquals(Strings.listenToTheMusic, setup.music.actionTitle)
            assertTrue(setup.showsDates)
            assertEquals(Strings.makeTheFilm, setup.makeTitle)
            assertNull(setup.emptyMessage)
            assertNull(setup.notice)
            // Android's own words: made on this phone, saved to the gallery.
            assertEquals(Strings.filmKeepingNote, setup.note)
        }

    @Test
    fun `given one child, when the sheet opens, then there is no child to choose`() =
        runTest {
            fixture.profiles.seed(profile(listOf(fixture.anna)))
            fixture.record(quest, months = 1)

            assertTrue(filmSheet(fixture).ready.children.isEmpty())
        }

    @Test
    fun `given nothing captured, when the sheet opens, then it says what will show and offers no film`() =
        runTest {
            fixture.family()

            val setup = filmSheet(fixture).ready

            assertNull(setup.makeTitle)
            assertEquals(Strings.filmEmpty, setup.emptyMessage)
        }

    @Test
    fun `given no bundled music, when the sheet opens, then the film is unavailable, and "Try again" reads again`() =
        runTest {
            familyWithAQuest()
            var tracks = emptyList<Soundtrack>()
            val getFilm =
                GetSagaFilmUseCase { childID, period, date ->
                    fixture.sut(soundtracks = tracks).execute(childID, period, date)
                }
            val sut = filmSheet(fixture, getFilm = getFilm)

            assertEquals(
                SagaFilmViewState.Unavailable(SagaFilmNotice(Strings.theFilmCantBeMade, Strings.tryAgain)),
                sut.state.value,
            )

            tracks = listOf(SagaFilmFixture.music)
            sut.reload()
            runCurrent()

            assertEquals("theme", sut.ready.music.selectedID)
        }

    @Test
    fun `given no family, when the sheet opens, then the film is unavailable`() =
        runTest {
            assertTrue(filmSheet(fixture).state.value is SagaFilmViewState.Unavailable)
        }

    @Test
    fun `given the choices, when the other child is chosen, then that child's film is shown`() =
        runTest {
            familyWithAQuest()
            val sut = filmSheet(fixture)

            sut.selectChild(fixture.niko.id)
            runCurrent()

            assertEquals(fixture.niko.id, sut.ready.selectedChildID)
        }

    @Test
    fun `given two periods asked for, when they answer out of order, then the newest is the one shown`() =
        runTest {
            familyWithAQuest()
            val getFilm = GatedGetSagaFilm(fixture.sut())
            val sut = filmSheet(fixture, getFilm = getFilm)
            val others = sut.ready.periods.map { it.id } - "year-1"
            getFilm.holds = true

            sut.selectPeriod(others[0])
            runCurrent()
            sut.selectPeriod(others[1])
            runCurrent()
            getFilm.release(1)
            runCurrent()
            getFilm.release(0)
            runCurrent()

            assertEquals(others[1], sut.ready.selectedPeriodID)
        }

    @Test
    fun `given a format chosen, then the choices show it, and the film is made in it`() =
        runTest {
            familyWithAQuest()
            val renderer = FakeSagaFilmRendering()
            val sut = filmSheet(fixture, renderer = renderer)

            sut.selectFormat(SagaFilmFormat.WIDE)
            assertEquals(SagaFilmFormat.WIDE, sut.ready.selectedFormat)
            sut.makeFilm(reduceMotion = true)
            runCurrent()

            assertEquals(SagaFilmFormat.WIDE, renderer.scripts.single().format)
            assertTrue(renderer.scripts.single().reduceMotion)
        }

    @Test
    fun `given the dates turned off, then the next sheet remembers it, and the film shows none`() =
        runTest {
            familyWithAQuest()
            val renderer = FakeSagaFilmRendering()
            val sut = filmSheet(fixture, renderer = renderer)

            sut.setShowsDates(false)?.join()
            assertFalse(sut.ready.showsDates)
            assertFalse(filmSheet(fixture).ready.showsDates)

            // Another period keeps the sheet's own choice.
            sut.selectPeriod("everything")
            runCurrent()
            assertFalse(sut.ready.showsDates)
        }

    @Test
    fun `given the choices, when the same choice is made again, then nothing is saved`() =
        runTest {
            familyWithAQuest()
            val sut = filmSheet(fixture)

            assertNull(sut.setShowsDates(true))
            assertNull(sut.selectMusic("theme"))
            assertNull(sut.selectChild(fixture.anna.id))
            assertNull(sut.selectPeriod("year-1"))
        }

    @Test
    fun `given a period that hasn't something to show, then it is still in the list it is chosen from`() =
        runTest {
            familyWithAQuest()
            val sut = filmSheet(fixture, request = SagaFilmRequest(fixture.anna.id, SagaPeriod.World("w3")))

            assertTrue(sut.ready.selectedPeriodID in sut.ready.periods.map { it.id })
        }
}
