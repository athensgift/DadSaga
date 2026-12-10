package app.dadsaga.application

import app.dadsaga.domain.SagaCopy
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant

/**
 * Imports a copy of the saga in place of the one on the phone (ADR-0057 §7): the whole copy is read and checked first,
 * then the dad is asked, then it replaces the saga in one write. Until that write, the saga is untouched.
 */
interface RestoreSagaUseCase {
    /**
     * Reads and checks the whole file, storing its photos under new ids. Throws `SagaCopyException`, or
     * `CancellationException` when cancelled; either way every photo it stored is deleted again.
     */
    suspend fun open(
        file: PickedFile,
        progress: (Double) -> Unit,
    ): OpenedSagaCopy

    /**
     * Replaces the saga with [opened], then deletes the old saga's photos. When the replace throws, nothing has changed
     * and [opened] is discarded. Once the replace has started it is seen through, cancelled or not (ADR-0087 §4).
     * A restore cancelled while it waits for a discard or another restore to finish leaves the photos to the sweep.
     */
    suspend fun restore(
        opened: OpenedSagaCopy,
        date: Instant,
    )

    /**
     * The dad said no: deletes the photos [open] stored that the saga doesn't point to. It waits for a restore of the
     * same copy that is under way, so it never takes photos from a saga just restored.
     */
    suspend fun discard(opened: OpenedSagaCopy)
}

/** A copy read, checked and waiting for the dad's answer. */
data class OpenedSagaCopy(
    val copy: SagaCopy,
    /** The photos stored for it, deleted again if it is never restored. */
    val adoptedPhotoIDs: List<String>,
) {
    val madeAt: Instant get() = copy.madeAt

    /** For the question: whose saga this is. The family only, never a removed child. */
    val childNames: List<String> get() =
        copy.saga.profile.children
            .map { it.name }
}

@Suppress("LongParameterList") // The Swift core's initializer.
class DefaultRestoreSagaUseCase(
    private val wholeSaga: WholeSagaRepository,
    private val progressRepository: ProgressRepository,
    private val photoStore: PhotoStore,
    private val sagaOffers: SagaOfferRepository,
    private val files: SagaCopyFiles,
    private val renewReminders: RenewWeeklyRemindersUseCase,
) : RestoreSagaUseCase {
    /**
     * Each photo is stored, and its id kept, out of reach of a cancel: a photo written but not recorded would be named
     * by nothing until the sweep. Photos adopted before a failure are deleted; a kill before they are leaves them to
     * the sweep (ADR-0048 §6), which waits a day for files this young.
     */
    @Suppress("TooGenericExceptionCaught") // Swift's `SagaCopyError(error)`: a store's own failure, whatever it is.
    override suspend fun open(
        file: PickedFile,
        progress: (Double) -> Unit,
    ): OpenedSagaCopy {
        val adopted = mutableListOf<String>()
        var opened: OpenedSagaCopy? = null
        try {
            val copy =
                files.read(
                    file,
                    adopt = { bytes -> withContext(NonCancellable) { photoStore.adopt(bytes).also { adopted += it } } },
                    progress = progress,
                )
            return OpenedSagaCopy(copy, adopted.toList()).also { opened = it }
        } catch (error: Exception) {
            throw error.asSagaCopyFailure()
        } finally {
            if (opened == null) withContext(NonCancellable) { delete(adopted) }
        }
    }

    /**
     * Restores and discards take turns: a discard that read the old saga's photos while a restore committed would
     * delete the photos the restored saga points to (ADR-0091 §7).
     * The turns hold within one instance, so the container hands out one (2.5a).
     */
    private val turns = Mutex()

    /**
     * The replace is the commit. An opened copy whose photos are gone (it was discarded) is refused before it. What
     * follows only tidies up and can't fail; a kill before it is done leaves at worst old photos for the sweep
     * and one film offer back.
     */
    override suspend fun restore(
        opened: OpenedSagaCopy,
        date: Instant,
    ) {
        turns.withLock {
            val oldPhotoIDs =
                discardingOnFailure(opened) {
                    val stored = photoStore.storedPhotos().map { it.id }.toSet()
                    if (!stored.containsAll(opened.adoptedPhotoIDs)) throw SagaCopyException(SagaCopyError.Failed)
                    progressRepository.referencedPhotoIDs()
                }
            withContext(NonCancellable) {
                discardingOnFailure(opened) { wholeSaga.replaceAll(opened.copy.saga) }
                delete(oldPhotoIDs - opened.adoptedPhotoIDs.toSet())
                sagaOffers.deleteAll()
                opened.copy.answeredOccasionIDs
                    .sorted()
                    .forEach { sagaOffers.markAnswered(it) }
                // The reminders follow the restored family, and the notes shown for the old one go.
                renewReminders.execute(date)
            }
        }
    }

    /**
     * [step], or, when it fails, [opened] discarded in `finally` (ADR-0087 §4) and the error mapped: the saga is then
     * as it was. Called holding [turns].
     */
    @Suppress("TooGenericExceptionCaught") // As in `open`.
    private suspend fun <T> discardingOnFailure(
        opened: OpenedSagaCopy,
        step: suspend () -> T,
    ): T {
        var done = false
        try {
            return step().also { done = true }
        } catch (error: Exception) {
            throw error.asSagaCopyFailure()
        } finally {
            if (!done) discardHoldingTurn(opened)
        }
    }

    override suspend fun discard(opened: OpenedSagaCopy) {
        withContext(NonCancellable) { turns.withLock { discardHoldingTurn(opened) } }
    }

    /**
     * Never a photo the saga points to: after a restore, the adopted photos are the saga's own. When the entries can't
     * be read, nothing is deleted, and the sweep finds the orphans later (ADR-0048 §6).
     */
    @Suppress("TooGenericExceptionCaught") // Whatever stops the read, nothing is deleted.
    private suspend fun discardHoldingTurn(opened: OpenedSagaCopy) {
        withContext(NonCancellable) {
            val referenced =
                try {
                    progressRepository.referencedPhotoIDs()
                } catch (_: Exception) {
                    return@withContext
                }
            delete(opened.adoptedPhotoIDs.filterNot { it in referenced })
        }
    }

    private suspend fun delete(ids: Collection<String>) {
        for (id in ids) photoStore.delete(id)
    }
}
