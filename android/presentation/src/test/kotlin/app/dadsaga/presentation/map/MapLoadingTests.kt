package app.dadsaga.presentation.map

import app.dadsaga.localization.Strings
import app.dadsaga.presentation.home.ControlledOverview
import app.dadsaga.presentation.home.HomeStores
import app.dadsaga.presentation.home.HomeStub
import app.dadsaga.presentation.home.home
import app.dadsaga.presentation.shared.HomeChoice
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** When the map reads, and what it shows when a read fails (ADR-0106 §4). */
@OptIn(ExperimentalCoroutinesApi::class)
class MapLoadingTests {
    @Test
    fun `given the map in another tab, when it shows, leaves and shows again, then it reads each time it shows`() =
        runTest {
            val overview = ControlledOverview(HomeStores(HomeStub.profile).overview())
            val shown = MutableStateFlow(false)
            val sut = map(overview, shown = shown)
            assertEquals(MapViewState.Loading, sut.state.value)
            assertEquals(0, overview.reads)

            shown.value = true
            runCurrent()
            shown.value = false
            runCurrent()
            shown.value = true
            runCurrent()

            assertEquals(2, overview.reads)
            assertEquals(HomeStub.niko.id, sut.mapContent.selectedChildID)
        }

    @Test
    fun `given the map shown, when the phone turns, then it reads nothing, and back from the background it reads`() =
        runTest {
            val overview = ControlledOverview(HomeStores(HomeStub.profile).overview())
            val sut = map(overview)

            sut.screenStopped(forRecreation = true)
            sut.screenStarted()
            runCurrent()
            assertEquals(1, overview.reads)

            sut.screenStopped(forRecreation = false)
            sut.screenStarted()
            runCurrent()
            assertEquals(2, overview.reads)
        }

    @Test
    fun `given the map in another tab, when the app comes back from the background, then it waits until it shows`() =
        runTest {
            val overview = ControlledOverview(HomeStores(HomeStub.profile).overview())
            val shown = MutableStateFlow(true)
            val sut = map(overview, shown = shown)
            shown.value = false
            runCurrent()

            sut.screenStopped(forRecreation = false)
            sut.screenStarted()
            runCurrent()

            assertEquals(1, overview.reads)
        }

    @Test
    fun `given no family, when the map reads, then it says no profile was found`() =
        runTest {
            val sut = map(HomeStores(null).overview())

            assertEquals(MapViewState.Failed(Strings.noProfileFound, Strings.tryAgain), sut.state.value)
        }

    @Test
    fun `given a first read that fails, when trying again, then the map shows`() =
        runTest {
            val overview = ControlledOverview(HomeStores(HomeStub.profile).overview()).apply { fails = true }
            val sut = map(overview)
            assertEquals(MapViewState.Failed(Strings.contentFailedToLoad, Strings.tryAgain), sut.state.value)

            overview.fails = false
            sut.retry()
            runCurrent()

            assertEquals(HomeStub.niko.id, sut.mapContent.selectedChildID)
        }

    @Test
    fun `given a map shown, when choosing a child whose read fails, then the map stays as it was`() =
        runTest {
            val overview = ControlledOverview(HomeStores(HomeStub.family).overview())
            val sut = map(overview)
            val before = sut.mapContent
            overview.fails = true

            sut.selectChild(HomeStub.eleni.id)
            runCurrent()

            assertEquals(before, sut.mapContent)
            overview.fails = false
            sut.retry()
            runCurrent()
            // Retry is for the failed screen only; a read the tab starts asks for the child still shown.
            assertEquals(2, overview.reads)
        }

    @Test
    fun `given a read held for one child, when another is chosen meanwhile, then only the later one shows`() =
        runTest {
            val overview = ControlledOverview(HomeStores(HomeStub.family).overview())
            val sut = map(overview)
            overview.holds = true

            sut.selectChild(HomeStub.eleni.id)
            runCurrent()
            sut.selectChild(HomeStub.niko.id)
            runCurrent()
            overview.release()
            runCurrent()

            assertEquals(HomeStub.niko.id, sut.mapContent.selectedChildID)
        }

    @Test
    fun `given the map, when choosing the child already shown, then it reads nothing`() =
        runTest {
            val overview = ControlledOverview(HomeStores(HomeStub.family).overview())
            val sut = map(overview)

            sut.selectChild(HomeStub.niko.id)
            runCurrent()

            assertEquals(1, overview.reads)
        }

    @Test
    fun `given the map's read held, when home chooses another child meanwhile, then the map's read can't undo it`() =
        runTest {
            val stores = HomeStores(HomeStub.family)
            val choice = HomeChoice()
            val mapRead = ControlledOverview(stores.overview()).apply { holds = true }
            val mapShown = MutableStateFlow(true)
            map(mapRead, choice, mapShown)
            mapShown.value = false
            val homeRead = ControlledOverview(stores.overview())
            val home = home(homeRead, choice = choice)
            runCurrent()

            home.selectChild(HomeStub.eleni.id)
            runCurrent()
            mapRead.release()
            runCurrent()

            assertEquals(HomeStub.eleni.id, choice.selection.childID)
        }

    @Test
    fun `given a read held for another child, when a world is chosen meanwhile, then home reads the world chosen`() =
        runTest {
            val choice = HomeChoice()
            val overview = ControlledOverview(HomeStores(HomeStub.family).overview())
            val sut = map(overview, choice)
            overview.holds = true

            sut.selectChild(HomeStub.eleni.id)
            runCurrent()
            sut.choose("w2")
            overview.release()
            runCurrent()

            assertEquals(HomeChoice.Selection(HomeStub.niko.id, "w2"), choice.selection)
        }

    @Test
    fun `given the map's first read, when home's read fails and goes back, then the map reads that child`() =
        runTest {
            val stores = HomeStores(HomeStub.family)
            val choice = HomeChoice()
            val homeShown = MutableStateFlow(true)
            val homeRead = ControlledOverview(stores.overview())
            val home = home(homeRead, homeShown, choice = choice)
            val mapShown = MutableStateFlow(false)
            val mapRead = ControlledOverview(stores.overview())
            val sut = map(mapRead, choice, mapShown)
            homeRead.holds = true
            home.selectChild(HomeStub.eleni.id)
            runCurrent()
            mapRead.holds = true
            homeShown.value = false
            mapShown.value = true
            runCurrent()

            homeRead.fails = true
            homeRead.release()
            runCurrent()
            mapRead.release()
            runCurrent()

            assertEquals(HomeStub.niko.id, sut.mapContent.selectedChildID)
        }
}
