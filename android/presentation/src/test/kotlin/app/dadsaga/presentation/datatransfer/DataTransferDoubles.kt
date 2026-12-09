package app.dadsaga.presentation.datatransfer

import app.dadsaga.application.MadeSagaCopy
import app.dadsaga.application.MakeSagaCopyUseCase
import app.dadsaga.application.OpenedSagaCopy
import app.dadsaga.application.PickedFile
import app.dadsaga.application.RestoreSagaUseCase
import app.dadsaga.application.profile
import app.dadsaga.domain.Child
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.SagaCopy
import app.dadsaga.domain.StoredSaga
import kotlinx.coroutines.CompletableDeferred
import java.io.File
import java.time.Instant

/** A copy of Lena and Nikos's saga, made at [MADE_AT], as the import reads it. */
val MADE_AT: Instant = Instant.parse("2027-03-12T10:15:00Z")

fun openedCopy(): OpenedSagaCopy =
    OpenedSagaCopy(
        SagaCopy(
            StoredSaga(
                profile(listOf(Child(name = "Lena", birthDay = null), Child(name = "Nikos", birthDay = null))),
                events = emptyList(),
                outfit = Outfit(),
                kept = KeptStanding(),
            ),
            answeredOccasionIDs = emptySet(),
            madeAt = MADE_AT,
        ),
        adoptedPhotoIDs = listOf("p1"),
    )

/** The import, its answers scripted: an open that may wait at [openGate] or fail, a restore that may fail. */
class ScriptedRestore(
    var openFails: Exception? = null,
    var restoreFails: Exception? = null,
) : RestoreSagaUseCase {
    var openGate: CompletableDeferred<Unit>? = null
    val opened = mutableListOf<PickedFile>()
    val restored = mutableListOf<OpenedSagaCopy>()
    val discarded = mutableListOf<OpenedSagaCopy>()

    override suspend fun open(
        file: PickedFile,
        progress: (Double) -> Unit,
    ): OpenedSagaCopy {
        opened += file
        progress(0.5)
        openGate?.await()
        openFails?.let { throw it }
        return openedCopy()
    }

    override suspend fun restore(
        opened: OpenedSagaCopy,
        date: Instant,
    ) {
        restoreFails?.let { throw it }
        restored += opened
    }

    override suspend fun discard(opened: OpenedSagaCopy) {
        discarded += opened
    }
}

/** Making and saving copies, scripted the same way. */
class ScriptedMakeCopy(
    var makeFails: Exception? = null,
    var saveFails: Exception? = null,
) : MakeSagaCopyUseCase {
    var makeGate: CompletableDeferred<Unit>? = null
    var saveGate: CompletableDeferred<Unit>? = null
    var made = 0
    val saved = mutableListOf<PickedFile>()
    var discards = 0

    /** The copy in the cache: a real file, which a test deletes as Android would. */
    val file: File =
        File.createTempFile("DadSaga", ".dadsaga-android").also { it.deleteOnExit() }

    override suspend fun execute(
        date: Instant,
        progress: (Double) -> Unit,
    ): MadeSagaCopy {
        made += 1
        progress(0.5)
        makeGate?.await()
        makeFails?.let { throw it }
        return MadeSagaCopy(file, 412_400_000)
    }

    override suspend fun save(
        made: MadeSagaCopy,
        to: PickedFile,
        progress: (Double) -> Unit,
    ) {
        progress(0.5)
        saveGate?.await()
        saveFails?.let { throw it }
        saved += to
    }

    override suspend fun discardCopies() {
        discards += 1
    }
}
