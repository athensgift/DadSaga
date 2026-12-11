package app.dadsaga.presentation.home

import app.dadsaga.application.AnswerSagaOfferUseCase
import app.dadsaga.domain.Child
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.SagaPeriod
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.film.SagaFilmOpening
import app.dadsaga.presentation.film.SagaFilmRequest
import app.dadsaga.presentation.onboarding.childScope
import app.dadsaga.presentation.reminder.FakeReminder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration

/** The Swift core's `HomeSagaOfferTests`: home's one calm film offer (ADR-0037 §5, ADR-0006, ADR-0123 §9). */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeSagaOfferTests {
    /** A child who turns one today, with an entry from her first year: home's query offers her film (ADR-0037 §5). */
    private val baby = Child(name = "Άννα", birthDay = HomeStub.todayDay.addingMonths(-12))
    private val stores =
        HomeStores(
            HomeStub.family.copy(children = listOf(baby)),
            events =
                listOf(
                    HomeStub.entry(ProgressEvent.Kind.Quest("q1"), baby, HomeStub.today.minus(Duration.ofDays(90))),
                ),
        )
    private val answered = mutableListOf<String>()
    private val opened = mutableListOf<SagaFilmRequest>()
    private val shown = MutableStateFlow(true)
    private val overview = stores.overview()

    private fun TestScope.sut(reminder: FakeReminder = FakeReminder()): HomeViewModel =
        home(
            overview,
            shown,
            reminder = reminder.useCases(childScope()),
            answerSagaOffer = AnswerSagaOfferUseCase { answered += it },
            openFilm = SagaFilmOpening { opened += it },
        ).also {
            // Her first quest brought a title: its card comes first, and the film's offer waits behind it.
            assertNull(it.loadedState.sagaOffer)
            it.closeTitleCard()
            runCurrent()
        }

    private fun TestScope.reload(sut: HomeViewModel) {
        sut.onForeground()
        runCurrent()
    }

    @Test
    fun `given no occasion, when home opens, then there is no film offer`() =
        runTest {
            val sut =
                home(HomeStores(HomeStub.profile).overview(), shown, reminder = FakeReminder().useCases(childScope()))

            assertNull(sut.loadedState.sagaOffer)
        }

    @Test
    fun `given a first birthday, when home opens, then the offer names the child and the year and nothing else`() =
        runTest {
            val offer = checkNotNull(sut().loadedState.sagaOffer)

            assertEquals(Strings.aShortFilm, offer.title)
            assertEquals(
                LocalizedText.Joined(listOf(LocalizedText.Verbatim(baby.name), Strings.year(1)), " · "),
                offer.childLine,
            )
            // Android's own words: made on this phone, nothing about time, a count or a badge (ADR-0006).
            assertEquals(Strings.filmOfferMessage, offer.message)
            assertEquals(Strings.makeTheFilm, offer.accept)
            assertEquals(Strings.notNow, offer.decline)
        }

    @Test
    fun `given "Not now", when answered, then the card is gone for good and no film opens`() =
        runTest {
            val sut = sut()
            val id = checkNotNull(sut.loadedState.sagaOffer).occasionID

            sut.answerSagaOffer(accept = false)
            runCurrent()

            assertNull(sut.loadedState.sagaOffer)
            assertEquals(listOf(id), answered)
            assertTrue(opened.isEmpty())
        }

    @Test
    fun `given an answer, when home reads again before the store says so, then the card doesn't come back`() =
        runTest {
            val sut = sut()

            sut.answerSagaOffer(accept = false)
            reload(sut)

            assertNull(sut.loadedState.sagaOffer)
        }

    @Test
    fun `given "Make the film", when answered, then that child's film of that period opens and the card goes`() =
        runTest {
            val sut = sut()

            sut.answerSagaOffer(accept = true)
            runCurrent()

            assertEquals(listOf(SagaFilmRequest(childID = baby.id, period = SagaPeriod.Year(1))), opened)
            assertEquals(1, answered.size)
            assertNull(sut.loadedState.sagaOffer)
        }

    @Test
    fun `given no card on screen, when answered, then nothing is stored and no film opens`() =
        runTest {
            val sut =
                home(
                    HomeStores(HomeStub.profile).overview(),
                    shown,
                    reminder = FakeReminder().useCases(childScope()),
                    answerSagaOffer = AnswerSagaOfferUseCase { answered += it },
                    openFilm = SagaFilmOpening { opened += it },
                )

            sut.answerSagaOffer(accept = true)
            runCurrent()

            assertTrue(answered.isEmpty())
            assertTrue(opened.isEmpty())
        }

    @Test
    fun `given the film's and the reminder's offers, then the film's shows alone, and the reminder's after a read`() =
        runTest {
            val recording = ControlledRecording(stores)
            val sut =
                home(
                    overview,
                    shown,
                    recording = recording,
                    reminder = FakeReminder().useCases(childScope()),
                    answerSagaOffer = AnswerSagaOfferUseCase { answered += it },
                    openFilm = SagaFilmOpening { opened += it },
                )
            // A quest done makes the reminder's offer possible; its title card is closed first (ADR-0055 §6).
            record(sut)
            sut.closeTitleCard()
            runCurrent()
            assertNotNull(sut.loadedState.sagaOffer)
            assertNull(sut.loadedState.reminderOffer)

            sut.answerSagaOffer(accept = false)
            runCurrent()
            // Never one offer straight in another's place.
            assertNull(sut.loadedState.reminderOffer)

            reload(sut)
            assertNull(sut.loadedState.sagaOffer)
            assertNotNull(sut.loadedState.reminderOffer)
        }
}
