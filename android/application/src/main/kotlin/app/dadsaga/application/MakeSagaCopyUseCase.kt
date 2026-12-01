package app.dadsaga.application

import app.dadsaga.domain.SagaCopy
import app.dadsaga.domain.SagaCopyRuleException
import app.dadsaga.domain.SagaCopyRules
import java.time.Instant

/**
 * Exports the saga to one file the dad saves or sends (ADR-0057 §6). Only the dad's own tap runs it: nothing ever asks
 * for a copy, and making one earns nothing (ADR-0006).
 */
interface MakeSagaCopyUseCase {
    /**
     * Writes the copy and returns where it is. Throws `SagaCopyException`, or `CancellationException` when cancelled;
     * either way no file is left.
     */
    suspend fun execute(
        date: Instant,
        progress: (Double) -> Unit,
    ): MadeSagaCopy

    /**
     * Deletes the copies made so far and what a stopped copy left: at the app's start and after an import, never when
     * the share sheet closes, since the app it was sent to may still be reading it (ADR-0091 §2).
     */
    suspend fun discardCopies()
}

/** The film's answers (4.1b) join the constructor in the Swift core's order. */
class DefaultMakeSagaCopyUseCase(
    private val wholeSaga: WholeSagaRepository,
    private val photoStore: PhotoStore,
    private val files: SagaCopyFiles,
) : MakeSagaCopyUseCase {
    /**
     * A photo whose file is gone, or isn't one the import would take, travels without it, as the timeline already shows
     * the entry without it: one damaged photo never makes a copy that can't be opened (ADR-0075). A saga the import
     * would refuse is never written: a copy that can't come back is worse than none (ADR-0057 §6).
     */
    @Suppress("TooGenericExceptionCaught") // Swift's `SagaCopyError(error)`: a store's own failure, whatever it is.
    override suspend fun execute(
        date: Instant,
        progress: (Double) -> Unit,
    ): MadeSagaCopy =
        try {
            val saga = wholeSaga.readAll() ?: throw SagaCopyException(SagaCopyError.NothingToCopy)
            val readable = photoStore.readablePhotos(saga.photoIDs.toSet())
            try {
                SagaCopyRules.checked(saga)
            } catch (refused: SagaCopyRuleException) {
                throw SagaCopyException(SagaCopyError.Failed, cause = refused)
            }
            // 4.1b: the film offers answered go in here (ADR-0090 §3).
            val copy = SagaCopy(saga.replacingPhotoIDs(readable.associateWith { it }), emptySet(), madeAt = date)
            files.write(copy, photo = { photoStore.storedData(it) }, progress = progress)
        } catch (error: Exception) {
            throw error.asSagaCopyFailure()
        }

    override suspend fun discardCopies() {
        files.discardTemporaryFiles()
    }
}
