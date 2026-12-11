package app.dadsaga.presentation.timeline

import app.dadsaga.localization.Strings
import app.dadsaga.presentation.film.SagaFilmOpening
import app.dadsaga.presentation.film.SagaFilmRequest
import app.dadsaga.presentation.home.HomeStub
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** "Make a film" on the timeline, iOS's toolbar button (ADR-0037 §6, ADR-0123 §9). */
@OptIn(ExperimentalCoroutinesApi::class)
class TimelineFilmTests {
    private val opened = mutableListOf<SagaFilmRequest>()
    private val openFilm = SagaFilmOpening { opened += it }

    @Test
    fun `given entries, when shown, then "Make a film" opens the first child's film`() =
        runTest {
            val sut = timeline(TimelineRig(HomeStub.family, TimelineStub.familyEvents), openFilm = openFilm)

            assertEquals(Strings.makeAFilm, sut.content.filmTitle)
            sut.makeFilm()

            assertEquals(listOf(SagaFilmRequest(childID = null)), opened)
        }

    @Test
    fun `given the timeline filtered to a child, when "Make a film", then that child's film opens`() =
        runTest {
            val sut = timeline(TimelineRig(HomeStub.family, TimelineStub.familyEvents), openFilm = openFilm)

            sut.select(HomeStub.eleni.id)
            sut.makeFilm()

            assertEquals(listOf(SagaFilmRequest(childID = HomeStub.eleni.id)), opened)
        }

    @Test
    fun `given nothing captured, then there is no film to make`() =
        runTest {
            val sut = timeline(TimelineRig(HomeStub.family, emptyList()), openFilm = openFilm)

            assertNull(sut.content.filmTitle)
            sut.makeFilm()

            assertTrue(opened.isEmpty())
        }
}
