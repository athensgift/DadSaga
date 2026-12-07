package app.dadsaga.presentation.shared

import app.dadsaga.application.LoadPhotosUseCase
import app.dadsaga.application.PickedFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A journal's note and photos as the dad edits them (ADR-0103 §9), for whichever screen holds the draft: home's sheet
 * and the timeline's editor (ADR-0105 §4). It reads picked photos and camera shots, and hands each change to [host].
 */
internal class JournalWork(
    private val loadPhotos: LoadPhotosUseCase,
    private val scope: CoroutineScope,
    private val host: Host,
) {
    /** The draft a [JournalWork] edits, held by its view model. */
    interface Host {
        /** The open draft, `null` when nothing is open. */
        fun journal(): JournalDraft?

        /** Whether the draft may change: not while it saves (ADR-0103, D7). */
        fun isEditable(): Boolean

        /** Whether picked photos are asked when they were taken: a first's page they may still date (ADR-0103 §5). */
        fun readsTakenDate(): Boolean

        /** Writes [change] into the open draft; nothing when none is open. */
        fun update(change: (JournalDraft) -> JournalDraft)
    }

    /**
     * The open draft's photo loads: cancelled with it, so a load never outlives its draft. A supervisor, so one load's
     * failure leaves the others.
     */
    private var work: CompletableJob = SupervisorJob(scope.coroutineContext[Job])

    /** One batch of photos read at a time, in the order picked (ADR-0103, Risks). */
    private val batches = Mutex()

    /** Moves on with every draft that goes or is replaced: a load that ends later writes nothing into a newer one. */
    private var epoch = 0

    /** The open draft's loads end with it, and nothing they meant for it reaches the next one. */
    fun end() {
        work.cancel()
        work = SupervisorJob(scope.coroutineContext[Job])
        epoch += 1
    }

    private fun editable(): JournalDraft? = host.journal()?.takeIf { host.isEditable() }

    fun noteChanged(note: String) {
        val journal = editable() ?: return
        // The screen reports the text it starts with, too.
        if (journal.note == note) return
        host.update { it.withNote(note) }
    }

    fun photosPicked(files: List<PickedFile>) {
        val journal = editable()?.takeIf { it.camera == null } ?: return
        val taken = files.take(journal.photos.remaining)
        if (taken.isEmpty()) return
        val readsTakenDate = host.readsTakenDate()
        val reserved = taken.size
        host.update { it.startLoading(reserved) }
        val started = epoch
        scope.launch(work) {
            batches.withLock {
                // Each read at once, in pick order: a Uri's grant may not outlive the screen (ADR-0103, Risks).
                val readable = taken.mapNotNull { read(it, readsTakenDate) }
                if (started == epoch) {
                    host.update { it.finishLoading(reserved, readable, picked = reserved) }
                }
            }
        }
    }

    /**
     * One picked photo's draft copy, `null` when it can't be read, with when it was taken if [readsTakenDate] (ADR-0101
     * §1). A broad catch: whatever a file throws, the dad sees one calm outcome, the count of those left out.
     */
    private suspend fun read(
        file: PickedFile,
        readsTakenDate: Boolean,
    ): PickedPhoto? = orNull { loadPhotos.picked(file, readsTakenDate) }?.let { PickedPhoto(it.data, it.takenDate) }

    /** No shot for any reason is "That photo couldn't be kept." */
    fun takePhoto() {
        val journal = editable() ?: return
        if (journal.photos.remaining == 0 || journal.camera != null || journal.isPreparingShot) return
        // In the draft, not beside it: a second tap and the save both wait for it.
        host.update { it.copy(isPreparingShot = true) }
        val started = epoch
        scope.launch(work) {
            val shot = orNull { loadPhotos.newCameraShot() }
            if (started == epoch) {
                host.update { shot?.let(it::withCamera) ?: it.shotFailed() }
            }
        }
    }

    // The camera's two reports aren't edits: they say what the camera app did, so they count even while a save runs
    // (none can start while the camera is out), and a shot is never lost to one ignored.
    fun cameraLaunched() {
        host.update { journal -> journal.camera?.let { journal.cameraLaunched() } ?: journal }
    }

    /** A shot that can't be read is "That photo couldn't be kept." */
    fun cameraClosed(saved: Boolean) {
        val shot = host.journal()?.camera?.shot ?: return
        if (!saved) {
            // Nothing was taken: the place is forgotten, and nothing says so (the dad changed his mind).
            host.update { it.cameraEnded() }
            // A shot that can't be discarded now is swept at the next start (ADR-0103 §3).
            scope.launch { orNull { loadPhotos.discard(shot) } }
            return
        }
        // Its room is kept from now, not from when the camera opened (ADR-0103, D6).
        host.update { it.cameraEnded().startLoading(1) }
        val started = epoch
        scope.launch(work) {
            batches.withLock {
                val bytes = orNull { loadPhotos.cameraShot(shot) }
                if (started != epoch) return@withLock
                host.update {
                    // A camera shot is never dated (ADR-0101 §1).
                    bytes?.let { data -> it.finishLoading(1, listOf(PickedPhoto(data)), 1) }
                        ?: it.finishLoading(1).copy(cameraFailed = true)
                }
            }
        }
    }

    fun makeCover(key: String) {
        if (editable() == null) return
        host.update { it.makeCover(key) }
    }

    fun removePhoto(key: String) {
        if (editable() == null) return
        host.update { it.remove(key) }
    }
}

/**
 * [block]'s value, or `null` when it fails for any reason: a photo that can't be read or kept is one outcome however it
 * fails. A cancel still cancels.
 */
@Suppress("TooGenericExceptionCaught", "SwallowedException")
internal suspend fun <T> orNull(block: suspend () -> T): T? =
    try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        null
    }
