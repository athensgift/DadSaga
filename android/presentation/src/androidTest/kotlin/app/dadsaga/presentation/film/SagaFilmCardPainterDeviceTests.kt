package app.dadsaga.presentation.film

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.designsystem.DSFilmInk
import app.dadsaga.designsystem.DSFilmLayout
import app.dadsaga.designsystem.DSTint
import app.dadsaga.presentation.film.rendering.SagaFilmCardPainter
import app.dadsaga.presentation.film.rendering.ScrimRamp
import app.dadsaga.presentation.shared.CompanionStage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/**
 * The film's cards drawn on `Canvas` (ADR-0122 §4), in Greek and English, vertical and wide: a card of words on its
 * ground inside its margins, a card over a photo clear above its scrim, light words on it. Run by hand on the emulator:
 * `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class SagaFilmCardPainterDeviceTests {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun draw(
        card: SagaFilmCard,
        language: String = "en",
        format: SagaFilmFormat = SagaFilmFormat.VERTICAL,
    ): Bitmap {
        val inLanguage = FilmTestMedia.inLanguage(context, language)
        val (width, height) = if (format == SagaFilmFormat.VERTICAL) 1080 to 1920 else 1920 to 1080
        return runBlocking { SagaFilmCardPainter(inLanguage, inLanguage.resources).draw(card, width, height) }
    }

    private val wordCards =
        listOf(
            SampleFilm.opening,
            SampleFilm.chapter,
            SampleFilm.first(null),
            SampleFilm.boss(null),
            SampleFilm.credits,
        )

    @Test
    fun givenEachCardOfWords_whenDrawnInBothLanguagesAndFormats_thenItIsOnItsGroundWithWordsInsideItsMargins() {
        for (format in SagaFilmFormat.entries) {
            for (language in listOf("el", "en")) {
                for (card in wordCards) {
                    val bitmap = draw(card, language, format)
                    val name = "${card::class.simpleName} $language $format"
                    val tall = bitmap.height > bitmap.width
                    val margin = bitmap.width * (if (tall) DSFilmLayout.tallSide else DSFilmLayout.wideMargin)
                    // Clear of everything but the ground: the edges outside half the side margins.
                    assertEdgesAreGround(bitmap, (margin / 2).toInt(), name)
                    assertTrue("$name has words", count(bitmap) { brightness(it) > WORDS } > MIN_WORD_PIXELS)
                    bitmap.recycle()
                }
            }
        }
    }

    @Test
    fun givenACardInGreekAndInEnglish_whenDrawn_thenTheWordsDiffer() {
        for (card in listOf(SampleFilm.chapter, SampleFilm.credits, SampleFilm.first(null))) {
            val greek = draw(card, "el")
            val english = draw(card, "en")
            assertFalse("${card::class.simpleName}", greek.sameAs(english))
            greek.recycle()
            english.recycle()
        }
    }

    @Test
    fun givenACardOverAPhoto_whenDrawn_thenItIsClearAboveTheScrimAndItsWordsAreLightOnIt() {
        for (format in SagaFilmFormat.entries) {
            for (card in listOf(SampleFilm.first("p"), SampleFilm.boss("p"))) {
                val bitmap = draw(card, "el", format)
                val name = "${card::class.simpleName} $format"
                // The upper half shows the photo untouched.
                for (y in 0 until bitmap.height / 2 step 8) {
                    for (x in 0 until bitmap.width step 8) {
                        assertEquals(
                            "$name at $x,$y",
                            0,
                            Color.alpha(bitmap.getPixel(x, y)),
                        )
                    }
                }
                // The bottom edge is the solid scrim, at the alpha chosen for Canvas.
                val solid = Color.alpha(bitmap.getPixel(2, bitmap.height - 2))
                assertEquals(name, ScrimRamp.alphaAt(1.0) * 255, solid.toDouble(), 1.5)
                // White words in the lower third.
                val lower = Bitmap.createBitmap(bitmap, 0, bitmap.height * 2 / 3, bitmap.width, bitmap.height / 3)
                assertTrue(name, count(lower) { Color.alpha(it) == 255 && brightness(it) > WORDS } > MIN_WORD_PIXELS)
                lower.recycle()
                bitmap.recycle()
            }
        }
    }

    @Test
    fun givenTheOpening_whenDrawn_thenTheFamilyStandsAboveTheName() {
        val bitmap = draw(SampleFilm.opening)
        val upper = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height / 2)
        // Skin and clothes: colours that are neither the ground nor grey words.
        assertTrue(count(upper) { saturation(it) > 0.3f } > MIN_FIGURE_PIXELS)
        upper.recycle()
        bitmap.recycle()
    }

    @Test
    fun givenAChildOnTheWay_whenTheOpeningIsDrawn_thenTheMarkStandsWhereTheChildWould() {
        val card = SampleFilm.opening.copy(family = SampleFilm.family(CompanionStage.ON_THE_WAY))
        val bitmap = draw(card)
        val accent =
            Color.rgb(
                DSTint.accent.dark shr 16 and 0xFF,
                DSTint.accent.dark shr 8 and 0xFF,
                DSTint.accent.dark and 0xFF,
            )
        assertTrue(count(bitmap) { near(it, accent) } > MIN_MARK_PIXELS)
        bitmap.recycle()
    }

    @Test
    fun givenAnEmojiThePhoneCantDraw_whenTheFirstIsDrawn_thenItIsLeftOutRatherThanABox() {
        val unknown = draw(SampleFilm.first(null).copy(emoji = "󰀁"))
        val another = draw(SampleFilm.first(null).copy(emoji = "󰀂"))
        val known = draw(SampleFilm.first(null))
        assertTrue(unknown.sameAs(another))
        assertFalse(unknown.sameAs(known))
        listOf(unknown, another, known).forEach(Bitmap::recycle)
    }

    @Test
    fun givenAnEmojiThePhoneCantDraw_whenTheFirstIsDrawnOverAPhoto_thenItIsLeftOutRatherThanABox() {
        val unknown = draw(SampleFilm.first("photo").copy(emoji = "\uDB80\uDC01"))
        val another = draw(SampleFilm.first("photo").copy(emoji = "\uDB80\uDC02"))
        val known = draw(SampleFilm.first("photo"))
        assertTrue(unknown.sameAs(another))
        assertFalse(unknown.sameAs(known))
        listOf(unknown, another, known).forEach(Bitmap::recycle)
    }

    private fun assertEdgesAreGround(
        bitmap: Bitmap,
        edge: Int,
        name: String,
    ) {
        for (y in 0 until bitmap.height step 4) {
            for (x in (0 until edge) + (bitmap.width - edge until bitmap.width)) {
                assertEquals("$name at $x,$y", ground, bitmap.getPixel(x, y))
            }
        }
    }

    private val ground =
        Color.rgb(
            DSFilmInk.ground shr 16 and 0xFF,
            DSFilmInk.ground shr 8 and 0xFF,
            DSFilmInk.ground and 0xFF,
        )

    private fun count(
        bitmap: Bitmap,
        test: (Int) -> Boolean,
    ): Int {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return pixels.count(test)
    }

    private fun brightness(color: Int) = (Color.red(color) + Color.green(color) + Color.blue(color)) / 3

    private fun saturation(color: Int): Float = FloatArray(3).also { Color.colorToHSV(color, it) }[1]

    private fun near(
        a: Int,
        b: Int,
    ) = abs(Color.red(a) - Color.red(b)) < 8 && abs(Color.green(a) - Color.green(b)) < 8 &&
        abs(Color.blue(a) - Color.blue(b)) < 8

    private companion object {
        const val WORDS = 160
        const val MIN_WORD_PIXELS = 500
        const val MIN_FIGURE_PIXELS = 5_000
        const val MIN_MARK_PIXELS = 200
    }
}
