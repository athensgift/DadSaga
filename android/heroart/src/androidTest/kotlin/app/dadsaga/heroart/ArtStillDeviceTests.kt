package app.dadsaga.heroart

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.designsystem.DadSagaTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/**
 * The avatars drawn still into a bitmap, off screen, against the same figure drawn on screen in the dark theme
 * (ADR-0122 §5): the same pixels, the legendary items' glow included. Run by hand on the emulator:
 * `./gradlew :heroart:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class ArtStillDeviceTests {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val hero =
        StillFigure.Hero(
            HeroStyle.HERO,
            AvatarSkin.MEDIUM_LIGHT,
            null,
            listOf(HeroItem.BLOCKS, HeroItem.MEGA_BAG),
            medals = 3,
        )

    @Test
    fun givenTheHeroWithGlowingGear_whenDrawnStill_thenTheBitmapIsTheFigureOnScreen() {
        val still = drawStill(hero)
        val onScreen =
            drawOnScreen(hero) {
                val features = HeroFeatures(hairColor = hero.skin.naturalHair)
                val equipment = HeroEquipment(hero.items, hero.medals)
                HeroFigure(hero.style, hero.skin, features, equipment, HeroPose.REST, isCheering = false, it)
            }
        assertAlike(onScreen, still)
    }

    @Test
    fun givenAChild_whenDrawnStill_thenTheBitmapIsTheFigureOnScreen() {
        val child = StillFigure.Child(ChildStage.TODDLER, ChildGender.GIRL, AvatarSkin.MEDIUM_LIGHT, emptySet())
        val still = drawStill(child)
        val onScreen =
            drawOnScreen(child) {
                ChildFigure(child.stage, child.gender, child.skin, child.traits, HeroPose.REST, isCheering = false, it)
            }
        assertAlike(onScreen, still)
    }

    @Test
    fun givenTwoFigures_whenDrawnStill_thenEachIsInItsFrameAndTheRestIsClear() {
        val bitmap =
            runBlocking {
                ArtStill.draw(
                    context,
                    WIDTH * 2,
                    HEIGHT,
                    listOf(
                        PlacedFigure(hero, 0f, 0f, HEIGHT.toFloat()),
                        PlacedFigure(
                            StillFigure.Child(ChildStage.BABY, ChildGender.BOY, AvatarSkin.DARK, emptySet()),
                            WIDTH.toFloat(),
                            HEIGHT / 2f,
                            HEIGHT / 2f,
                        ),
                    ),
                )
            }
        try {
            assertEquals(Bitmap.Config.ARGB_8888, bitmap.config)
            assertTrue("the hero is drawn", opaque(bitmap, 0, WIDTH, 0, HEIGHT) > 0)
            assertTrue("the child is drawn", opaque(bitmap, WIDTH, WIDTH * 2, HEIGHT / 2, HEIGHT) > 0)
            assertEquals("nothing above the child", 0, opaque(bitmap, WIDTH + WIDTH / 4, WIDTH * 2, 0, HEIGHT / 4))
        } finally {
            bitmap.recycle()
        }
    }

    private fun drawStill(figure: StillFigure): Bitmap =
        runBlocking {
            val width = (HEIGHT * figure.aspectRatio).toInt()
            ArtStill.draw(context, width, HEIGHT, listOf(PlacedFigure(figure, 0f, 0f, HEIGHT.toFloat())))
        }

    private fun drawOnScreen(
        still: StillFigure,
        figure: @Composable (Modifier) -> Unit,
    ): Bitmap {
        rule.setContent {
            DadSagaTheme(darkTheme = true, increasedContrast = false) {
                val height = with(LocalDensity.current) { HEIGHT.toDp() }
                Box(Modifier.testTag(TAG).background(androidx.compose.ui.graphics.Color.Black)) {
                    figure(
                        Modifier.size(height * still.aspectRatio.toFloat(), height),
                    )
                }
            }
        }
        val map = rule.onNodeWithTag(TAG).captureToImage().toPixelMap()
        val bitmap = Bitmap.createBitmap(map.width, map.height, Bitmap.Config.ARGB_8888)
        for (y in 0 until map.height) for (x in 0 until map.width) bitmap.setPixel(x, y, map[x, y].toArgbInt())
        return bitmap
    }

    /**
     * Within a few levels on average where the figure is, both on black: rounding and the layer's own blur differ, the
     * art doesn't.
     */
    private fun assertAlike(
        expected: Bitmap,
        drawn: Bitmap,
    ) {
        val actual = Bitmap.createBitmap(drawn.width, drawn.height, Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(actual).apply {
            drawColor(android.graphics.Color.BLACK)
            drawBitmap(drawn, 0f, 0f, null)
        }
        var difference = 0L
        var counted = 0
        val width = minOf(expected.width, actual.width)
        val height = minOf(expected.height, actual.height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val a = expected.getPixel(x, y)
                val b = actual.getPixel(x, y)
                if (a == android.graphics.Color.BLACK && b == android.graphics.Color.BLACK) continue
                difference += channels(a).zip(channels(b)).sumOf { (p, q) -> abs(p - q) }
                counted++
            }
        }
        assertTrue("the figure is drawn", counted > width * height / 10)
        val mean = difference.toDouble() / (counted * 4)
        assertTrue("mean difference $mean per channel", mean < MAX_MEAN_DIFFERENCE)
    }

    private fun opaque(
        bitmap: Bitmap,
        left: Int,
        right: Int,
        top: Int,
        bottom: Int,
    ): Int {
        var count = 0
        for (y in top until bottom) {
            for (x in left until right) if (bitmap.getPixel(x, y) ushr ALPHA_SHIFT > 0) count++
        }
        return count
    }

    private fun channels(argb: Int) = listOf(24, 16, 8, 0).map { argb shr it and 0xFF }

    private fun androidx.compose.ui.graphics.Color.toArgbInt(): Int =
        android.graphics.Color.argb(alpha, red, green, blue)

    private companion object {
        const val TAG = "figure"
        const val HEIGHT = 480
        const val WIDTH = 330
        const val ALPHA_SHIFT = 24
        const val MAX_MEAN_DIFFERENCE = 6.0
    }
}
