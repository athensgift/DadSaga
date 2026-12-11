package app.dadsaga.presentation.film.rendering

import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.dadsaga.application.FindPhotoSubjectUseCase
import app.dadsaga.application.GetPhotoUseCase
import app.dadsaga.domain.PhotoFraming
import app.dadsaga.domain.PhotoRegion
import app.dadsaga.domain.SagaFilmTiming
import app.dadsaga.filmkit.FilmMotion
import app.dadsaga.filmkit.FilmPhoto
import app.dadsaga.filmkit.FilmSpec
import app.dadsaga.presentation.film.FilmTestMedia
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The film's photo loader (ADR-0122 §6): what it asks the analyzer, and what a photo that can't be read becomes. */
@RunWith(AndroidJUnit4::class)
class SagaFilmPhotoLoaderDeviceTests {
    private val photo = FilmTestMedia.photo(1152, 2048, Color.rgb(170, 200, 235))
    private var asked = 0

    private fun loader(
        data: ByteArray? = photo,
        framing: PhotoFraming? = null,
        decode: ((ByteArray) -> android.graphics.Bitmap?)? = null,
    ): SagaFilmPhotoLoader {
        val getPhoto = GetPhotoUseCase { _, _ -> data }
        val findSubject =
            FindPhotoSubjectUseCase {
                asked += 1
                framing
            }
        return decode?.let { SagaFilmPhotoLoader(getPhoto, findSubject, it) }
            ?: SagaFilmPhotoLoader(getPhoto, findSubject)
    }

    private fun load(
        loader: SagaFilmPhotoLoader,
        glide: SagaFilmTiming.Glide?,
    ): FilmPhoto = runBlocking { loader.photo("photo", FilmSpec.VERTICAL, glide) }

    @Test
    fun givenReduceMotion_whenAPhotoIsLoaded_thenTheAnalyzerIsNeverAskedAndThePhotoStaysStill() {
        val loaded = load(loader(), glide = null)

        assertEquals(0, asked)
        assertNull(loaded.motion)
        assertEquals(1152, loaded.bitmap.width)
        loaded.bitmap.recycle()
    }

    @Test
    fun givenNoPhoto_whenLoaded_thenItIsBlackAndGlidesAsTheSceneWould() {
        val loaded = load(loader(data = null), SagaFilmTiming.Glide.OUTWARD)

        assertEquals(Color.BLACK, loaded.bitmap.getPixel(0, 0))
        val glide = loaded.motion as FilmMotion.KenBurns
        assertEquals(SagaFilmMotion.CLOSE_UP.zoom, glide.start.zoom, 0.0)
        assertEquals(1.0, glide.end.zoom, 0.0)
        loaded.bitmap.recycle()
    }

    @Test
    fun givenAPhotoWhosePixelsCantBeRead_whenLoaded_thenItIsBlackAndGlidesAsTheSceneWould() {
        val loaded = load(loader(decode = { null }), SagaFilmTiming.Glide.INWARD)

        assertEquals(Color.BLACK, loaded.bitmap.getPixel(1, 1))
        val glide = loaded.motion as FilmMotion.KenBurns
        assertEquals(1.0, glide.start.zoom, 0.0)
        assertEquals(SagaFilmMotion.CLOSE_UP.zoom, glide.end.zoom, 0.0)
        loaded.bitmap.recycle()
    }

    @Test
    fun givenAChildInAPhotoThatWouldGlideOut_whenLoaded_thenTheCameraMovesInOnTheChild() {
        val child = PhotoFraming(PhotoRegion.of(0.6, 0.2, 0.2, 0.15), showsChild = true)

        val loaded = load(loader(framing = child), SagaFilmTiming.Glide.OUTWARD)

        assertEquals(1, asked)
        val glide = loaded.motion as FilmMotion.KenBurns
        assertEquals(1.0, glide.start.zoom, 0.0)
        assertTrue(glide.end.zoom > 1.0)
        assertTrue(glide.end.centerX > 0.5)
        loaded.bitmap.recycle()
    }
}
