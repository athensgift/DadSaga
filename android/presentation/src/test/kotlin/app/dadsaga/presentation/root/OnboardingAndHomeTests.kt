package app.dadsaga.presentation.root

import app.dadsaga.application.GetProfileUseCase
import app.dadsaga.application.StubError
import app.dadsaga.application.profile
import app.dadsaga.domain.Child
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.localization.Strings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * The root's onboarding, home and tabs (ADR-0096 §3, §10), named as iOS's suite in `OnboardingAndHomeTests.swift`. Each
 * view model runs in the test's background scope, never on Main.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingAndHomeTests {
    private val family: PlayerProfile = profile(listOf(Child(name = "Nikos", birthDay = null)))

    private val fourTabs =
        listOf(
            RootTabItem(RootTab.ADVENTURE, Strings.adventure),
            RootTabItem(RootTab.MAP, Strings.map),
            RootTabItem(RootTab.TIMELINE, Strings.timeline),
            RootTabItem(RootTab.SETTINGS, Strings.settings),
        )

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
