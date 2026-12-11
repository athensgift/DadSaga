package app.dadsaga.presentation.root

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/**
 * The root's screen with fixed states and no view model (ADR-0096 §10): the bar and the rail, a tap, Back, the calm
 * screen, the tabs' slot and onboarding's (ADR-0097 §5). Run by hand on the emulator:
 * `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class RootScreenDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resourcesInAppLanguage()

    private fun LocalizedText.string(): String = resolve(resources)

    private val tabs =
        listOf(
            RootTabItem(RootTab.ADVENTURE, Strings.adventure),
            RootTabItem(RootTab.MAP, Strings.map),
            RootTabItem(RootTab.TIMELINE, Strings.timeline),
            RootTabItem(RootTab.SETTINGS, Strings.settings),
        )

    private val unavailable =
        RootViewState.Unavailable(Strings.weCouldntOpenYourSaga, Strings.sagaUnavailableMessage, Strings.tryAgain)

    private val selected = mutableListOf<RootTab>()
    private var backs = 0
    private var retries = 0

    /** [frame], when given, is the size the screen is laid out in, in place of the emulator's window. */
    private fun show(
        state: State<RootViewState>,
        size: DpSize = PHONE,
        fontScale: Float = 1f,
        frame: DpSize? = null,
        language: String? = null,
        outside: @Composable () -> Unit = {},
    ) {
        val locale = language?.let { DeviceConfigurationOverride.Locales(LocaleList(it)) }
        val font = DeviceConfigurationOverride.FontScale(fontScale)
        rule.setContent {
            DeviceConfigurationOverride(if (locale == null) font else locale then font) {
                DadSagaTheme(darkTheme = false, increasedContrast = false) {
                    outside()
                    RootScreen(
                        state = state.value,
                        modifier = if (frame == null) Modifier else Modifier.requiredSize(frame),
                        windowSize = size,
                        onRetry = { retries += 1 },
                        onSelect = { selected += it },
                        onBackToAdventure = { backs += 1 },
                        onboardingContent = { Text(ONBOARDING_STUB) },
                        tabContent = { Text(it.title.string()) },
                    )
                }
            }
        }
    }

    private fun show(
        state: RootViewState,
        size: DpSize = PHONE,
        fontScale: Float = 1f,
        frame: DpSize? = null,
        language: String? = null,
        outside: @Composable () -> Unit = {},
    ) = show(mutableStateOf(state), size, fontScale, frame, language, outside)

    /** The tab's item: its label is one of two nodes with its text, the other the slot's stand-in for the tab. */
    private fun item(tab: RootTabItem) = rule.onAllNodesWithText(tab.title.string()).filterToOne(hasClickAction())

    /** The four items in order, Adventure selected: in a row for the bar, in a column for the rail. */
    private fun assertTabs(
        size: DpSize,
        rail: Boolean,
    ) {
        show(RootViewState.Home(tabs, RootTab.ADVENTURE), size)

        item(tabs[0]).assertIsSelected()
        tabs.drop(1).forEach { item(it).assertIsNotSelected() }
        val bounds = tabs.map { item(it).fetchSemanticsNode().boundsInRoot }
        val inARow = bounds.zipWithNext().all { (a, b) -> a.left < b.left && a.top == b.top }
        val inAColumn = bounds.zipWithNext().all { (a, b) -> a.top < b.top && a.left == b.left }
        assertTrue(if (rail) inAColumn else inARow)
    }

    @Test
    fun givenAPhoneUpright_whenShowingHome_thenTheTabsAreABar() = assertTabs(PHONE, rail = false)

    @Test
    fun givenAPhoneOnItsSide_whenShowingHome_thenTheTabsAreStillABar() = assertTabs(PHONE_ON_ITS_SIDE, rail = false)

    @Test
    fun givenATablet_whenShowingHome_thenTheTabsAreARail() = assertTabs(TABLET, rail = true)

    @Test
    fun givenHome_whenTappingMap_thenItSelectsMap() {
        show(RootViewState.Home(tabs, RootTab.ADVENTURE))

        item(tabs[1]).performClick()

        assertEquals(listOf(RootTab.MAP), selected)
    }

    @Test
    fun givenMapSelected_whenPressingBack_thenItReturnsToAdventure() {
        show(RootViewState.Home(tabs, RootTab.MAP))

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

        assertEquals(1, backs)
    }

    @Test
    fun givenAdventureSelected_whenPressingBack_thenTheRootLeavesItToTheSystem() {
        var outsideBacks = 0
        show(RootViewState.Home(tabs, RootTab.ADVENTURE), outside = { BackHandler { outsideBacks += 1 } })

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

        assertEquals(0, backs)
        assertEquals(1, outsideBacks)
    }

    @Test
    fun givenTheCalmScreen_whenShown_thenItHasItsThreeTextsTheTitleAsAHeadingAndOneAction() {
        show(unavailable)

        rule.onNodeWithText(Strings.weCouldntOpenYourSaga.string()).assert(isHeading())
        rule
            .onNodeWithText(Strings.sagaUnavailableMessage.string())
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Heading))
        rule.onAllNodes(hasClickAction()).assertCountEquals(1)
        rule.onNodeWithText(Strings.tryAgain.string()).performClick()
        assertEquals(1, retries)
    }

    @Test
    fun givenTheCalmScreenAtFontScale2_whenScrollingToTryAgain_thenItCanBeTapped() {
        show(unavailable, fontScale = 2f, frame = PHONE_ON_ITS_SIDE)
        // A phone on its side: at this size the button starts below the fold.
        rule.onNodeWithText(Strings.tryAgain.string()).assertIsNotDisplayed()

        rule.onNodeWithText(Strings.tryAgain.string()).performScrollTo().performClick()

        assertEquals(1, retries)
    }

    /**
     * Each label whole on one line at the largest font scale, in [language], and never below its size at a scale of
     * 1: the label is the text inside its item, not the slot's stand-in.
     */
    private fun assertLabelsWhole(
        size: DpSize,
        frame: DpSize?,
        language: String,
    ) {
        show(RootViewState.Home(tabs, RootTab.ADVENTURE), size, fontScale = 2f, frame = frame, language = language)
        val inLanguage =
            InstrumentationRegistry.getInstrumentation().targetContext.let {
                it.createConfigurationContext(
                    Configuration(it.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) },
                )
            }
        for (item in tabs) {
            val title = item.title.resolve(inLanguage.resources)
            val node =
                rule
                    .onNode(hasText(title) and hasAnyAncestor(hasClickAction()), useUnmergedTree = true)
                    .fetchSemanticsNode()
            val layouts = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            val layout = layouts.single()
            assertEquals("$language: $title on one line", 1, layout.lineCount)
            assertFalse("$language: $title cut", layout.isLineEllipsized(0) || layout.hasVisualOverflow)
            // At a scale of 2, the label style's size halved in sp is its size at a scale of 1.
            val floor = Typography().labelMedium.fontSize.value / 2
            assertTrue("$language: $title below its default size", layout.layoutInput.style.fontSize.value >= floor)
        }
    }

    @Test
    fun givenTheLargestFontScaleInGreek_whenShowingTheBarOnANarrowPhone_thenEachLabelIsWhole() =
        assertLabelsWhole(NARROW_PHONE, frame = NARROW_PHONE, language = "el")

    @Test
    fun givenTheLargestFontScaleInEnglish_whenShowingTheBarOnANarrowPhone_thenEachLabelIsWhole() =
        assertLabelsWhole(NARROW_PHONE, frame = NARROW_PHONE, language = "en")

    @Test
    fun givenTheLargestFontScaleInGreek_whenShowingTheRail_thenEachLabelIsWhole() =
        assertLabelsWhole(TABLET, frame = null, language = "el")

    @Test
    fun givenTheLargestFontScaleInEnglish_whenShowingTheRail_thenEachLabelIsWhole() =
        assertLabelsWhole(TABLET, frame = null, language = "en")

    @Test
    fun givenEachTab_whenSelected_thenTheSlotDrawsIt() {
        val state = mutableStateOf<RootViewState>(RootViewState.Home(tabs, RootTab.ADVENTURE))
        show(state)

        for (item in tabs) {
            state.value = RootViewState.Home(tabs, item.tab)
            rule.onAllNodesWithText(item.title.string()).filterToOne(!hasClickAction()).assertExists()
        }
    }

    @Test
    fun givenOnboarding_whenShown_thenItDrawsTheOnboardingSlot() {
        show(RootViewState.Onboarding)
        rule.onNodeWithText(ONBOARDING_STUB).assertExists()
        rule.onAllNodes(isHeading()).assertCountEquals(0)
    }

    private companion object {
        const val ONBOARDING_STUB = "Onboarding"
        val PHONE = DpSize(411.dp, 891.dp)
        val NARROW_PHONE = DpSize(360.dp, 640.dp)
        val PHONE_ON_ITS_SIDE = DpSize(891.dp, 411.dp)
        val TABLET = DpSize(1280.dp, 800.dp)
    }
}
