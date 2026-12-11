package app.dadsaga.presentation.film.rendering

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import app.dadsaga.application.FindPhotoSubjectUseCase
import app.dadsaga.application.GetPhotoUseCase
import app.dadsaga.application.StoredPhoto
import app.dadsaga.domain.PhotoFraming
import app.dadsaga.domain.SagaFilmTiming
import app.dadsaga.filmkit.FilmPhoto
import app.dadsaga.filmkit.FilmSpec
import java.io.IOException
import java.nio.ByteBuffer

/**
 * Decodes a scene's photo for the film, as the store keeps it, and aims its glide at its subject: iOS's
 * `SagaFilmPhotoLoader` (ADR-0047 §3, ADR-0122 §6).
 */
internal class SagaFilmPhotoLoader(
    private val getPhoto: GetPhotoUseCase,
    private val findSubject: FindPhotoSubjectUseCase,
    /** Decodes a photo's file; `null` when its pixels can't be read. Tests give their own. */
    private val decode: (ByteArray) -> Bitmap? = ::decodeSoftware,
) {
    /**
     * The photo, upright and already decoded, so the encoder never decodes on a frame. It is asked for at the size the
     * store keeps, a little over the film's 1920, and `:filmkit` scales it as it draws.
     *
     * A photo that can't be read comes back black: a first's or a boss's scene keeps its words on the dark, and the
     * film is still made (ADR-0037 §2). A photo shown alone was checked before the film started and left out
     * (ADR-0075), so black alone is only the last resort, for a file whose header reads and whose pixels don't.
     *
     * The subject is looked for here, one clip ahead of the one being written, so it costs the film no time of its own;
     * before the photo is decoded, so no bitmap waits while it is looked at, and none is lost to a cancel: nothing
     * suspends once the bitmap exists. [glide] is the way the photo glides when no child is found in it; `null` for a
     * photo that stays still, whose subject isn't looked for.
     */
    suspend fun photo(
        id: String,
        spec: FilmSpec,
        glide: SagaFilmTiming.Glide?,
    ): FilmPhoto {
        val data = getPhoto.execute(id, StoredPhoto.LONGEST_SIDE) ?: return blank(glide)
        val framing: PhotoFraming? = glide?.let { findSubject.execute(data) }
        val image = decode(data) ?: return blank(glide)
        if (glide == null) return FilmPhoto(image)
        return FilmPhoto(image, SagaFilmMotion.motion(glide, framing, image.width, image.height, spec))
    }

    /** A 2 × 2 black picture, gliding as the scene would have. */
    private fun blank(glide: SagaFilmTiming.Glide?): FilmPhoto =
        FilmPhoto(
            Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).apply { eraseColor(BLACK) },
            glide?.let { SagaFilmMotion.motion(it, SagaFilmMotion.CLOSE_UP) },
        )

    private companion object {
        const val BLACK = 0xFF shl 24
    }
}

/** A software bitmap (the film blurs it for the backdrop), upright as the file says; `null` when it can't be read. */
private fun decodeSoftware(data: ByteArray): Bitmap? =
    try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(data))) { decoder, _, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } catch (_: IOException) {
        null
    }
