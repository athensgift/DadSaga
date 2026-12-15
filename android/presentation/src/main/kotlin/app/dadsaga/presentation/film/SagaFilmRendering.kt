package app.dadsaga.presentation.film

import java.io.File

/**
 * Draws a saga film from its script and writes it to a file (ADR-0036 §5), iOS's `SagaFilmRendering`. The film sheet's
 * view model holds this interface, so it needs neither `Canvas` nor `MediaCodec`; `SagaFilmRenderer` is the
 * implementation.
 */
interface SagaFilmRendering {
    /**
     * Writes the film to a file in a folder of its own and returns it; no other film is touched. Whoever asked for it
     * deletes it with [discard]. Cancelling the caller stops it and leaves no file. A device that runs out of room
     * throws [SagaFilmRenderException.NotEnoughSpace].
     *
     * @param progress rising, and 1 once the file is complete; called on the main thread, in order, and never after
     *   this returns or throws.
     */
    suspend fun render(
        script: SagaFilmScript,
        progress: (Double) -> Unit,
    ): File

    /**
     * Deletes a film [render] returned, with its folder, and no other: another sheet may hold or be making one
     * (ADR-0135). Never fails.
     */
    suspend fun discard(film: File)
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
