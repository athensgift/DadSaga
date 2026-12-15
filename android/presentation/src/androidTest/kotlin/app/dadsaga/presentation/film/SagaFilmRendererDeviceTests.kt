package app.dadsaga.presentation.film

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.application.FindPhotoSubjectUseCase
import app.dadsaga.application.GetPhotoUseCase
import app.dadsaga.domain.SagaFilmTiming
import app.dadsaga.filmkit.FilmEncoder
import app.dadsaga.filmkit.FilmError
import app.dadsaga.filmkit.MusicSource
import app.dadsaga.presentation.film.rendering.SagaFilmRenderer
import app.dadsaga.presentation.film.rendering.ScrimRamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs

/**
 * A short film of every kind of card, made by the renderer and read back (ADR-0122 §8): each card where its scene is,
 * in Greek and in English, light words on the scrim over a photo, the music under it, progress rising to 1 on the main
 * thread, and a cancel that leaves no file. At a third of the film's size, so it is quick. Run by hand on the emulator:
 * `ANDROID_SERIAL=emulator-5570 ./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class SagaFilmRendererDeviceTests {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val directory = File(context.cacheDir, "TestFilms")
    private val tone = FilmTestMedia.tone(File(context.cacheDir, "tone.wav"), 3.0)

    /** A light blue photo with no face, as tall as the film, so it fills the frame: the words must read over it. */
    private val photo = FilmTestMedia.photo(1152, 2048, Color.rgb(170, 200, 235))

    private val scenes =
        listOf(
            SagaFilmScene(SECONDS, SampleFilm.opening),
            SagaFilmScene(SECONDS, SampleFilm.chapter),
            SagaFilmScene(SECONDS, SampleFilm.first("photo")),
            SagaFilmScene(SECONDS, SampleFilm.boss(null)),
            SagaFilmScene(SECONDS, SagaFilmCard.Photo("photo")),
            SagaFilmScene(SECONDS, SampleFilm.credits),
        )

    private fun renderer(language: String) =
        renderer(FilmTestMedia.inLanguage(context, language)) { timeline, file, progress ->
            FilmEncoder().encode(timeline, file, progress)
        }

    private fun renderer(
        context: Context,
        encode: suspend (app.dadsaga.filmkit.FilmTimeline, File, (Double) -> Unit) -> Unit,
    ) = SagaFilmRenderer(
        context,
        GetPhotoUseCase { id, _ -> photo.takeIf { id == "photo" } },
        FindPhotoSubjectUseCase { null },
        { MusicSource.of(tone) },
        directory,
        pixelScale = 1.0 / 3,
        progressDispatcher = Dispatchers.Main,
        encode = encode,
    )

    @After
    fun tidy() {
        directory.deleteRecursively()
        tone.delete()
    }

    @Test
    fun givenAFilmOfEveryCard_whenRenderedInGreekAndEnglish_thenEachCardIsWhereItsSceneIsAndTheLanguagesDiffer() =
        runBlocking<Unit> {
            val frames =
                listOf("el", "en").associateWith { language ->
                    val values = mutableListOf<Double>()
                    val file = renderer(language).render(SampleFilm.script(scenes)) { values += it }
                    assertTrue(file.exists())
                    assertEquals("DadSaga-Nikos.mp4", file.name)
                    assertEquals(1.0, values.last(), 0.0)
                    assertEquals(values.sorted(), values)
                    assertTrue(hasAudio(file))
                    middles(file).also { file.delete() }
                }
            for ((language, middle) in frames) {
                // The scenes in order: opening, chapter, first, boss, photo alone, credits.
                val first = middle[2]
                val alone = middle[4]
                for ((name, frame) in listOf(
                    "opening" to middle[0],
                    "chapter" to middle[1],
                    "boss" to middle[3],
                    "credits" to middle[5],
                )) {
                    // A card of words: its dark ground at the corner, light words on it.
                    assertTrue("$language $name ground", near(frame.getPixel(2, 2), GROUND, 10))
                    assertTrue("$language $name words", count(frame) { brightness(it) > 170 } > 100)
                }
                // Over the photo: the photo above, the scrim below with light words on it.
                assertTrue("$language first photo", near(first.getPixel(first.width / 2, 20), PHOTO, 14))
                val scrim = first.getPixel(2, first.height - 3)
                assertTrue("$language scrim", brightness(scrim) < brightness(PHOTO) * (1 - ScrimRamp.alphaAt(1.0)) + 12)
                val band = Bitmap.createBitmap(first, 0, first.height * 2 / 3, first.width, first.height / 3)
                assertTrue("$language light words", count(band) { brightness(it) > 225 } > 60)
                // A photo alone has no scrim.
                assertTrue("$language alone", near(alone.getPixel(2, alone.height - 3), PHOTO, 14))
            }
            val greek = frames.getValue("el")
            val english = frames.getValue("en")
            for (scene in listOf(1, 2, 5)) {
                assertTrue("scene $scene", differing(greek[scene], english[scene]) > 200)
            }
            frames.values.flatten().forEach(Bitmap::recycle)
        }

    @Test
    fun givenAFilmBeingRendered_whenCancelled_thenItStopsAndLeavesNoFile() =
        runBlocking<Unit> {
            val film = async(Dispatchers.Default) { renderer("en").render(SampleFilm.script(scenes)) {} }
            delay(1_500)
            film.cancelAndJoin()
            assertTrue(directory.listFiles().orEmpty().isEmpty())
        }

    @Test
    fun givenAnEncoderThatEndsAsTheCancelLands_whenRendered_thenTheFilmIsDeleted() =
        runBlocking<Unit> {
            var made: File? = null
            val film =
                async(Dispatchers.Default) {
                    renderer(context) { _, file, progress ->
                        file.writeText("film")
                        made = file
                        progress(1.0)
                        // Finishing the file: the cancel lands here and is seen only once the encoder returns.
                        Thread.sleep(500)
                    }.render(SampleFilm.script(scenes)) {}
                }
            delay(200)
            film.cancelAndJoin()
            assertFalse(made!!.exists())
        }

    @Test
    fun givenAnEarlierFilm_whenAnotherIsRendered_thenBothAreLeftAndDiscardingOneLeavesTheOther() =
        runBlocking<Unit> {
            val renderer = renderer(context) { _, file, _ -> file.writeText("film") }
            val earlier = renderer.render(SampleFilm.script(scenes)) {}
            val later = renderer.render(SampleFilm.script(scenes)) {}

            assertTrue(earlier.exists())
            renderer.discard(earlier)
            renderer.discard(earlier)

            assertTrue(later.exists())
            assertEquals(listOf(later.parentFile), directory.listFiles().orEmpty().toList())
        }

    @Test
    fun givenFilmsLeftBehind_whenTheLeftoversAreDiscarded_thenNoneIsLeft() =
        runBlocking<Unit> {
            val renderer = renderer(context) { _, file, _ -> file.writeText("film") }
            repeat(2) { renderer.render(SampleFilm.script(scenes)) {} }

            renderer.discardLeftoverFilms()

            assertTrue(directory.listFiles().orEmpty().isEmpty())
        }

    @Test
    fun givenAnEncoderThatFails_whenRendered_thenTheErrorComesBackAndNoFilmIsLeft() =
        runBlocking<Unit> {
            val failure =
                runCatching {
                    renderer(context) { _, file, _ ->
                        file.writeText("half a film")
                        throw IllegalStateException("encoder failed")
                    }.render(SampleFilm.script(scenes)) {}
                }.exceptionOrNull()

            assertEquals("encoder failed", failure?.message)
            assertTrue(directory.listFiles().orEmpty().isEmpty())
        }

    @Test
    fun givenAPhoneOutOfRoom_whenRendered_thenTheRenderersOwnErrorAndNoFilmIsLeft() =
        runBlocking<Unit> {
            val failure =
                runCatching {
                    renderer(context) { _, file, _ ->
                        file.writeText("half a film")
                        throw FilmError.NotEnoughSpace(java.io.IOException("ENOSPC"))
                    }.render(SampleFilm.script(scenes)) {}
                }.exceptionOrNull()

            assertTrue(failure.toString(), failure is SagaFilmRenderException.NotEnoughSpace)
            assertTrue(directory.listFiles().orEmpty().isEmpty())
        }

    /** The frame in the middle of each scene. */
    private fun middles(file: File): List<Bitmap> {
        val retriever = MediaMetadataRetriever()
        retriever.setDataSource(file.path)
        val frames = SagaFilmTiming.frames(SECONDS, 30)
        return try {
            scenes.indices.map { retriever.getFrameAtIndex(it * frames + frames / 2)!! }
        } finally {
            retriever.release()
        }
    }

    private fun hasAudio(file: File): Boolean {
        val extractor = MediaExtractor()
        extractor.setDataSource(file.path)
        return try {
            (0 until extractor.trackCount).any {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("audio/")
            }
        } finally {
            extractor.release()
        }
    }

    private fun count(
        bitmap: Bitmap,
        test: (Int) -> Boolean,
    ): Int {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return pixels.count(test)
    }

    private fun differing(
        a: Bitmap,
        b: Bitmap,
    ): Int {
        var count = 0
        for (y in 0 until a.height step 2) {
            for (x in 0 until a.width step 2) {
                if (!near(
                        a.getPixel(x, y),
                        b.getPixel(x, y),
                        40,
                    )
                ) {
                    count++
                }
            }
        }
        return count
    }

    private fun brightness(color: Int) = (Color.red(color) + Color.green(color) + Color.blue(color)) / 3

    private fun near(
        a: Int,
        b: Int,
        tolerance: Int,
    ) = abs(Color.red(a) - Color.red(b)) <= tolerance &&
        abs(Color.green(a) - Color.green(b)) <= tolerance &&
        abs(Color.blue(a) - Color.blue(b)) <= tolerance

    private operator fun <T> List<T>.component6(): T = this[5]

    private companion object {
        const val SECONDS = 2.0
        val GROUND = Color.rgb(0x14, 0x13, 0x1C)
        val PHOTO = Color.rgb(170, 200, 235)
    }
}
