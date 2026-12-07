package app.dadsaga.presentation.map

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.LocalizedText.Verbatim
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import app.dadsaga.presentation.shared.ChildTab
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * The map's screen (ADR-0106 §6), with fixed states and a recorder. Run by hand on the emulator:
 * `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class MapScreenDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resourcesInAppLanguage()

    private fun LocalizedText.string(): String = resolve(resources)

    /** What the screen asked, in order, the world chosen and Adventure together. */
    private val asked = mutableListOf<String>()

    private val actions =
        object : MapActions {
            override fun retry() {
                asked += "retry"
            }

            override fun selectChild(id: UUID) {
                asked += "child $id"
            }

            override fun choose(worldID: String) {
                asked += "choose $worldID"
            }
        }

    private fun show(
        state: MapViewState,
        fontScale: Float = 1f,
    ) {
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                DadSagaTheme(darkTheme = false, increasedContrast = false) {
                    MapScreen(state, actions, onWorldChosen = { asked += "adventure" })
                }
            }
        }
        rule.waitForIdle()
    }

    private fun stop(
        id: String,
        number: Int,
        status: WorldStatus,
        isShown: Boolean = false,
    ) = WorldStop(
        id = id,
        number = number,
        title = Verbatim("World $id"),
        tagline = Verbatim("Tagline $id"),
        ageRange = Strings.monthsRange(number, number + 8),
        status = status,
        idealLine = if (status == WorldStatus.AHEAD) Strings.ideallyFromMonths(number) else null,
        progress = if (status == WorldStatus.AHEAD) null else Strings.questsCount(number),
        tag = if (status == WorldStatus.CURRENT) Strings.youAreHere else null,
        isShown = isShown,
    )

    private val niko = ChildTab(UUID.randomUUID(), Verbatim("Νίκος"))
    private val eleni = ChildTab(UUID.randomUUID(), Verbatim("Ελένη"))

    private fun content(several: Boolean = false) =
        MapContent(
            subtitle = if (several) null else Verbatim("Νίκος · 10"),
            childTabs = if (several) listOf(niko, eleni) else emptyList(),
            selectedChildID = niko.id,
            selectedChildLine = if (several) Verbatim("Νίκος · 10") else null,
            stops =
                listOf(
                    stop("w1", 1, WorldStatus.VISITED),
                    stop("w2", 2, WorldStatus.CURRENT, isShown = true),
                    stop("w3", 3, WorldStatus.AHEAD),
                ),
        )

    private fun button(id: String) =
        rule.onNode(
            hasText("World $id") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button),
            useUnmergedTree = false,
        )

    @Test
    fun givenAMap_whenShown_thenTheTitleIsAHeadingAndEachStopIsOneButtonSelectedOnlyWhenShown() {
        show(MapViewState.Loaded(content()))

        rule.onNode(hasText(Strings.worldMap.string()) and isHeading()).assertIsDisplayed()
        rule.onNodeWithText("Νίκος · 10").assertIsDisplayed()
        button("w1").assertIsNotSelected()
        button("w2").assertIsSelected()
        // One node per stop: its ages, tag and lines are read with it.
        button("w2").assert(hasText(Strings.youAreHere.string()))
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("World w3"))
        button("w3").assertIsNotSelected()
        button("w3").assert(hasText(Strings.ideallyFromMonths(3).string()))
    }

    @Test
    fun givenAMap_whenAStopIsTapped_thenItsWorldIsChosenBeforeAdventureShows() {
        show(MapViewState.Loaded(content()))

        button("w1").performClick()

        assertEquals(listOf("choose w1", "adventure"), asked)
    }

    @Test
    fun givenAMap_whenShown_thenNoMarkerNumberIsInTheTree() {
        show(MapViewState.Loaded(content()))

        // "1" is the marker's number alone; the stops' own texts never say it by itself.
        rule.onAllNodesWithText("1", useUnmergedTree = true).assertCountEquals(0)
        rule.onAllNodesWithText("2", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun givenAFailedRead_whenTryAgainIsTapped_thenTheScreenAsks() {
        show(MapViewState.Failed(Strings.contentFailedToLoad, Strings.tryAgain))

        rule.onNodeWithText(Strings.contentFailedToLoad.string()).assertIsDisplayed()
        rule.onNodeWithText(Strings.tryAgain.string()).performClick()

        assertEquals(listOf("retry"), asked)
    }

    @Test
    fun givenTwoChildren_whenAnotherIsTapped_thenTheScreenAsksForHerMap() {
        show(MapViewState.Loaded(content(several = true)))

        rule.onNodeWithText("Νίκος · 10").assertIsDisplayed()
        rule.onNodeWithText("Ελένη").performClick()

        assertEquals(listOf("child ${eleni.id}"), asked)
    }

    @Test
    fun givenTheLargestFont_whenShown_thenEveryStopStaysOneButton() {
        show(MapViewState.Loaded(content()), fontScale = 2f)

        rule.onNode(hasScrollAction()).performScrollToNode(hasText("World w3"))
        button("w3").assertIsDisplayed()
        button("w3").assert(hasText(Strings.monthsRange(3, 11).string()))
    }
}
