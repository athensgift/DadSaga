package app.dadsaga.presentation.root

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.dadsaga.application.GetPreferencesUseCase
import app.dadsaga.application.GetProfileUseCase
import app.dadsaga.application.StubError
import app.dadsaga.application.profile
import app.dadsaga.domain.Appearance
import app.dadsaga.domain.Child
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.Preferences
import app.dadsaga.presentation.onboarding.childScope
import app.dadsaga.presentation.shared.AppearanceChoice
import app.dadsaga.presentation.shared.PreferencesChoice
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The root's preferences, and the root after a start over, an import, and while a copy works (ADR-0109 §3, §9).
 * Kotlin only: iOS's root rebuilds its tabs by identity, Android's by its generation and sessions.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RootSagaGoneTests {
    private val family: PlayerProfile = profile(listOf(Child(name = "Nikos", birthDay = null)))
    private val reads = mutableListOf<String>()
    private var gone = 0
    private var stored: PlayerProfile? = family

    private val getProfile =
        GetProfileUseCase {
            reads += "profile"
            stored
        }

    private val getPreferences =
        GetPreferencesUseCase {
            reads += "preferences"
            Preferences(Appearance.DARK, hapticsEnabled = false)
        }

    private fun TestScope.root(): RootViewModel =
        RootViewModel(
            getProfile,
            logUnavailable = {},
            getPreferences = getPreferences,
            onSagaGone = { gone += 1 },
            scope = childScope(),
        ).also { runCurrent() }

    private class Probe : ViewModel() {
        var cleared = false

        override fun onCleared() {
            cleared = true
        }
    }

    private fun probeIn(store: ViewModelStore): Probe =
        ViewModelProvider.create(store, viewModelFactory { initializer { Probe() } })[Probe::class]

    @Test
    fun `given stored preferences, when the root starts, then it reads them before the profile and holds them`() =
        runTest {
            val root = root()

            assertEquals(listOf("preferences", "profile"), reads)
            assertEquals(PreferencesChoice(AppearanceChoice.DARK, isHapticsEnabled = false), root.preferences.value)
        }

    @Test
    fun `given the calm screen, when trying again, then only the profile is read again`() =
        runTest {
            stored = null
            val failing = GetProfileUseCase { throw StubError() }
            val root =
                RootViewModel(failing, logUnavailable = {}, getPreferences = getPreferences, scope = childScope())
            runCurrent()

            root.retry()
            runCurrent()

            assertEquals(listOf("preferences"), reads)
        }

    @Test
    fun `given the tabs, when Settings changes a preference, then the root shows it at once`() =
        runTest {
            val root = root()
            val light = PreferencesChoice(AppearanceChoice.LIGHT, isHapticsEnabled = true)

            root.preferencesChanged(light)

            assertEquals(light, root.preferences.value)
        }

    @Test
    fun `given the tabs, when starting over, then their session ends, the choice is forgotten and onboarding opens`() =
        runTest {
            val root = root()
            val probe = probeIn(checkNotNull(root.tabsSession()).viewModelStore)

            root.startedOver()

            assertTrue(probe.cleared)
            assertEquals(1, gone)
            assertEquals(RootViewState.Onboarding, root.state.value)
            assertTrue(root.onboardingSession() != null)
        }

    @Test
    fun `given Settings shown, when a saga is imported, then the tabs open anew on Adventure as a new generation`() =
        runTest {
            val root = root()
            val session = checkNotNull(root.tabsSession())
            val probe = probeIn(session.viewModelStore)
            root.select(RootTab.SETTINGS)

            root.sagaImported()

            val home = root.state.value as RootViewState.Home
            assertEquals(RootTab.ADVENTURE, home.selectedTab)
            assertEquals(1, home.generation)
            assertTrue(probe.cleared)
            assertEquals(1, gone)
            assertNotSame(session, root.tabsSession())
        }

    @Test
    fun `given onboarding, when a saga is imported, then its session ends and the tabs open`() =
        runTest {
            stored = null
            val root = root()
            val probe = probeIn(checkNotNull(root.onboardingSession()).viewModelStore)

            root.sagaImported()

            assertTrue(probe.cleared)
            assertTrue(root.state.value is RootViewState.Home)
            assertEquals(1, gone)
        }

    @Test
    fun `given the tabs held, when another tab is chosen, then nothing changes until they are let go`() =
        runTest {
            val root = root()
            root.select(RootTab.SETTINGS)

            root.setTabsHeld(true)
            root.select(RootTab.MAP)
            assertEquals(RootTab.SETTINGS, (root.state.value as RootViewState.Home).selectedTab)

            root.setTabsHeld(false)
            root.select(RootTab.MAP)
            assertEquals(RootTab.MAP, (root.state.value as RootViewState.Home).selectedTab)
        }

    @Test
    fun `given onboarding, when starting over or holding the tabs, then nothing changes`() =
        runTest {
            stored = null
            val root = root()

            root.startedOver()
            root.setTabsHeld(true)

            assertEquals(RootViewState.Onboarding, root.state.value)
            assertEquals(0, gone)
        }
}
