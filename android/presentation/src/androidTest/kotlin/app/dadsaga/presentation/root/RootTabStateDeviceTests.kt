package app.dadsaga.presentation.root

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.localization.Strings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A tab's saved state, its scroll and an open row, when the window passes from the bar to the rail and back
 * (ADR-0096 §5), and the place each of the two leaves for the tab. Run by hand on the emulator:
 * `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class RootTabStateDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val tabs =
        listOf(
            RootTabItem(RootTab.ADVENTURE, Strings.adventure),
            RootTabItem(RootTab.MAP, Strings.map),
            RootTabItem(RootTab.TIMELINE, Strings.timeline),
            RootTabItem(RootTab.SETTINGS, Strings.settings),
        )

    private var tab by mutableStateOf(RootTab.SETTINGS)

    @Composable
    private fun Root(
        size: DpSize,
        tabContent: @Composable (RootTabItem) -> Unit = { TabWithState(it.tab) },
    ) {
        DadSagaTheme(darkTheme = false, increasedContrast = false) {
            RootScreen(
                state = RootViewState.Home(tabs, tab),
                windowSize = size,
                onRetry = {},
                onSelect = {},
                onBackToAdventure = {},
                onboardingContent = {},
                tabContent = tabContent,
            )
        }
    }

    /** A page longer than the window, with a row that opens. */
    @Composable
    private fun TabWithState(tab: RootTab) {
        var isOpen by rememberSaveable { mutableStateOf(false) }
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.testTag(PAGE).verticalScroll(rememberScrollState())) { Box(Modifier.height(3000.dp)) }
            Text("$tab ${if (isOpen) "open" else "closed"}", Modifier.testTag(ROW).clickable { isOpen = !isOpen })
        }
    }

    private fun openAndScroll() {
        rule.onNodeWithTag(ROW).performClick()
        rule.onNodeWithTag(PAGE).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, SCROLL) }
        assertOpenAndScrolled(RootTab.SETTINGS)
    }

    private fun assertOpenAndScrolled(tab: RootTab) {
        rule.onNodeWithText("$tab open").assertExists()
        assertEquals(SCROLL, scroll())
    }

    private fun scroll(): Float {
        val page = rule.onNodeWithTag(PAGE).fetchSemanticsNode()
        return page.config[SemanticsProperties.VerticalScrollAxisRange].value()
    }

    @Test
    fun givenATabWithState_whenTheBarBecomesARailAndBack_thenItKeepsIt() {
        var size by mutableStateOf(PHONE)
        rule.setContent { Root(size) }
        openAndScroll()

        size = TABLET
        assertOpenAndScrolled(RootTab.SETTINGS)

        size = PHONE
        assertOpenAndScrolled(RootTab.SETTINGS)
    }

    /** As a new window size does in the app: the Activity is made again, with the other layout. */
    @Test
    fun givenATabWithState_whenRecreatedWithARailAndBackWithABar_thenItKeepsIt() {
        // Not a state: the new size is only read by the composition made again.
        var size = PHONE
        val restoration = StateRestorationTester(rule)
        restoration.setContent { Root(size) }
        openAndScroll()

        size = TABLET
        restoration.emulateSavedInstanceStateRestore()
        assertOpenAndScrolled(RootTab.SETTINGS)

        size = PHONE
        restoration.emulateSavedInstanceStateRestore()
        assertOpenAndScrolled(RootTab.SETTINGS)
    }

    @Test
    fun givenATabWithState_whenTheBarBecomesARailOnAnotherTab_thenEachTabKeepsItsOwn() {
        var size by mutableStateOf(PHONE)
        rule.setContent { Root(size) }
        openAndScroll()

        tab = RootTab.MAP
        rule.onNodeWithText("${RootTab.MAP} closed").assertExists()
        size = TABLET
        rule.onNodeWithText("${RootTab.MAP} closed").assertExists()
        assertEquals(0f, scroll())

        tab = RootTab.SETTINGS
        assertOpenAndScrolled(RootTab.SETTINGS)
    }

    /** A tab that fills its place, and its safe area inside it. */
    @Composable
    private fun TabWithSafeArea() {
        Box(Modifier.testTag(PAGE).fillMaxSize()) {
            Box(Modifier.safeDrawingPadding()) { Box(Modifier.testTag(SAFE).fillMaxSize()) }
        }
    }

    @Test
    fun givenTheBar_whenShown_thenItsScaffoldTakesTheSystemBarsForTheTab() {
        rule.setContent { Root(PHONE) { TabWithSafeArea() } }

        val window = rule.onRoot().fetchSemanticsNode().boundsInRoot
        val tab = bounds(PAGE)
        assertTrue("below the status bar: $tab", tab.top > 0f)
        assertTrue("above the bar: $tab in $window", tab.bottom < window.bottom)
        assertEquals(tab, bounds(SAFE))
    }

    /** The rail takes the start inset, a cutout's too, and leaves the tab the others with the whole height. */
    @Test
    fun givenTheRailInAWindowWithInsets_whenShown_thenTheTabTakesEachButTheStartOnes() {
        val insets =
            WindowInsetsCompat
                .Builder()
                .setInsets(WindowInsetsCompat.Type.systemBars(), Insets.of(0, TOP, END, BOTTOM))
                .setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(START, 0, 0, 0))
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, KEYBOARD))
                .build()
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(insets)) {
                Box(Modifier.testTag(WINDOW).fillMaxSize()) { Root(TABLET) { TabWithSafeArea() } }
            }
        }

        val window = bounds(WINDOW)
        val tab = bounds(PAGE)
        assertTrue("after the inset and the rail: $tab", tab.left > START)
        assertEquals(window.copy(left = tab.left), tab)
        assertEquals(Rect(tab.left, TOP.toFloat(), tab.right - END, tab.bottom - KEYBOARD), bounds(SAFE))
    }

    private fun bounds(tag: String): Rect = rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private companion object {
        const val PAGE = "page"
        const val ROW = "row"
        const val SAFE = "safe"
        const val WINDOW = "window"
        const val SCROLL = 200f
        const val START = 100
        const val TOP = 50
        const val END = 70
        const val BOTTOM = 40
        const val KEYBOARD = 600
        val PHONE = DpSize(411.dp, 891.dp)
        val TABLET = DpSize(1280.dp, 800.dp)
    }
}
