package app.dadsaga.heroart

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.dadsaga.designsystem.ColorPair
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtVector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The children's pixels at points the model gives, the cheer on the test's clock, and the TalkBack node (ADR-0094 §6),
 * with the system's animations off: still, at rest (ADR-0095 §1). [AvatarMotionDeviceTests] has them moving.
 * Run by hand on the emulator: `./gradlew :heroart:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class ChildAvatarDeviceTests {
    @get:Rule
    val rule = stillComposeRule()

    private fun capture(): PixelMap = rule.onNodeWithTag(TAG).captureToImage().toPixelMap()

    private fun draw(
        stage: ChildStage,
        gender: ChildGender = ChildGender.BOY,
        traits: Set<ChildTrait> = emptySet(),
        dark: Boolean = false,
        cheerTrigger: () -> Int = { 0 },
    ) {
        rule.setContent {
            DadSagaTheme(darkTheme = dark, increasedContrast = false) {
                ChildAvatar(
                    stage,
                    gender,
                    SKIN,
                    Modifier.testTag(TAG),
                    size = SIZE,
                    cheerTrigger = cheerTrigger(),
                    traits = traits,
                )
            }
        }
    }

    private fun figure(
        stage: ChildStage,
        traits: Set<ChildTrait> = emptySet(),
        isCheering: Boolean = false,
    ): ArtNode = ChildFigureArt.figure(stage, ChildGender.BOY, SKIN, traits, HeroPose.REST, isCheering)

    private fun ArtNode.at(
        path: List<String>,
        point: ArtVector = ArtVector.ZERO,
    ) = at(listOf("child") + path, ChildFigureArt.CANVAS, point)

    private fun assertColor(
        pixels: PixelMap,
        point: ArtVector,
        pair: ColorPair,
        dark: Boolean = false,
    ) = assertColor(pixels, point, ChildFigureArt.CANVAS, pair, dark)

    @Test
    fun givenABaby_whenDrawn_thenTheDummyIsTealAndTheStarLightOnTheRomper() {
        val node = figure(ChildStage.BABY)
        draw(ChildStage.BABY)
        val pixels = capture()
        assertColor(pixels, node.at(listOf("face", "dummy", "shield"), SHIELD_EDGE), HeroInk.TEAL.pair)
        // The star's centre, highlight at 0.85 over the romper: lighter than the romper beside it.
        val star = pixels.at(node.at(listOf("torso", "star")), ChildFigureArt.CANVAS)
        val romper = pixels.at(node.at(listOf("torso"), BESIDE_STAR), ChildFigureArt.CANVAS)
        assertNotEquals(romper, star)
        assertTrue("star $star, romper $romper", star.blue > romper.blue + LIGHTER)
    }

    @Test
    fun givenAToddler_whenDrawn_thenTheShoesAreLeather() {
        val node = figure(ChildStage.TODDLER)
        draw(ChildStage.TODDLER)
        val pixels = capture()
        for (side in listOf("left", "right")) {
            assertColor(pixels, node.at(listOf("legs", "shoe.$side")), HeroInk.LEATHER.pair)
        }
    }

    @Test
    fun givenDarkMode_whenAToddlerIsDrawn_thenTheBibIsTheDarkShade() {
        val node = figure(ChildStage.TODDLER)
        draw(ChildStage.TODDLER, dark = true)
        assertColor(
            capture(),
            node.at(listOf("torso", "bib"), BIB_BELOW_BUTTONS),
            ChildStage.TODDLER.clothesPair(ChildStage.Clothes.SHADE),
            dark = true,
        )
    }

    @Test
    fun givenARaisedTrigger_whenTheClockRuns_thenTheKidCheersAtOnceAndIsBackAtRest450msLater() {
        // The raised hands are behind the head, as on iOS; the shadow narrows from 40 to 26 and shows the cheer.
        val shadowEdge = shadowEdge()
        var trigger by mutableIntStateOf(0)
        rule.mainClock.autoAdvance = false
        draw(ChildStage.KID) { trigger }
        rule.mainClock.advanceTimeByFrame()
        val ground = capture()[0, 0]
        assertNotEquals("at rest, the shadow is wide", ground, capture().at(shadowEdge, ChildFigureArt.CANVAS))

        trigger = 1
        // A frame for the trigger's effect to start the cheer, one to draw it.
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
        assertEquals("cheering, the shadow is narrow", ground, capture().at(shadowEdge, ChildFigureArt.CANVAS))

        rule.mainClock.advanceTimeBy(CHEER_MILLIS - MARGIN_MILLIS)
        assertEquals("still cheering", ground, capture().at(shadowEdge, ChildFigureArt.CANVAS))

        rule.mainClock.advanceTimeBy(MARGIN_MILLIS)
        rule.mainClock.advanceTimeByFrame()
        assertNotEquals("back at rest", ground, capture().at(shadowEdge, ChildFigureArt.CANVAS))
    }

    @Test
    fun givenAnimationsOff_whenTheClockRuns_thenTheChildStandsStill() {
        rule.mainClock.autoAdvance = false
        draw(ChildStage.KID)
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        val first = capture()
        rule.mainClock.advanceTimeBy(STILL_MILLIS)
        val later = capture()
        assertTrue("the same pixels", first.buffer.contentEquals(later.buffer))
    }

    @Test
    fun givenAChildFirstComposedWithARaisedTrigger_whenTheClockRuns_thenItDoesNotCheer() {
        rule.mainClock.autoAdvance = false
        draw(ChildStage.KID) { 3 }
        repeat(FRAMES) { rule.mainClock.advanceTimeByFrame() }
        rule.waitForIdle()
        val pixels = capture()
        assertNotEquals("the shadow is wide", pixels[0, 0], pixels.at(shadowEdge(), ChildFigureArt.CANVAS))
    }

    /** The shadow's edge: inside the shadow at rest (40 wide), outside it cheering (26), clear of the shoes. */
    private fun shadowEdge() =
        ArtVector(
            ChildFigureArt.CANVAS.width / 2 + SHADOW_EDGE_X,
            ChildFigureArt.CANVAS.height / 2 + 54,
        )

    @Test
    fun givenADescription_whenTalkBackReadsTheChild_thenItIsOneImageWithNoAction() {
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                ChildAvatar(
                    ChildStage.KID,
                    ChildGender.GIRL,
                    SKIN,
                    Modifier.testTag(TAG),
                    contentDescription = DESCRIPTION,
                )
            }
        }
        rule
            .onNodeWithTag(TAG)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(DESCRIPTION)))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Image))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    private companion object {
        const val TAG = "child"
        const val DESCRIPTION = "Ελένη"
        val SKIN = AvatarSkin.MEDIUM
        val SIZE = 320.dp
        const val CHEER_MILLIS = 450L
        const val MARGIN_MILLIS = 50L
        const val FRAMES = 3
        const val STILL_MILLIS = 1500L
        const val LIGHTER = 0.1f
        const val SHADOW_EDGE_X = 17.5

        /** On the shield, left of the ring (4 wide), in the shield's frame. */
        val SHIELD_EDGE = ArtVector(-4.0, 0.0)

        /** Left of the star, on the romper, in the torso's frame. */
        val BESIDE_STAR = ArtVector(-11.0, 0.0)

        /** Below the buttons, inside the bib (16 × 12), in the bib's frame. */
        val BIB_BELOW_BUTTONS = ArtVector(0.0, 3.0)
    }
}
