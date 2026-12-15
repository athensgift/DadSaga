package app.dadsaga.presentation.film.rendering

import android.content.Context
import app.dadsaga.application.FindPhotoSubjectUseCase
import app.dadsaga.application.GetPhotoUseCase
import app.dadsaga.application.Soundtrack
import app.dadsaga.filmkit.FilmEncoder
import app.dadsaga.filmkit.FilmError
import app.dadsaga.filmkit.FilmSpec
import app.dadsaga.filmkit.FilmTimeline
import app.dadsaga.filmkit.MusicSource
import app.dadsaga.localization.resourcesInAppLanguage
import app.dadsaga.presentation.film.SagaFilmFormat
import app.dadsaga.presentation.film.SagaFilmRenderException
import app.dadsaga.presentation.film.SagaFilmRendering
import app.dadsaga.presentation.film.SagaFilmScript
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Draws a saga film, iOS's `SagaFilmRenderer` (ADR-0036 §3–§6, ADR-0037 §1, ADR-0047 §3, ADR-0122): its cards with
 * `Canvas`, its photos through the photo use case with the camera on each photo's subject, and the file with
 * `:filmkit`'s encoder, the chosen track under it.
 *
 * Films are written under [directory], each in a folder of its own, and never kept: whoever asked for a film discards
 * it, and what a killed process left goes at the next launch (ADR-0135). The cards are written in the app's language as
 * it is when the film starts.
 */
class SagaFilmRenderer internal constructor(
    private val context: Context,
    getPhoto: GetPhotoUseCase,
    findSubject: FindPhotoSubjectUseCase,
    private val music: (Soundtrack) -> MusicSource,
    private val directory: File,
    /** The film's size as a share of 1080 × 1920 or 1920 × 1080. Only tests make smaller films. */
    private val pixelScale: Double,
    /** Where progress is reported: the main thread. */
    private val progressDispatcher: CoroutineDispatcher,
    private val encode: suspend (FilmTimeline, File, (Double) -> Unit) -> Unit,
) : SagaFilmRendering {
    /** @param directory where films are written; [discardLeftoverFilms] deletes everything in it. */
    constructor(
        context: Context,
        getPhoto: GetPhotoUseCase,
        findSubject: FindPhotoSubjectUseCase,
        music: (Soundtrack) -> MusicSource,
        directory: File = File(context.cacheDir, FILMS_FOLDER),
    ) : this(
        context,
        getPhoto,
        findSubject,
        music,
        directory,
        pixelScale = 1.0,
        progressDispatcher = Dispatchers.Main,
        encode = { timeline, file, progress -> FilmEncoder().encode(timeline, file, progress) },
    )

    private val photos = SagaFilmPhotoLoader(getPhoto, findSubject)

    override suspend fun render(
        script: SagaFilmScript,
        progress: (Double) -> Unit,
    ): File {
        val folder = File(directory, UUID.randomUUID().toString())
        val file = File(folder, script.title + ".mp4")
        val painter = SagaFilmCardPainter(context, context.resourcesInAppLanguage())
        val spec = spec(script.format)
        val builder = SagaFilmTimelineBuilder(spec, photos, { painter.draw(it, spec.width, spec.height) }, music)
        // The encoder reports after every frame, on its drawing thread. Only whole percents go on, the newest waits if
        // the main thread is busy, and they arrive there in order, all before this returns.
        val values = Channel<Double>(Channel.CONFLATED)
        return try {
            coroutineScope {
                val shown = launch(progressDispatcher) { for (value in values) progress(value) }
                try {
                    withContext(Dispatchers.IO) { check(folder.mkdirs()) { "no folder for the film" } }
                    var percent = -1
                    encode(builder.timeline(script), file) { value ->
                        val whole = (value * PERCENT).toInt()
                        if (whole > percent) {
                            percent = whole
                            values.trySend(value)
                        }
                    }
                    // A cancel that lands while the file is being finished comes back as a film: the dad asked to
                    // stop, so the film goes, as the interface promises.
                    currentCoroutineContext().ensureActive()
                } finally {
                    values.close()
                    shown.join()
                }
            }
            file
        } catch (
            @Suppress("TooGenericExceptionCaught") failure: Throwable,
        ) {
            delete(folder)
            // Its own error, so the sheet can say what would help instead of "try again".
            throw if (failure is FilmError.NotEnoughSpace) SagaFilmRenderException.NotEnoughSpace(failure) else failure
        }
    }

    override suspend fun discard(film: File) {
        film.parentFile?.let { delete(it) }
    }

    /** Deletes every film. Only for launch, before any film is made. */
    suspend fun discardLeftoverFilms() = delete(directory)

    /** Finished even if the caller is cancelled: a film half deleted is still a film on the phone. */
    private suspend fun delete(folder: File) {
        withContext(Dispatchers.IO + NonCancellable) { folder.deleteRecursively() }
    }

    private fun spec(format: SagaFilmFormat): FilmSpec {
        val full =
            when (format) {
                SagaFilmFormat.VERTICAL -> FilmSpec.VERTICAL
                SagaFilmFormat.WIDE -> FilmSpec.WIDE
            }
        if (pixelScale == 1.0) return full

        // H.264 needs even sides.
        fun scaled(side: Int): Int = maxOf(2, (side * pixelScale / 2).roundToInt() * 2)
        return full.copy(width = scaled(full.width), height = scaled(full.height))
    }

    companion object {
        /** The cache's folder of films, which the app's `FileProvider` maps for sharing (`shared_files.xml`). */
        const val FILMS_FOLDER = "SagaFilms"

        private const val PERCENT = 100
    }
}
