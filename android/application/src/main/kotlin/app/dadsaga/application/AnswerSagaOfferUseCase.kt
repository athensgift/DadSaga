package app.dadsaga.application

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Remembers that the dad answered home's film offer for an occasion, yes or no, so it is never offered again
 * (ADR-0037 §5).
 */
fun interface AnswerSagaOfferUseCase {
    suspend fun execute(occasionID: String)
}

class DefaultAnswerSagaOfferUseCase(
    private val repository: SagaOfferRepository,
) : AnswerSagaOfferUseCase {
    /** Remembered even when he leaves home at once (ADR-0087 §4). */
    override suspend fun execute(occasionID: String) {
        withContext(NonCancellable) { repository.markAnswered(occasionID) }
    }
}
