package app.dadsaga.designsystem

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What the components show TalkBack and how they lay out at the font sizes (ADR-0092 §6). Run by hand on the emulator:
 * `./gradlew :designsystem:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class ComponentsDeviceTests {
    @get:Rule
    val rule = createComposeRule()

    private fun show(
        fontScale: Float = 1f,
        content: @Composable () -> Unit,
    ) {
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                DadSagaTheme(darkTheme = false, increasedContrast = false, content = content)
            }
        }
    }

    @Composable
    private fun card(onClick: (() -> Unit)?) {
        QuestCard(
            title = TITLE,
            subtitle = SUBTITLE,
            icon = painterResource(R.drawable.symbol_lightbulb_fill),
            onClick = onClick,
            badge = BADGE,
            style = QuestCardStyle.BOSS,
            footnote = FOOTNOTE,
            hint = HINT,
            skill = SKILL,
        )
    }

    @Test
    fun givenACardWithEveryLine_whenTalkBackReadsIt_thenItIsOneNodeWithEveryLineInOrder() {
        show { card(onClick = null) }
        rule
            .onNodeWithText(TITLE)
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.Text,
                    listOf(TITLE, BADGE, SUBTITLE, SKILL, HINT, FOOTNOTE).map(::AnnotatedString),
                ),
            )
        rule.onAllNodesWithText(SUBTITLE).assertCountEquals(1)
    }

    @Test
    fun givenACardWithAClick_whenTapped_thenItIsOneButtonThatCallsItOnce() {
        var taps = 0
        show { card(onClick = { taps++ }) }
        rule
            .onNodeWithText(TITLE)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertHasClickAction()
            .assertHeightIsAtLeast(MIN_TOUCH.dp)
            .performClick()
        assertEquals(1, taps)
        rule.onAllNodesWithText(SUBTITLE).assertCountEquals(1)
    }

    @Test
    fun givenACardWithoutAClick_whenRead_thenItIsNoButton() {
        show { card(onClick = null) }
        rule
            .onNodeWithText(TITLE)
            .assertHasNoClickAction()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Role))
    }

    @Test
    fun givenACard_whenItsTreeIsRead_thenItsIconsHaveNoNode() {
        show { card(onClick = {}) }
        rule
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription), useUnmergedTree = true)
            .assertCountEquals(0)
        rule
            .onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Image), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    fun givenAPrimaryButton_whenTapped_thenItCallsOnceAndIsAtLeastATouchTargetHigh() {
        var taps = 0
        show { PrimaryButton(BUTTON, onClick = { taps++ }, modifier = Modifier.testTag(TAG)) }
        rule
            .onNodeWithText(BUTTON)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertHeightIsAtLeast(MIN_TOUCH.dp)
            .performClick()
        assertEquals(1, taps)
        val touch = rule.onNodeWithText(BUTTON).fetchSemanticsNode().touchBoundsInRoot
        val density = rule.density.density
        assertTrue(touch.height / density >= MIN_TOUCH)
    }

    @Test
    fun givenADisabledPrimaryButton_whenTapped_thenNothingHappens() {
        var taps = 0
        show { PrimaryButton(BUTTON, onClick = { taps++ }, enabled = false) }
        rule.onNodeWithText(BUTTON).assertIsNotEnabled().performClick()
        assertEquals(0, taps)
    }

    @Test
    fun givenACardTitle_whenTheFontIsDefault_thenTheBadgeIsBesideTheTitle() {
        show { CardTitle(TITLE, DSColor.boss, Modifier.testTag(TAG), badge = BADGE) }
        val title = rule.onNodeWithText(TITLE, useUnmergedTree = true).getBoundsInRoot()
        val badge = rule.onNodeWithText(BADGE, useUnmergedTree = true).getBoundsInRoot()
        val row = rule.onNodeWithTag(TAG).getBoundsInRoot()
        assertTrue(badge.top < title.bottom)
        assertTrue(badge.left >= title.right)
        assertEquals(row.right, badge.right)
    }

    @Test
    fun givenACardTitle_whenTheFontIsDoubled_thenTheBadgeIsUnderTheTitle() {
        show(fontScale = 2f) { CardTitle(TITLE, DSColor.boss, badge = BADGE) }
        val title = rule.onNodeWithText(TITLE, useUnmergedTree = true).getBoundsInRoot()
        val badge = rule.onNodeWithText(BADGE, useUnmergedTree = true).getBoundsInRoot()
        assertTrue(badge.top >= title.bottom)
        assertEquals(title.left, badge.left)
    }

    @Composable
    private fun stack() {
        AdaptiveStack(DSSpacing.m.dp, Modifier.testTag(TAG)) {
            Text(FIRST)
            Text(SECOND, Modifier.fillRest())
        }
    }

    @Test
    fun givenAnAdaptiveStack_whenTheFontIsDefault_thenItsViewsAreSideBySide() {
        show { stack() }
        val first = rule.onNodeWithText(FIRST).getBoundsInRoot()
        val second = rule.onNodeWithText(SECOND).getBoundsInRoot()
        val stack = rule.onNodeWithTag(TAG).getBoundsInRoot()
        assertTrue(second.left >= first.right)
        assertEquals(stack.right, second.right)
    }

    @Test
    fun givenAnAdaptiveStack_whenTheFontIsDoubled_thenItsViewsStackWithSpaceAbove() {
        show(fontScale = 2f) { stack() }
        val first = rule.onNodeWithText(FIRST).getBoundsInRoot()
        val second = rule.onNodeWithText(SECOND).getBoundsInRoot()
        val stack = rule.onNodeWithTag(TAG).getBoundsInRoot()
        assertTrue(second.top >= first.bottom)
        assertEquals(stack.width, second.width)
        // Within a pixel: 4 dp is 10.5 px on the emulator, and layout rounds to whole pixels.
        assertEquals(DSSpacing.xs.toFloat(), (first.top - stack.top).value, 1f / rule.density.density)
    }

    @Composable
    private fun tile() {
        IconTile(painterResource(R.drawable.symbol_lightbulb_fill), DSColor.accent, Modifier.testTag(TAG))
    }

    @Test
    fun givenAnIconTile_whenTheFontIsDefault_thenItIsIOSsSize() {
        show { tile() }
        val bounds = rule.onNodeWithTag(TAG, useUnmergedTree = true).getBoundsInRoot()
        assertEquals(36f, bounds.width.value, TOLERANCE)
    }

    @Test
    fun givenAnIconTile_whenTheFontIsDoubled_thenItGrowsWithTheText() {
        show(fontScale = 2f) { tile() }
        val bounds = rule.onNodeWithTag(TAG, useUnmergedTree = true).getBoundsInRoot()
        assertTrue(bounds.width.value > 36f + TOLERANCE)
    }

    private companion object {
        const val TITLE = "Ο Πρώτος Πυρετός"
        const val SUBTITLE = "Δεν είσαι μόνος."
        const val BADGE = "BOSS"
        const val SKILL = "Υπομονή"
        const val HINT = "Ο καναπές είναι παγίδα"
        const val FOOTNOTE = "Το έκανες 1 φορά"
        const val BUTTON = "Συνέχεια"
        const val FIRST = "Πρώτο"
        const val SECOND = "Δεύτερο"
        const val TAG = "subject"
        const val MIN_TOUCH = 48f
        const val TOLERANCE = 0.5f
    }
}
