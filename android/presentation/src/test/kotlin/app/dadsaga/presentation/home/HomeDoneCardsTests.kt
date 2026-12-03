package app.dadsaga.presentation.home

import app.dadsaga.domain.Child
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.localization.Strings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import app.dadsaga.localization.LocalizedText as Text

/** A done card folds to one row on home; a tap opens it whole for the visit (ADR-0102), iOS's `HomeDoneCardsTests`. */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeDoneCardsTests {
    // A twin: the same world and cards as Nikos.
    private val maria = Child(name = "Μαρία", birthDay = HomeStub.niko.birthDay)
    private val twoChildren =
        PlayerProfile(id = HomeStub.profile.id, children = listOf(HomeStub.niko, maria), heroClassID = "h-cool")

    private fun HomeViewModel.card(id: String): HomeCard = loaded.cards.first { it.id == id }

    private fun HomeViewModel.isFolded(id: String): Boolean = loadedState.isFolded(card(id))

    @Test
    fun `given cards not done, when home loads, then none is folded`() =
        runTest {
            val sut = home(HomeStores(HomeStub.profile).overview())

            assertFalse(sut.card("q1").isDone || sut.isFolded("q1"))
            assertFalse(sut.card("b1").isDone || sut.isFolded("b1"))
        }

    @Test
    fun `given a quest, when it is done once and again, then it folds with how many times`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))

            record(sut)
            assertTrue(sut.isFolded("q1"))
            assertEquals(Strings.doneTimes(1), sut.card("q1").doneLine)

            sut.openDoneCard("q1")
            record(sut)

            assertEquals(Strings.doneTimes(2), sut.card("q1").doneLine)
            // Done again: it folds back.
            assertTrue(sut.isFolded("q1"))
            assertTrue(sut.loadedState.openedDoneCards.isEmpty())
        }

    @Test
    fun `given a boss, when it is recorded, then it folds with its badge`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))

            record(sut, "b1")

            assertTrue(sut.isFolded("b1"))
            assertEquals(Text.Joined(listOf(Strings.defeated, Text.Bilingual("β", "b"))), sut.card("b1").doneLine)
        }

    @Test
    fun `given an opened boss, when another quest is recorded, then the boss stays whole`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            record(sut, "b1")
            sut.openDoneCard("b1")

            record(sut, "q1")

            assertFalse(sut.isFolded("b1"))
            assertTrue(sut.isFolded("q1"))
        }

    @Test
    fun `given a folded card, when opened, shows whole through a reload, and folds when home is opened again`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val shown = MutableStateFlow(true)
            val sut = home(stores.overview(), shown, recording = ControlledRecording(stores))
            record(sut)

            sut.openDoneCard("q1")
            assertFalse(sut.isFolded("q1"))

            // Coming back, and midnight, which reads as coming back does.
            sut.onForeground()
            runCurrent()
            assertFalse(sut.isFolded("q1"))

            shown.value = false
            runCurrent()
            shown.value = true
            runCurrent()
            assertTrue(sut.isFolded("q1"))
        }

    @Test
    fun `given an opened card, when another child is chosen, then it folds again`() =
        runTest {
            val stores = HomeStores(twoChildren)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            record(sut)
            sut.openDoneCard("q1")

            sut.selectChild(maria.id)
            runCurrent()
            sut.selectChild(HomeStub.niko.id)
            runCurrent()

            assertTrue(sut.isFolded("q1"))
        }

    @Test
    fun `given a quest done for one child, when another child is shown, then that child's card stays whole`() =
        runTest {
            val stores = HomeStores(twoChildren)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            record(sut)

            sut.selectChild(maria.id)
            runCurrent()

            assertNull(sut.card("q1").doneLine)
            assertFalse(sut.isFolded("q1"))
        }

    @Test
    fun `given a quest done once, when it is undone, then it shows whole with no done line`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            record(sut)

            sut.undoLastRecord()
            runCurrent()

            assertNull(sut.card("q1").doneLine)
            assertFalse(sut.isFolded("q1"))
        }

    @Test
    fun `given an opened quest done twice, when the second is undone, then it stays folded with its one time`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            record(sut)
            sut.openDoneCard("q1")
            record(sut)

            sut.undoLastRecord()
            runCurrent()

            assertEquals(Strings.doneTimes(1), sut.card("q1").doneLine)
            assertTrue(sut.isFolded("q1"))
        }
}
