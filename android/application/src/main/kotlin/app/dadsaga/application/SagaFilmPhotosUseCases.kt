package app.dadsaga.application

import app.dadsaga.domain.PhotoFraming
import app.dadsaga.domain.PhotoSubject
import app.dadsaga.domain.choosingPhotos
import app.dadsaga.domain.photosShownAlone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Leaves out the photos shown alone whose file can't be read (ADR-0075), each place going to the entry's next readable
 * photo. Run as the film is made, never by the film sheet's query. No photo is rated on Android, so an entry's photos
 * keep the dad's order and only their files' headers are read (ADR-0122 §1; Swift's use case also chooses by rating,
 * ADR-0047 §2).
 */
fun interface ChooseSagaFilmPhotosUseCase {
    /** The same film, its further photos chosen. When the caller is cancelled, the film as given (ADR-0087 §4). */
    suspend fun execute(film: SagaFilm): SagaFilm
}

class DefaultChooseSagaFilmPhotosUseCase(
    private val photoStore: PhotoStore,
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
        currentCoroutineContext().ensureActive()
        return film.copy(storyboard = storyboard.choosingPhotos(emptyMap(), unreadable))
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
