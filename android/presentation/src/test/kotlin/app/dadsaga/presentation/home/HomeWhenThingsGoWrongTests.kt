package app.dadsaga.presentation.home

import app.dadsaga.domain.ProgressEvent
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.onboarding.childScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Home when two things happen close together, or something fails: what the dad sees stays true (ADR-0098 §10). Named
 * as iOS's suite "HomeViewModel, when things go wrong", with Android's own cases after it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeWhenThingsGoWrongTests {
    @Test
    fun `given home still loading, when the dad comes back to the app, then no second load starts`() =
        runTest {
            val overview = ControlledOverview(HomeStores(HomeStub.profile).overview())
            val shown = MutableStateFlow(true)
            val sut = home(overview, shown)
            overview.holds = true
            shown.value = false
            runCurrent()
            shown.value = true
            runCurrent()
            assertEquals(2, overview.reads)

            sut.onForeground()
            runCurrent()

            assertEquals(2, overview.reads)
            overview.held.forEach { it.complete(Unit) }
            runCurrent()
        }

    @Test
    fun `given home showing the saga, when reloading it fails, then home keeps what it showed`() =
        runTest {
            val overview = ControlledOverview(HomeStores(HomeStub.profile).overview())
            val sut = home(overview)
            val before = sut.state.value
            overview.fails = true

            sut.onForeground()
            runCurrent()

            assertEquals(before, sut.state.value)
        }

    @Test
    fun `given home never loaded, when loading fails, then it says so and offers to try again, which loads it`() =
        runTest {
            val overview = ControlledOverview(HomeStores(HomeStub.profile).overview()).apply { fails = true }
            val sut = home(overview)
            assertEquals(HomeViewState.Failed(Strings.contentFailedToLoad, Strings.tryAgain), sut.state.value)

            overview.fails = false
            sut.retry()
            assertEquals(HomeViewState.Loading, sut.state.value)
            runCurrent()

            assertEquals(HomeStub.niko.id, sut.loaded.selectedChildID)
        }

    @Test
    fun `given home loaded yesterday, when the dad comes back to the app, then home shows what is true now`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview())
            stores.add(HomeStub.entry(ProgressEvent.Kind.Quest("q1")))

            sut.onForeground()
            runCurrent()

            assertEquals(
                LocalizedText.Joined(
                    listOf(Strings.level(1), LocalizedText.Bilingual("Νέος στο ταξίδι", "New to the journey")),
                ),
                sut.loaded.title?.text,
            )
        }

    // Android's own.

    @Test
    fun `given home showing a child, when choosing another fails, then home keeps the first and reads it next`() =
        runTest {
            val overview = ControlledOverview(HomeStores(HomeStub.family).overview())
            val sut = home(overview)
            val before = sut.state.value
            overview.fails = true

            sut.selectChild(HomeStub.eleni.id)
            runCurrent()
            assertEquals(before, sut.state.value)

            overview.fails = false
            sut.onForeground()
            runCurrent()
            assertEquals(HomeStub.niko.id, overview.askedFor.last())
            assertEquals(HomeStub.niko.id, sut.loaded.selectedChildID)
        }

    @Test
    fun `given a slow read, when a child is chosen meanwhile and it ends last, then the chosen child shows`() =
        runTest {
            val overview = ControlledOverview(HomeStores(HomeStub.family).overview())
            val sut = home(overview)
            overview.holds = true
            sut.onForeground()
            runCurrent()
            sut.selectChild(HomeStub.eleni.id)
            runCurrent()
            assertEquals(listOf(null, HomeStub.niko.id, HomeStub.eleni.id), overview.askedFor)

            overview.held[1].complete(Unit)
            runCurrent()
            overview.held[0].complete(Unit)
            runCurrent()

            assertEquals(HomeStub.eleni.id, sut.loaded.selectedChildID)
            sut.selectChild(HomeStub.eleni.id)
            runCurrent()
            assertEquals(3, overview.reads)
        }

    @Test
    fun `given a read under way, when home is cleared, then the cancelled read is no failure`() =
        runTest {
            val overview = ControlledOverview(HomeStores(HomeStub.profile).overview()).apply { holds = true }
            val scope = childScope()
            val sut = home(overview, scope = scope)

            scope.cancel()
            runCurrent()

            assertEquals(HomeViewState.Loading, sut.state.value)
        }

    @Test
    fun `given the child shown, when choosing it again, then nothing is read`() =
        runTest {
            val overview = ControlledOverview(HomeStores(HomeStub.family).overview())
            val sut = home(overview)

            sut.selectChild(HomeStub.niko.id)
            runCurrent()

            assertEquals(1, overview.reads)
        }

    @Test
    fun `given Adventure shown, when it shows again after another tab, then home reads again, and not for a repeat`() =
        runTest {
            val overview = ControlledOverview(HomeStores(HomeStub.profile).overview())
            val shown = MutableSharedFlow<Boolean>(replay = 1).apply { tryEmit(true) }
            home(overview, shown)
            assertEquals(1, overview.reads)

            shown.emit(true)
            runCurrent()
            assertEquals(1, overview.reads)

            shown.emit(false)
            runCurrent()
            assertEquals(1, overview.reads)
            shown.emit(true)
            runCurrent()
            assertEquals(2, overview.reads)
        }

    @Test
    fun `given a first captured at 23 30 UTC, when read in Auckland, then its card shows the next day`() =
        runTest {
            val date = Instant.parse("2026-03-04T23:30:00Z")
            val stores =
                HomeStores(
                    HomeStub.profile,
                    events = listOf(HomeStub.entry(ProgressEvent.Kind.First("f1"), date = date, note = "στο σαλόνι")),
                )

            val moments = home(stores.overview(), zone = ZoneId.of("Pacific/Auckland")).loaded.moments

            assertEquals(1, moments.count)
            assertEquals(
                LocalizedText.Joined(
                    listOf(LocalizedText.Day(LocalDate.of(2026, 3, 5)), LocalizedText.Verbatim("στο σαλόνι")),
                ),
                moments.cards.single().subtitle,
            )
            assertEquals(
                LocalizedText.Joined(
                    listOf(LocalizedText.Verbatim("👣"), LocalizedText.Bilingual("Πρώτα βήματα", "First steps")),
                    " ",
                ),
                moments.cards.single().title,
            )
        }

    @Test
    fun `given home stopped for the background, when its screen starts again, even recreated, then it reads once`() =
        runTest {
            val overview = ControlledOverview(HomeStores(HomeStub.profile).overview())
            val sut = home(overview)
            assertEquals(1, overview.reads)

            sut.screenStopped(forRecreation = false)
            // Night mode at sunrise recreates the Activity while it is stopped: its dispose is a stop for recreation.
            sut.screenStopped(forRecreation = true)
            sut.screenStarted()
            runCurrent()
            sut.screenStarted()
            runCurrent()

            assertEquals(2, overview.reads)
        }

    @Test
    fun `given home on screen, when the phone turns, then its start reads nothing`() =
        runTest {
            val overview = ControlledOverview(HomeStores(HomeStub.profile).overview())
            val sut = home(overview)

            sut.screenStarted()
            sut.screenStopped(forRecreation = true)
            sut.screenStarted()
            runCurrent()

            assertEquals(1, overview.reads)
        }
}
