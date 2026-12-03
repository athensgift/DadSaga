package app.dadsaga.presentation.home

import app.dadsaga.domain.ProgressEvent
import app.dadsaga.localization.Strings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import app.dadsaga.localization.LocalizedText as Text

/** What TalkBack hears of home's news (ADR-0100 §9), iOS's "HomeViewModel, what VoiceOver hears". */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeSpokenNewsTests {
    @Test
    fun `given nothing new, when home loads, then TalkBack has nothing to hear`() =
        runTest {
            val sut = home(HomeStores(HomeStub.profile).overview())

            assertNull(sut.loadedState.news)
        }

    @Test
    fun `given a quest that brings a title, when it is recorded, then one announcement says both, once`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))

            record(sut)

            val state = sut.loadedState
            val news = requireNotNull(state.news)
            assertEquals(
                Text.Joined(listOf(state.celebration!!.announcement, state.titleCard!!.announcement), ". "),
                news.text,
            )
            assertEquals(state.celebration!!.id, news.celebrationID)
            assertEquals("t1", news.titleID)

            sut.spoke(news)
            assertNull(sut.loadedState.news)
            sut.onForeground()
            runCurrent()
            assertNull(sut.loadedState.news)
        }

    @Test
    fun `given a title's card heard, when the next quest brings no title, then only its celebration is heard`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            record(sut)
            sut.spoke(sut.loadedState.news!!)

            record(sut)

            val news = sut.loadedState.news!!
            assertNull(news.titleID)
            assertEquals(Text.Joined(listOf(sut.loadedState.celebration!!.announcement), ". "), news.text)
        }

    @Test
    fun `given a title's card still open from before, when home loads, then the card alone is heard`() =
        runTest {
            val stores =
                HomeStores(HomeStub.profile, events = listOf(HomeStub.entry(ProgressEvent.Kind.Quest("q1"))))
            val sut = home(stores.overview())

            val news = sut.loadedState.news!!
            assertNull(news.celebrationID)
            assertEquals("t1", news.titleID)
            assertEquals(Text.Joined(listOf(sut.loadedState.titleCard!!.announcement), ". "), news.text)
        }

    @Test
    fun `given news not yet heard, when a sheet opens, then it waits for the sheet to close`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            record(sut)

            sut.selectCard("q1")
            assertNull(sut.loadedState.news)
            sut.dismissSheet()

            assertEquals("t1", sut.loadedState.news?.titleID)
        }

    @Test
    fun `given a title taken back by an Undo, when a card reaches it again, then it is heard again`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            record(sut)
            sut.spoke(sut.loadedState.news!!)

            sut.undoLastRecord()
            runCurrent()
            assertNull(sut.loadedState.news)
            record(sut)

            assertEquals("t1", sut.loadedState.news?.titleID)
            assertEquals(Strings.yourCareGrew, sut.loadedState.celebration?.skill)
        }
}
