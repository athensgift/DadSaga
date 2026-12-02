package app.dadsaga.presentation.root

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.dadsaga.application.GetProfileUseCase
import app.dadsaga.application.StubError
import app.dadsaga.application.profile
import app.dadsaga.domain.Child
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.onboarding.OnboardingViewModel
import app.dadsaga.presentation.onboarding.SpySaveProfile
import app.dadsaga.presentation.onboarding.StubLoadCatalog
import app.dadsaga.presentation.onboarding.childScope
import app.dadsaga.presentation.onboarding.loaded
import app.dadsaga.presentation.onboarding.readyToFinish
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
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
        RootViewModel(store, logUnavailable = { logged += it }, scope = childScope()).also { runCurrent() }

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

    /** A view model in a session, which says whether it was cleared. */
    private class Probe : ViewModel() {
        var cleared = false

        override fun onCleared() {
            cleared = true
        }
    }

    private fun probeIn(store: ViewModelStore): Probe =
        ViewModelProvider.create(store, viewModelFactory { initializer { Probe() } })[Probe::class]

    @Test
    fun `given onboarding, when it finishes, then home opens on Adventure without reading the store again`() =
        runTest {
            val store = Store { null }
            val root = root(store)

            root.onboardingFinished()
            runCurrent()

            assertEquals(RootViewState.Home(fourTabs, RootTab.ADVENTURE), root.state.value)
            assertEquals(1, store.reads)
        }

    @Test
    fun `given loading, home or the calm screen, when onboarding finishes, then nothing changes`() =
        runTest {
            // Still loading: its read hasn't run.
            val loading = RootViewModel(Store { null }, logUnavailable = { logged += it }, scope = childScope())
            loading.onboardingFinished()
            assertEquals(RootViewState.Loading, loading.state.value)

            for (root in listOf(root(Store { family }), root(Store { throw StubError() }))) {
                val before = root.state.value

                root.onboardingFinished()

                assertEquals(before, root.state.value)
            }
        }

    @Test
    fun `given onboarding's session, when onboarding finishes, then its view models are cleared, the next one new`() =
        runTest {
            val root = root(Store { null })
            val session = checkNotNull(root.onboardingSession())
            assertSame(session, root.onboardingSession())
            val probe = probeIn(session.viewModelStore)

            root.onboardingFinished()

            assertTrue(probe.cleared)
            assertNull(root.onboardingSession())
        }

    @Test
    fun `given loading, home or the calm screen, when asking for onboarding's session, then there is none`() =
        runTest {
            val loading = RootViewModel(Store { null }, logUnavailable = { logged += it }, scope = childScope())
            assertNull(loading.onboardingSession())
            assertNull(root(Store { family }).onboardingSession())
            assertNull(root(Store { throw StubError() }).onboardingSession())
        }

    @Test
    fun `given onboarding in its session, when it finishes, then home opens, it saved once and is cleared`() =
        runTest {
            val root = root(Store { null })
            val save = SpySaveProfile()
            val onboarding =
                ViewModelProvider.create(
                    checkNotNull(root.onboardingSession()).viewModelStore,
                    viewModelFactory {
                        initializer {
                            OnboardingViewModel(
                                loadCatalog = StubLoadCatalog(),
                                saveProfile = save,
                                onFinished = root::onboardingFinished,
                                scope = childScope(),
                            )
                        }
                    },
                )[OnboardingViewModel::class]
            runCurrent()
            var cleared = false
            onboarding.addCloseable { cleared = true }

            onboarding.readyToFinish()
            onboarding.finish()
            runCurrent()

            assertEquals(RootViewState.Home(fourTabs, RootTab.ADVENTURE), root.state.value)
            assertEquals(1, save.saved.size)
            assertNull(onboarding.loaded.error)
            assertTrue(cleared)
            onboarding.finish()
            runCurrent()
            assertEquals(1, save.saved.size)
        }

    @Test
    fun `given onboarding's session, when the root is cleared, then its view models are cleared`() =
        runTest {
            val owner = ViewModelStore()
            val root =
                ViewModelProvider.create(
                    owner,
                    viewModelFactory {
                        initializer {
                            RootViewModel(
                                Store { null },
                                logUnavailable = { logged += it },
                                scope = childScope(),
                            )
                        }
                    },
                )[RootViewModel::class]
            runCurrent()
            val probe = probeIn(checkNotNull(root.onboardingSession()).viewModelStore)

            owner.clear()

            assertTrue(probe.cleared)
        }

    @Test
    fun `given loading, onboarding or the calm screen, when asking for the tabs' session, then there is none`() =
        runTest {
            val loading = RootViewModel(Store { null }, logUnavailable = { logged += it }, scope = childScope())
            assertNull(loading.tabsSession())
            assertNull(root(Store { null }).tabsSession())
            assertNull(root(Store { throw StubError() }).tabsSession())
        }

    @Test
    fun `given the tabs, when asking for their session again, then it is the same one, made once`() =
        runTest {
            val root = root(Store { family })
            val session = checkNotNull(root.tabsSession())

            root.select(RootTab.TIMELINE)

            assertSame(session, root.tabsSession())
        }

    @Test
    fun `given onboarding finished, when asking for the tabs' session, then there is one`() =
        runTest {
            val root = root(Store { null })
            root.onboardingFinished()

            assertNotNull(root.tabsSession())
        }

    @Test
    fun `given the tabs' session, when the root is cleared, then its view models are cleared`() =
        runTest {
            val owner = ViewModelStore()
            val root =
                ViewModelProvider.create(
                    owner,
                    viewModelFactory {
                        initializer {
                            RootViewModel(
                                Store { family },
                                logUnavailable = { logged += it },
                                scope = childScope(),
                            )
                        }
                    },
                )[RootViewModel::class]
            runCurrent()
            val probe = probeIn(checkNotNull(root.tabsSession()).viewModelStore)

            owner.clear()

            assertTrue(probe.cleared)
        }

    @Test
    fun `given the tabs, when selecting tabs, then whether Adventure shows follows, once per change`() =
        runTest {
            val root = root(Store { family })
            val seen = mutableListOf<Boolean>()
            backgroundScope.launch { root.shows(RootTab.ADVENTURE).toList(seen) }
            runCurrent()

            root.select(RootTab.MAP)
            runCurrent()
            root.select(RootTab.TIMELINE)
            runCurrent()
            root.backToAdventure()
            runCurrent()
            root.backToAdventure()
            runCurrent()

            assertEquals(listOf(true, false, true), seen)
        }

    @Test
    fun `given onboarding, when it finishes, then Adventure shows only from then`() =
        runTest {
            val root = root(Store { null })
            val seen = mutableListOf<Boolean>()
            backgroundScope.launch { root.shows(RootTab.ADVENTURE).toList(seen) }
            runCurrent()

            root.onboardingFinished()
            runCurrent()

            assertEquals(listOf(false, true), seen)
        }
}
