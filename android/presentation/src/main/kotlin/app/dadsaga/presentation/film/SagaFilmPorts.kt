package app.dadsaga.presentation.film

import app.dadsaga.application.ChooseSagaFilmPhotosUseCase
import app.dadsaga.application.GetSagaFilmUseCase
import app.dadsaga.application.SetSagaFilmDatesUseCase
import app.dadsaga.application.SetSagaFilmMusicUseCase
import app.dadsaga.application.Soundtrack
import java.io.File

/** What the film sheet reads and remembers (iOS's `SagaFilmViewModel.UseCases`). */
class SagaFilmUseCases(
    val getFilm: GetSagaFilmUseCase,
    val setDates: SetSagaFilmDatesUseCase,
    val setMusic: SetSagaFilmMusicUseCase,
    /** Leaves out the photos that can't be read, as the film is made (ADR-0047 §2, ADR-0122 §5). */
    val choosePhotos: ChooseSagaFilmPhotosUseCase,
)

/** Plays a track's start for the dad to hear before he chooses it (ADR-0046 §3), iOS's `SagaMusicPreviewing`. */
fun interface SagaMusicPreviewing {
    /**
     * Plays [track] from its start for at most [seconds], fading out at the end. Returns once it has played or the
     * caller is cancelled, the sound stopped either way; a track that can't be played returns at once. Never throws.
     */
    suspend fun play(
        track: Soundtrack,
        seconds: Double,
    )
}

/** Saves a made film where the phone's gallery shows it (ADR-0123 §6). Android's own: iOS's share sheet saves. */
fun interface SagaFilmSaving {
    /**
     * Copies [film] into the gallery under [displayName]. Cancelling the caller stops it and leaves nothing in the
     * gallery. Never throws but for a cancel.
     */
    suspend fun save(
        film: File,
        displayName: String,
    ): SagaFilmSaveResult
}

enum class SagaFilmSaveResult {
    SAVED,
    NOT_ENOUGH_SPACE,
    FAILED,
}
