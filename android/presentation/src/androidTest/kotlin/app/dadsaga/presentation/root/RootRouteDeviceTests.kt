package app.dadsaga.presentation.root

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.dadsaga.designsystem.DadSagaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

/**
 * The root's screen with its view model and the Activity's lifecycle (ADR-0096 §3): the store is read again only when
 * the screen starts after a stop, as iOS's `onChange(of: scenePhase)`, never at the first start. Run by hand on the
 * emulator: `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class RootRouteDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun givenAStoreThatFails_whenTheScreenStartsThenStopsAndStartsAgain_thenItReadsOnceAtFirstAndOnceAfterTheStop() {
        val reads = AtomicInteger(0)
        val logged = AtomicInteger(0)
        val root =
            RootViewModel(
                getProfile = {
                    reads.incrementAndGet()
                    error("The store didn't open.")
                },
                logUnavailable = { logged.incrementAndGet() },
            )
        rule.setContent {
            DadSagaTheme(
                darkTheme = false,
                increasedContrast = false,
            ) { RootRoute(root, NO_ONBOARDING) }
        }
        rule.waitForIdle()

        assertEquals(1, reads.get())
        assertEquals(1, logged.get())

        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.waitForIdle()

        assertEquals(2, reads.get())
        assertEquals(2, logged.get())
    }

    private companion object {
        /** The store fails, so onboarding never opens. */
        val NO_ONBOARDING = object : ViewModelProvider.Factory {}
    }
}
