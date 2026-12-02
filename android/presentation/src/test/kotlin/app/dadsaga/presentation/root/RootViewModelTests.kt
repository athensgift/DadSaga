package app.dadsaga.presentation.root

import app.dadsaga.application.GetProfileUseCase
import app.dadsaga.application.StubError
import app.dadsaga.application.profile
import app.dadsaga.domain.Child
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.localization.Strings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The root's states and actions (ADR-0096 §3, §10), from iOS's `OnboardingAndHomeTests` and
 * `StoreUnavailableRootTests` where they apply. Each view model runs in the test's background scope, never on Main.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RootViewModelTests {
    private val family: PlayerProfile = profile(listOf(Child(name = "Nikos", birthDay = null)))

    private val fourTabs =
        listOf(
            RootTabItem(RootTab.ADVENTURE, Strings.adventure),
            RootTabItem(RootTab.MAP, Strings.map),
            RootTabItem(RootTab.TIMELINE, Strings.timeline),
            RootTabItem(RootTab.SETTINGS, Strings.settings),
        )

    private val unavailable =
        RootViewState.Unavailable(Strings.weCouldntOpenYourSaga, Strings.sagaUnavailableMessage, Strings.tryAgain)

    /** A store whose reads the test answers: a profile, none, or a throw; it counts them. */
    private class Store(
        var answer: () -> PlayerProfile?,
    ) : GetProfileUseCase {
        var reads = 0

        override suspend fun execute(): PlayerProfile? {
            reads += 1
            return answer()
        }
    }

    private val logged = mutableListOf<Throwable>()

    private fun TestScope.root(store: GetProfileUseCase): RootViewModel =
        RootViewModel(store, logUnavailable = { logged += it }, scope = backgroundScope).also { runCurrent() }

    @Test
    fun `given no profile, when the root starts, then it opens onboarding`() =
        runTest {
            val root = root(Store { null })

            assertEquals(RootViewState.Onboarding, root.state.value)
        }

    @Test
    fun `given a profile, when the root starts, then it opens home on Adventure with the four tabs in order`() =
        runTest {
            val root = root(Store { family })

            assertEquals(RootViewState.Home(fourTabs, RootTab.ADVENTURE), root.state.value)
        }

    @Test
    fun `given a read that throws, when the root starts, then it shows the calm screen and logs it once`() =
        runTest {
            val error = StubError()
            val root = root(Store { throw error })

            assertEquals(unavailable, root.state.value)
            assertEquals(listOf<Throwable>(error), logged)
        }

    @Test
    fun `given the store still fails, when trying again, then it reads again and stays unavailable`() =
        runTest {
            val store = Store { throw StubError() }
            val root = root(store)

            root.retry()
            runCurrent()

            assertEquals(2, store.reads)
            assertEquals(unavailable, root.state.value)
            assertEquals(2, logged.size)
        }

    @Test
    fun `given the store recovered, when trying again, then it opens home`() =
        runTest {
            val store = Store { throw StubError() }
            val root = root(store)
            store.answer = { family }

            root.retry()
            runCurrent()

            assertEquals(RootViewState.Home(fourTabs, RootTab.ADVENTURE), root.state.value)
        }

    @Test
    fun `given the calm screen, when the app comes back on screen, then it reads again`() =
        runTest {
            val store = Store { throw StubError() }
            val root = root(store)
            store.answer = { family }

            root.onForeground()
            runCurrent()

            assertEquals(2, store.reads)
            assertTrue(root.state.value is RootViewState.Home)
        }

    @Test
    fun `given home or onboarding, when trying again or coming back on screen, then nothing is read`() =
        runTest {
            for (answer in listOf<PlayerProfile?>(family, null)) {
                val store = Store { answer }
                val root = root(store)
                val before = root.state.value

                root.retry()
                root.onForeground()
                runCurrent()

                assertEquals(1, store.reads)
                assertEquals(before, root.state.value)
            }
        }

    @Test
    fun `given the calm screen, when tapping try again twice, then it reads once`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            var reads = 0
            val root =
                root {
                    reads += 1
                    if (reads == 1) throw StubError()
                    gate.await()
                    family
                }

            root.retry()
            root.retry()
            runCurrent()
            assertEquals(RootViewState.Loading, root.state.value)
            gate.complete(Unit)
            runCurrent()

            assertEquals(2, reads)
            assertTrue(root.state.value is RootViewState.Home)
        }

    @Test
    fun `given a read cancelled with the scope, when it stops, then nothing is logged and it isn't unavailable`() =
        runTest {
            val scope = CoroutineScope(backgroundScope.coroutineContext + Job())
            val never = CompletableDeferred<PlayerProfile?>()
            val root = RootViewModel({ never.await() }, logUnavailable = { logged += it }, scope = scope)
            runCurrent()

            scope.cancel()
            runCurrent()

            assertEquals(RootViewState.Loading, root.state.value)
            assertTrue(logged.isEmpty())
        }

    @Test
    fun `given home, when selecting a tab and going back, then the tab changes and Adventure returns`() =
        runTest {
            val root = root(Store { family })

            root.select(RootTab.SETTINGS)
            assertEquals(RootTab.SETTINGS, (root.state.value as RootViewState.Home).selectedTab)

            root.backToAdventure()
            assertEquals(RootTab.ADVENTURE, (root.state.value as RootViewState.Home).selectedTab)
        }

    @Test
    fun `given onboarding or the calm screen, when selecting a tab, then nothing changes`() =
        runTest {
            for (store in listOf(Store { null }, Store { throw StubError() })) {
                val root = root(store)
                val before = root.state.value

                root.select(RootTab.MAP)

                assertEquals(before, root.state.value)
            }
        }
}
