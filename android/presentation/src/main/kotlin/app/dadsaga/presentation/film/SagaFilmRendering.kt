package app.dadsaga.presentation.film

import java.io.File

/**
 * Draws a saga film from its script and writes it to a file (ADR-0036 §5), iOS's `SagaFilmRendering`. The film sheet's
 * view model holds this interface, so it needs neither `Canvas` nor `MediaCodec`; `SagaFilmRenderer` is the
 * implementation.
 */
interface SagaFilmRendering {
    /**
     * Deletes every earlier film, writes this one to a new file and returns it. Cancelling the caller stops it and
     * leaves no file. A device that runs out of room throws [SagaFilmRenderException.NotEnoughSpace].
     *
     * @param progress rising, and 1 once the file is complete; called on the main thread, in order, and never after
     *   this returns or throws.
     */
    suspend fun render(
        script: SagaFilmScript,
        progress: (Double) -> Unit,
    ): File

    /** Deletes every film this renderer made. Never fails. */
    suspend fun discardFilms()
}

/** Why a film wasn't made, when it is something the sheet can name. */
sealed class SagaFilmRenderException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {
    /** The device ran out of room for the film: trying again at once wouldn't help. */
    class NotEnoughSpace(
        cause: Throwable,
    ) : SagaFilmRenderException("not enough space for the film", cause)
}
