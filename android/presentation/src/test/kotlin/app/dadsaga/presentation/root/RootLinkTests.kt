package app.dadsaga.presentation.root

import app.dadsaga.application.AppLink
import app.dadsaga.application.StubError
import app.dadsaga.application.profile
import app.dadsaga.domain.Child
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.presentation.onboarding.childScope
import app.dadsaga.presentation.shared.UnsavedScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

/** The root's inbox of links from outside the app (ADR-0023, ADR-0050 §4, ADR-0113 §4), iOS's `RootLinkTests`. */
@OptIn(ExperimentalCoroutinesApi::class)
class RootLinkTests {
    private val niko = Child(name = "Nikos", birthDay = null)
    private val family: PlayerProfile = profile(listOf(niko))
    private val quest = AppLink.Quest("q1", niko.id)
    private val child = AppLink.Child(niko.id)

    private fun TestScope.root(read: suspend () -> PlayerProfile? = { family }): RootViewModel =
        RootViewModel({ read() }, logUnavailable = {}, scope = childScope()).also { runCurrent() }

    private suspend fun RootViewModel.pending(): AppLink? = links.pending.first()

    private val RootViewModel.tab: RootTab? get() = (state.value as? RootViewState.Home)?.selectedTab

    @Test
    fun `given the timeline, when a link arrives, then Adventure shows and the link waits for home, handled once`() =
        runTest {
            val sut = root()
            sut.select(RootTab.TIMELINE)

            sut.open(quest.url)

            assertEquals(RootTab.ADVENTURE, sut.tab)
            assertEquals(quest, sut.pending())
            sut.links.handled(quest)
            assertNull(sut.pending())
        }

    @Test
    fun `given unsaved words on the timeline, when links arrive, then the newest waits there, and goes on after`() =
        runTest {
            val sut = root()
            sut.select(RootTab.TIMELINE)
            sut.unsavedWork.set(UnsavedScope.TIMELINE, true)
            runCurrent()

            sut.open(child.url)
            sut.open(quest.url)
            runCurrent()
            assertEquals(RootTab.TIMELINE, sut.tab)
            assertNull(sut.pending())

            sut.unsavedWork.set(UnsavedScope.TIMELINE, false)
            runCurrent()
            assertEquals(RootTab.ADVENTURE, sut.tab)
            assertEquals(quest, sut.pending())
        }

    @Test
    fun `given My family holding changes behind another tab, when a link arrives, then it waits with Settings shown`() =
        runTest {
            val sut = root()
            sut.unsavedWork.set(UnsavedScope.FAMILY, true)
            sut.select(RootTab.MAP)
            runCurrent()

            sut.open(child.url)
            runCurrent()
            assertEquals(RootTab.SETTINGS, sut.tab)
            assertNull(sut.pending())

            sut.unsavedWork.set(UnsavedScope.FAMILY, false)
            runCurrent()
            assertEquals(RootTab.ADVENTURE, sut.tab)
            assertEquals(child, sut.pending())
        }

    @Test
    fun `given My family and a sheet both holding, when a link arrives, then the dad stays by the sheet first`() =
        runTest {
            val sut = root()
            sut.unsavedWork.set(UnsavedScope.FAMILY, true)
            sut.unsavedWork.set(UnsavedScope.TIMELINE, true)
            sut.select(RootTab.TIMELINE)
            runCurrent()

            sut.open(quest.url)
            runCurrent()
            assertEquals(RootTab.TIMELINE, sut.tab)

            sut.unsavedWork.set(UnsavedScope.TIMELINE, false)
            runCurrent()
            assertEquals(RootTab.SETTINGS, sut.tab)
            assertNull(sut.pending())
            assertEquals(0, sut.linksOpened.value)

            sut.unsavedWork.set(UnsavedScope.FAMILY, false)
            runCurrent()
            assertEquals(quest, sut.pending())
            assertEquals(1, sut.linksOpened.value)
        }

    @Test
    fun `given My family holding behind another tab and no link, when its hold changes, then no tab is selected`() =
        runTest {
            val sut = root()
            sut.select(RootTab.MAP)
            sut.unsavedWork.set(UnsavedScope.FAMILY, true)
            runCurrent()
            assertEquals(RootTab.MAP, sut.tab)
        }

    @Test
    fun `given a copy at work, when a link arrives, then it waits with the tabs, and goes on once it ends`() =
        runTest {
            val sut = root()
            sut.select(RootTab.SETTINGS)
            sut.setTabsHeld(true)

            sut.open(quest.url)
            runCurrent()
            assertEquals(RootTab.SETTINGS, sut.tab)
            assertNull(sut.pending())

            sut.setTabsHeld(false)
            runCurrent()
            assertEquals(RootTab.ADVENTURE, sut.tab)
            assertEquals(quest, sut.pending())
        }

    @Test
    fun `given a link waiting for an editor, when the dad starts over, then it never opens and nothing is held`() =
        runTest {
            val sut = root()
            sut.unsavedWork.set(UnsavedScope.FAMILY, true)
            runCurrent()
            sut.open(child.url)

            sut.startedOver()
            runCurrent()

            assertTrue(
                sut.unsavedWork.held.value
                    .isEmpty(),
            )
            assertNull(sut.pending())
            sut.onboardingFinished()
            runCurrent()
            assertNull(sut.pending())
        }

    @Test
    fun `given a link waiting for an import, when the saga is replaced, then it is dropped with the old saga`() =
        runTest {
            val sut = root()
            sut.setTabsHeld(true)
            sut.open(child.url)

            sut.sagaImported()
            runCurrent()

            assertTrue(
                sut.unsavedWork.held.value
                    .isEmpty(),
            )
            assertNull(sut.pending())
            assertEquals(RootTab.ADVENTURE, sut.tab)
        }

    @Test
    fun `given Settings, when a link opens home, then home is told that it shows, and never that it was left`() =
        runTest {
            val sut = root()
            sut.select(RootTab.SETTINGS)
            val shown = mutableListOf<Boolean>()
            childScope().launch { sut.shows(RootTab.ADVENTURE).collect { shown += it } }
            runCurrent()

            sut.open(child.url)
            runCurrent()

            assertEquals(listOf(false, true), shown)
        }

    @Test
    fun `given a link while the app is still loading, when home opens, then the link still waits for it`() =
        runTest {
            val store = CompletableDeferred<PlayerProfile?>()
            val sut = root { store.await() }
            sut.open(quest.url)

            store.complete(family)
            runCurrent()

            assertEquals(RootTab.ADVENTURE, sut.tab)
            assertEquals(quest, sut.pending())
        }

    @Test
    fun `given a link while the app is still loading, when there is no family, then it is dropped, as a later one`() =
        runTest {
            val store = CompletableDeferred<PlayerProfile?>()
            val sut = root { store.await() }
            sut.open(child.url)

            store.complete(null)
            runCurrent()
            assertNull(sut.pending())

            sut.open(child.url)
            sut.onboardingFinished()
            runCurrent()
            assertNull(sut.pending())
        }

    @Test
    fun `given a store that can't be opened, when a link arrives and the dad tries again, then it waits for home`() =
        runTest {
            var isBroken = true
            val sut = root { if (isBroken) throw StubError() else family }
            sut.open(quest.url)

            isBroken = false
            sut.retry()
            runCurrent()

            assertEquals(RootTab.ADVENTURE, sut.tab)
            assertEquals(quest, sut.pending())
        }

    @Test
    fun `given two links, when home reports the older one handled, then the newer still waits at the root`() =
        runTest {
            val sut = root()
            sut.open(child.url)
            sut.open(quest.url)

            sut.links.handled(child)
            assertEquals(quest, sut.pending())

            sut.links.handled(quest)
            assertNull(sut.pending())
        }

    @Test
    fun `given what isn't a DadSaga link, malformed, unknown or huge, when opened, then nothing happens`() =
        runTest {
            val sut = root()
            sut.select(RootTab.TIMELINE)

            listOf(
                "",
                "dadsaga:",
                "dadsaga://",
                "https://example.com/quest/q1",
                "dadsaga://boss/b1?child=${niko.id}",
                "dadsaga://quest/q1",
                "dadsaga://quest/q1?child=nobody",
                "dadsaga://quest/%ZZ?child=${niko.id}",
                "dadsaga://quest/%FF?child=${niko.id}",
                "dadsaga://quest/../q1?child=${niko.id}",
                "dadsaga://moment/q1?child=${niko.id}",
                "dadsaga://child/" + "a".repeat(HUGE),
                "dadsaga://" + "/".repeat(HUGE),
                "%".repeat(HUGE),
            ).forEach { url ->
                sut.open(url)
                runCurrent()
                assertNull(sut.pending(), url.take(60))
                assertEquals(RootTab.TIMELINE, sut.tab, url.take(60))
            }
        }

    @Test
    fun `given a link for a child the root doesn't know, when opened, then home still gets it and decides`() =
        runTest {
            val sut = root()
            val stranger = AppLink.Child(UUID(0, 9))

            sut.open(stranger.url)

            assertEquals(stranger, sut.pending())
        }

    private companion object {
        const val HUGE = 500_000
    }
}
