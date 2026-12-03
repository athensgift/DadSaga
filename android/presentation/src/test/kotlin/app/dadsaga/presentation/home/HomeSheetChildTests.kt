package app.dadsaga.presentation.home

import app.dadsaga.domain.Child
import app.dadsaga.domain.PlayerProfile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * A sheet keeps the child it was opened for, whatever home reads meanwhile (ADR-0099 §3), iOS's `HomeSheetChildTests`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeSheetChildTests {
    private val maria = Child(name = "Μαρία", birthDay = HomeStub.todayDay.addingMonths(-3))
    private val family =
        PlayerProfile(id = HomeStub.profile.id, children = listOf(HomeStub.niko, maria), heroClassID = "h-cool")

    @Test
    fun questKeepsItsChild() =
        runTest {
            val stores = HomeStores(family)
            val overview = ControlledOverview(stores.overview())
            val recording = ControlledRecording(stores)
            val sut = home(overview, recording = recording)
            sut.selectCard("q1")

            // Another child's read starts and is still under way when the dad confirms.
            overview.holds = true
            sut.selectChild(maria.id)
            runCurrent()
            sut.completeSelectedQuest()
            runCurrent()

            assertEquals(listOf(HomeStub.niko.id), recording.recordedWith)
            overview.held.forEach { it.complete(Unit) }
            runCurrent()
        }

    @Test
    fun bossKeepsItsChild() =
        runTest {
            val stores = HomeStores(family)
            val overview = ControlledOverview(stores.overview())
            val recording = ControlledRecording(stores)
            val sut = home(overview, recording = recording)
            sut.selectCard("b1")

            overview.holds = true
            sut.selectChild(maria.id)
            runCurrent()
            sut.defeatSelectedBoss()
            runCurrent()

            assertEquals(listOf(HomeStub.niko.id), recording.recordedWith)
            overview.held.forEach { it.complete(Unit) }
            runCurrent()
        }
}
