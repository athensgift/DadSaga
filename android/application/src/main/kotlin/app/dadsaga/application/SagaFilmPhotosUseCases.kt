package app.dadsaga.application

import app.dadsaga.domain.PhotoFraming
import app.dadsaga.domain.PhotoRating
import app.dadsaga.domain.PhotoSubject
import app.dadsaga.domain.choosingPhotos
import app.dadsaga.domain.photoChoices
import app.dadsaga.domain.photosShownAlone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Chooses which of an entry's further photos fill its places in a film, by the device's rating (ADR-0047 §2), and
 * leaves out the photos shown alone whose file can't be read (ADR-0075). Run as the film is made, never by the film
 * sheet's query; only the photos that can change the film are looked at.
 */
fun interface ChooseSagaFilmPhotosUseCase {
    /** The same film, its further photos chosen. When the caller is cancelled, the film as given (ADR-0087 §4). */
    suspend fun execute(film: SagaFilm): SagaFilm
}

/** Photos are looked at one after another, where Swift looks at two together: no builder here (ADR-0087 §2). */
class DefaultChooseSagaFilmPhotosUseCase(
    private val photoStore: PhotoStore,
    private val analyzer: PhotoAnalyzer,
) : ChooseSagaFilmPhotosUseCase {
    override suspend fun execute(film: SagaFilm): SagaFilm =
        try {
            choosing(film)
        } catch (_: CancellationException) {
            film
        }

    private suspend fun choosing(film: SagaFilm): SagaFilm {
        val storyboard = film.storyboard
        val alone = storyboard.photosShownAlone
        if (alone.isEmpty()) return film
        val unreadable = alone - readable(alone)
        val ratings = ratings(storyboard.photoChoices(unreadable).flatMap { it.candidates })
        currentCoroutineContext().ensureActive()
        return film.copy(storyboard = storyboard.choosingPhotos(ratings, unreadable))
    }

    /** Only the files' headers are read. A store that can't answer leaves the film as the sheet showed it. */
    @Suppress("TooGenericExceptionCaught", "SwallowedException") // Swift's `try?`: whatever the store throws.
    private suspend fun readable(ids: Set<String>): Set<String> =
        try {
            photoStore.readablePhotos(ids)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            ids
        }

    private suspend fun ratings(ids: List<String>): Map<String, PhotoRating> {
        val ratings = mutableMapOf<String, PhotoRating>()
        for (id in ids) {
            currentCoroutineContext().ensureActive()
            val photo = photoStore.thumbnail(id, RATING_PIXEL_SIZE) ?: continue
            analyzer.rating(photo)?.let { ratings[id] = it }
        }
        return ratings
    }

    internal companion object {
        /** A rating needs no more than this: smaller is quicker to read and to look at. */
        const val RATING_PIXEL_SIZE = 512
    }
}

/** What a film's camera looks at in a photo (ADR-0047 §3): the children, else every face, else what draws the eye. */
fun interface FindPhotoSubjectUseCase {
    /** `null` when nothing was found: the film then moves as it always has. */
    suspend fun execute(photo: ByteArray): PhotoFraming?
}

class DefaultFindPhotoSubjectUseCase(
    private val analyzer: PhotoAnalyzer,
) : FindPhotoSubjectUseCase {
    override suspend fun execute(photo: ByteArray): PhotoFraming? {
        val faces = analyzer.faces(photo)
        if (faces.isNotEmpty()) return PhotoSubject.framing(faces, emptyList())
        return PhotoSubject.framing(emptyList(), analyzer.salientObjects(photo))
    }
}
