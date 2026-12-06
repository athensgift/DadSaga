package app.dadsaga.designsystem

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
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
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs
import kotlin.math.roundToInt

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
    private fun Card(onClick: (() -> Unit)?) {
        QuestCard(
            title = TITLE,
            subtitle = SUBTITLE,
            icon = R.drawable.symbol_lightbulb_fill,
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
        show { Card(onClick = null) }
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
        show { Card(onClick = { taps++ }) }
        rule
            .onNodeWithText(TITLE)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertHasClickAction()
            .performClick()
        assertEquals(1, taps)
        rule.onAllNodesWithText(SUBTITLE).assertCountEquals(1)
    }

    @Test
    fun givenACardWithoutAClick_whenRead_thenItIsNoButton() {
        show { Card(onClick = null) }
        rule
            .onNodeWithText(TITLE)
            .assertHasNoClickAction()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Role))
    }

    @Test
    fun givenACard_whenItsTreeIsRead_thenItsIconsHaveNoNode() {
        show { Card(onClick = {}) }
        rule
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription), useUnmergedTree = true)
            .assertCountEquals(0)
        rule
            .onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Image), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Composable
    private fun TileCard(
        tag: String,
        skill: String?,
        subtitle: String,
    ) {
        QuestCard(
            title = TITLE,
            subtitle = subtitle,
            icon = R.drawable.symbol_lightbulb_fill,
            modifier = Modifier.testTag(tag),
            skill = skill,
        )
    }

    /** The tile's pixels, each colour channel in its own place, from the top left of the card's padding. */
    private fun tilePixels(tag: String): List<Int> {
        val pixels = rule.onNodeWithTag(tag).captureToImage().toPixelMap()
        val start = with(rule.density) { DSSpacing.m.dp.roundToPx() }
        val side = with(rule.density) { ICON_TILE_SIZE.dp.roundToPx() }
        return (start until start + side).flatMap { y ->
            (start until start + side).flatMap { x ->
                val color = pixels[x, y]
                listOf(color.red, color.green, color.blue).map { (it * CHANNEL_MAX).roundToInt() }
            }
        }
    }

    @Test
    fun givenACardWithASkillLine_whenDrawnAgain_thenItsTileIsTheTileOfACardWithout() {
        var subtitle by mutableStateOf(SUBTITLE)
        show {
            Column {
                TileCard(WITH_SKILL, SKILL, subtitle)
                TileCard(WITHOUT_SKILL, null, subtitle)
            }
        }
        // Drawn again, as scrolling or a press draws a card again on the phone. The skill line's small icon once
        // shared the tile's painter, and the tile came back with the small copy on it.
        subtitle = HINT
        rule.waitForIdle()
        val withSkill = tilePixels(WITH_SKILL)
        val withoutSkill = tilePixels(WITHOUT_SKILL)
        val unlike = withSkill.indices.count { abs(withSkill[it] - withoutSkill[it]) > CHANNEL_TOLERANCE }
        assertEquals(0, unlike)
    }

    @Composable
    private fun FoldedCard(onClick: () -> Unit) {
        QuestCard(
            title = TITLE,
            subtitle = SUBTITLE,
            icon = R.drawable.symbol_lightbulb_fill,
            modifier = Modifier.testTag(TAG),
            onClick = onClick,
            badge = BADGE,
            style = QuestCardStyle.BOSS,
            footnote = FOOTNOTE,
            hint = HINT,
            skill = SKILL,
            folded = true,
        )
    }

    @Test
    fun givenAFoldedCard_whenTalkBackReadsIt_thenItIsOneButtonWithItsTitleBadgeAndDoneLineOnly() {
        var taps = 0
        show { FoldedCard(onClick = { taps++ }) }
        rule
            .onNodeWithText(TITLE)
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.Text,
                    listOf(TITLE, BADGE, FOOTNOTE).map(::AnnotatedString),
                ),
            ).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()
        assertEquals(1, taps)
        rule.onAllNodesWithText(SUBTITLE).assertCountEquals(0)
        rule.onAllNodesWithText(HINT).assertCountEquals(0)
        rule
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    fun givenAFoldedCard_whenTheFontIsDoubled_thenItsDoneLineShowsAndItIsShorterThanTheWholeCard() {
        show(fontScale = 2f) {
            Column {
                FoldedCard(onClick = {})
                Card(onClick = {})
            }
        }
        rule.onNodeWithTag(TAG).assert(hasText(FOOTNOTE, substring = true))
        val folded = rule.onNodeWithTag(TAG).getBoundsInRoot()
        val whole = rule.onAllNodesWithText(SUBTITLE, substring = true)[0].getBoundsInRoot()
        assertTrue(folded.height < whole.height)
    }

    @Test
    fun givenAFoldedCard_whenTheFontIsDefault_thenItHasItsChevron_andAtTheAccessibilitySizesNone() {
        var scale by mutableFloatStateOf(1f)
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(scale)) {
                DadSagaTheme(darkTheme = false, increasedContrast = false) { FoldedCard(onClick = {}) }
            }
        }
        rule.onNodeWithTag(CHEVRON_TAG, useUnmergedTree = true).assertExists()
        scale = 2f
        rule.onAllNodesWithTag(CHEVRON_TAG, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun givenAFoldedCard_whenItOpens_thenItIsTheSameNodeAndItsSizeAnimates() {
        var folded by mutableStateOf(true)
        show {
            QuestCard(
                title = TITLE,
                subtitle = SUBTITLE,
                icon = R.drawable.symbol_lightbulb_fill,
                modifier = Modifier.testTag(TAG).animateContentSize(tween(ANIMATION_MILLIS, easing = LinearEasing)),
                onClick = { folded = false },
                footnote = FOOTNOTE,
                skill = SKILL,
                folded = folded,
            )
        }
        val card = rule.onNodeWithTag(TAG)
        val id = card.fetchSemanticsNode().id
        val foldedHeight = card.getBoundsInRoot().height
        rule.mainClock.autoAdvance = false
        card.performClick()
        rule.mainClock.advanceTimeBy(ANIMATION_MILLIS / 2L)
        val midway = card.getBoundsInRoot().height
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()

        assertEquals(id, rule.onNodeWithTag(TAG).fetchSemanticsNode().id)
        val wholeHeight = rule.onNodeWithTag(TAG).getBoundsInRoot().height
        assertTrue(foldedHeight < midway && midway < wholeHeight)
        rule.onNodeWithTag(TAG).assert(hasText(SUBTITLE))
    }

    @Test
    fun givenAPrimaryButton_whenTapped_thenItIsAButtonThatCallsOnce() {
        var taps = 0
        show { PrimaryButton(BUTTON, onClick = { taps++ }) }
        rule
            .onNodeWithText(BUTTON)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()
        assertEquals(1, taps)
    }

    @Test
    fun givenAPrimaryButtonSqueezed_whenLaidOut_thenItsTouchTargetIsStillAtLeast48Dp() {
        // Squeezed to 20 dp, below what its padding needs: Material keeps the touch area at the minimum.
        show { PrimaryButton(BUTTON, onClick = {}, modifier = Modifier.requiredHeight(SQUEEZED.dp)) }
        val touch = rule.onNodeWithText(BUTTON).fetchSemanticsNode().touchBoundsInRoot
        assertTrue(touch.height / rule.density.density >= MIN_TOUCH - TOLERANCE)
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
    private fun Stack() {
        AdaptiveStack(DSSpacing.m.dp, Modifier.testTag(TAG)) {
            Text(FIRST)
            Text(SECOND, Modifier.fillRest())
        }
    }

    @Test
    fun givenAnAdaptiveStack_whenTheFontIsDefault_thenItsViewsAreSideBySide() {
        show { Stack() }
        val first = rule.onNodeWithText(FIRST).getBoundsInRoot()
        val second = rule.onNodeWithText(SECOND).getBoundsInRoot()
        val stack = rule.onNodeWithTag(TAG).getBoundsInRoot()
        assertTrue(second.left >= first.right)
        assertEquals(stack.right, second.right)
    }

    @Test
    fun givenAnAdaptiveStack_whenTheFontIsDoubled_thenItsViewsStackWithSpaceAbove() {
        show(fontScale = 2f) { Stack() }
        val first = rule.onNodeWithText(FIRST).getBoundsInRoot()
        val second = rule.onNodeWithText(SECOND).getBoundsInRoot()
        val stack = rule.onNodeWithTag(TAG).getBoundsInRoot()
        assertTrue(second.top >= first.bottom)
        assertEquals(stack.width, second.width)
        // Within a pixel: 4 dp is 10.5 px on the emulator, and layout rounds to whole pixels.
        assertEquals(DSSpacing.xs.toFloat(), (first.top - stack.top).value, 1f / rule.density.density)
    }

    @Composable
    private fun Tile() {
        IconTile(painterResource(R.drawable.symbol_lightbulb_fill), DSColor.accent, Modifier.testTag(TAG))
        Text(LINE, style = DSFont.body.style, maxLines = 1)
    }

    @Test
    fun givenAnIconTile_whenTheFontIsDefault_thenItIsIOSsSize() {
        show { Tile() }
        val bounds = rule.onNodeWithTag(TAG, useUnmergedTree = true).getBoundsInRoot()
        assertEquals(36f, bounds.width.value, TOLERANCE)
    }

    @Test
    fun givenAnIconTile_whenTheFontIsDoubled_thenItGrowsAsBodyTextDoesNotLinearly() {
        show(fontScale = 2f) { Column { Tile() } }
        val tile = rule.onNodeWithTag(TAG, useUnmergedTree = true).getBoundsInRoot()
        val line = rule.onNodeWithText(LINE).getBoundsInRoot()
        // Body's line is 24 sp over 16 sp, the tile 36: the tile is 1.5 body lines at any scale, and under Android 14's
        // curve less than twice its default size.
        assertEquals(line.height.value * 1.5f, tile.width.value, 1f)
        assertTrue(tile.width.value < 36f * 2 - 1f)
    }

    @Test
    fun givenALabel_whenTheFontIsDoubled_thenItsIconIsAsTallAsTheCaptionsLine() {
        show(fontScale = 2f) {
            Column {
                IconLabel(LINE, painterResource(R.drawable.symbol_lightbulb_fill), DSColor.boss, Modifier.testTag(TAG))
            }
        }
        val label = rule.onNodeWithTag(TAG, useUnmergedTree = true).getBoundsInRoot()
        val text = rule.onNodeWithText(LINE, useUnmergedTree = true).getBoundsInRoot()
        val icon = label.width - text.width - DSSpacing.xs.dp
        assertEquals(text.height.value, icon.value, 1f)
        assertEquals(text.height.value, label.height.value, 1f)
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
        const val WITH_SKILL = "withSkill"
        const val WITHOUT_SKILL = "withoutSkill"
        const val CHANNEL_MAX = 255f

        /** Anti-aliasing at the tile's edge may differ by a step or two between two cards. */
        const val CHANNEL_TOLERANCE = 8
        const val LINE = "Γραμμή"
        const val SQUEEZED = 20f
        const val MIN_TOUCH = 48f
        const val TOLERANCE = 0.5f
        const val ANIMATION_MILLIS = 400
    }
}
