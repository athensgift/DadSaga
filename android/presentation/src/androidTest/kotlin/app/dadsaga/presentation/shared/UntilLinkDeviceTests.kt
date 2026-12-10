package app.dadsaga.presentation.shared

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What a screen keeps open itself ends when a link opens (ADR-0113 §6), with the tabs' saved state kept as
 * `RootScreen` keeps it. Run by hand on the emulator: `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class UntilLinkDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var links by mutableIntStateOf(0)
    private var tab by mutableStateOf("a")
    private lateinit var isOpen: MutableState<Boolean>

    private fun openOnTabA() {
        rule.setContent {
            val holder = rememberSaveableStateHolder()
            CompositionLocalProvider(LocalLinksOpened provides links) {
                holder.SaveableStateProvider(tab) { if (tab == "a") isOpen = rememberUntilLink { false } }
            }
        }
        rule.runOnIdle { isOpen.value = true }
    }

    private fun show(name: String) {
        rule.runOnIdle { tab = name }
        rule.waitForIdle()
    }

    @Test
    fun givenSomethingOpen_whenALinkOpensOnItsTab_thenItCloses() {
        openOnTabA()
        rule.runOnIdle { links += 1 }
        rule.runOnIdle { assertEquals(false, isOpen.value) }
    }

    @Test
    fun givenSomethingOpen_whenALinkTakesTheDadToAnotherTab_thenItIsClosedOnReturn() {
        openOnTabA()
        rule.runOnIdle {
            links += 1
            tab = "b"
        }
        show("a")
        rule.runOnIdle { assertEquals(false, isOpen.value) }
    }

    @Test
    fun givenSomethingOpen_whenTheDadLeavesItsTabWithNoLink_thenItIsStillOpenOnReturn() {
        openOnTabA()
        show("b")
        show("a")
        rule.runOnIdle { assertEquals(true, isOpen.value) }
    }
}
