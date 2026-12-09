package app.dadsaga.application

import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.SagaCopy
import app.dadsaga.domain.StoredSaga
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.util.UUID

// The Swift core's SagaCopyUseCaseTests doubles, and the gates the cancellation tests stop at.

/** The saga in memory, as the store would keep it: its whole and its entries' photos. */
class MemorySaga(
    saga: StoredSaga?,
    private val replaceFails: Boolean = false,
) : WholeSagaRepository,
    ProgressRepository {
    class Failure : Exception()

    var saga: StoredSaga? = saga
        private set

    var replaceCount = 0
        private set

    override suspend fun readAll(): StoredSaga? = saga

    override suspend fun replaceAll(saga: StoredSaga) {
        if (replaceFails) throw Failure()
        replaceCount += 1
        this.saga = saga
    }

    override suspend fun eraseAll() {
        saga = null
    }

    override suspend fun fetchEvents(): List<ProgressEvent> = saga?.events.orEmpty()

    override suspend fun referencedPhotoIDs(): Set<String> = saga?.photoIDs.orEmpty().toSet()

    override suspend fun add(event: ProgressEvent) = Unit

    override suspend fun addUnlessRecorded(event: ProgressEvent): Boolean = false

    override suspend fun update(event: ProgressEvent) = Unit

    override suspend fun delete(id: UUID) = Unit
}

/** A store that can't be read: every read throws. */
class UnreadableSaga : WholeSagaRepository {
    class Failure : Exception()

    override suspend fun readAll(): StoredSaga? = throw Failure()

    override suspend fun eraseAll(): Unit = throw Failure()

    override suspend fun replaceAll(saga: StoredSaga): Unit = throw Failure()
}

/**
 * A file that holds `copy` and hands out [photos] in order, as the reader does, maybe failing at the photo numbered
 * [failsAt] (from 0). It checks for a cancel before each photo, as the reader does between entries.
 */
class ScriptedCopyFiles(
    private val writeFails: Exception? = null,
    private val copy: SagaCopy? = null,
    private val photos: List<String> = emptyList(),
    private val failsAt: Int? = null,
    private val failure: Exception = SagaCopyException(SagaCopyError.Damaged),
    private val saveFails: Exception? = null,
) : SagaCopyFiles {
    /** Where each copy was saved. */
    val saved = mutableListOf<Pair<MadeSagaCopy, PickedFile>>()

    var written: SagaCopy? = null
        private set

    /** Each photo's bytes as the file got them, as text. */
    val photoBytes = mutableListOf<String>()

    var discards = 0
        private set

    override suspend fun write(
        copy: SagaCopy,
        photo: suspend (id: String) -> ByteArray,
        progress: (Double) -> Unit,
    ): MadeSagaCopy {
        writeFails?.let { throw it }
        written = copy
        for (id in copy.saga.photoIDs) photoBytes += photo(id).decodeToString()
        return MadeSagaCopy(File("/cache/copy.dadsaga-android"), photoBytes.sumOf { it.length }.toLong())
    }

    override suspend fun read(
        file: PickedFile,
        adopt: suspend (photo: ByteArray) -> String,
        progress: (Double) -> Unit,
    ): SagaCopy {
        val copy = copy ?: throw SagaCopyException(SagaCopyError.NotACopy)
        val newIDs = mutableMapOf<String, String>()
        copy.saga.photoIDs.zip(photos).forEachIndexed { index, (id, bytes) ->
            currentCoroutineContext().ensureActive()
            if (index == failsAt) throw failure
            newIDs[id] = adopt(bytes.encodeToByteArray())
        }
        return copy.copy(saga = copy.saga.replacingPhotoIDs(newIDs))
    }

    override suspend fun save(
        made: MadeSagaCopy,
        to: PickedFile,
        progress: (Double) -> Unit,
    ) {
        saveFails?.let { throw it }
        progress(1.0)
        saved += made to to
    }

    override suspend fun discardTemporaryFiles() {
        discards += 1
    }
}

/** Adopts through [base], then waits at [gate]: a photo written to disk, its id on its way back. */
class AdoptsThenWaits(
    private val base: PhotoStore,
    private val gate: CompletableDeferred<Unit>,
) : PhotoStore by base {
    override suspend fun adopt(jpeg: ByteArray): String = base.adopt(jpeg).also { gate.await() }
}

/** Replaces through [base], then waits at [gate]: a store that has committed and is on its way back. */
class ReplacesThenWaits(
    private val base: MemorySaga,
    private val gate: CompletableDeferred<Unit>,
) : WholeSagaRepository by base {
    override suspend fun replaceAll(saga: StoredSaga) {
        base.replaceAll(saga)
        gate.await()
    }
}

/** The entries of [base], read only once [gate] opens: a slow read before the commit. */
class ReferencesAfter(
    private val base: MemorySaga,
    private val gate: CompletableDeferred<Unit>,
) : ProgressRepository by base {
    override suspend fun referencedPhotoIDs(): Set<String> {
        gate.await()
        return base.referencedPhotoIDs()
    }
}

/** Waits at [gate], then replaces through [base]: a restore that hasn't committed yet. */
class WaitsThenReplaces(
    private val base: MemorySaga,
    private val gate: CompletableDeferred<Unit>,
) : WholeSagaRepository by base {
    override suspend fun replaceAll(saga: StoredSaga) {
        gate.await()
        base.replaceAll(saga)
    }
}
