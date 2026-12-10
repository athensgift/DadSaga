package app.dadsaga.application

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Remembers whether films show dates (ADR-0041 §5). */
fun interface SetSagaFilmDatesUseCase {
    suspend fun execute(showsDates: Boolean)
}

/** Remembers the film's music (ADR-0046 §4). */
fun interface SetSagaFilmMusicUseCase {
    suspend fun execute(soundtrackID: String)
}

class DefaultSetSagaFilmDatesUseCase(
    private val repository: SagaFilmChoicesRepository,
) : SetSagaFilmDatesUseCase {
    /** Remembered even when he closes the sheet at once (ADR-0087 §4). */
    override suspend fun execute(showsDates: Boolean) {
        withContext(NonCancellable) { repository.setShowsDates(showsDates) }
    }
}

class DefaultSetSagaFilmMusicUseCase(
    private val repository: SagaFilmChoicesRepository,
) : SetSagaFilmMusicUseCase {
    /** As [DefaultSetSagaFilmDatesUseCase]. */
    override suspend fun execute(soundtrackID: String) {
        withContext(NonCancellable) { repository.setSoundtrackID(soundtrackID) }
    }
}
