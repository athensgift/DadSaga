package app.dadsaga.presentation.datatransfer

import app.dadsaga.application.OpenedSagaCopy
import app.dadsaga.application.PickedFile
import app.dadsaga.application.RestoreSagaUseCase
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/** Importing a copy, iOS's `DataImportViewModel.State` (ADR-0109 §8). */
sealed interface DataImportState {
    data object Ready : DataImportState

    /** The file is read and checked; [fraction] from 0 to 1. Cancel stops it. */
    data class Opening(
        val fraction: Double,
    ) : DataImportState

    /** Read and checked: the dad is asked. */
    data class Asking(
        val question: DataImportQuestion,
    ) : DataImportState

    /** The saga is being replaced; it has no Cancel, as it is seen through (ADR-0087 §4). */
    data object Importing : DataImportState

    data class Failed(
        val message: LocalizedText,
    ) : DataImportState
}

/**
 * "Import this copy?": when it was made and whose saga it is, and, with a saga to replace, that it replaces it.
 *
 * @property isDestructive "Import" is drawn as a deletion: there is a saga it replaces.
 */
data class DataImportQuestion(
    val made: LocalizedText,
    val replaces: LocalizedText?,
) {
    val isDestructive: Boolean get() = replaces != null
}

/**
 * Importing a copy in place of the saga (ADR-0057 §7, ADR-0109 §8, §11), iOS's `DataImportViewModel`: the file the
 * dad picked is read and checked first, then he is asked, then it replaces the saga. Until his yes, nothing changes.
 * A plain class in its screen's scope (Settings' or onboarding's), so a recreation keeps it. Its actions run on the
 * main thread.
 *
 * @param replacesSaga there is a saga it would replace: Settings' page, not onboarding's sheet.
 * @param onImported the root's `sagaImported`, after a good import and after the copies are deleted.
 * @param discardCopies deletes the copies in the cache after an import (ADR-0091 §2).
 */
@Suppress("LongParameterList") // The use case, the two hand-backs, the place, the clock, the zone and the scope.
class DataImportViewModel(
    private val restore: RestoreSagaUseCase,
    private val replacesSaga: Boolean,
    private val onImported: () -> Unit,
    private val discardCopies: suspend () -> Unit,
    private val scope: CoroutineScope,
    private val now: () -> Instant = Instant::now,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val mutableState = MutableStateFlow<DataImportState>(DataImportState.Ready)
    val state: StateFlow<DataImportState> = mutableState.asStateFlow()

    private var opened: OpenedSagaCopy? = null
    private var opening: Job? = null

    /** The explainer above "Choose a copy": onboarding's tells where a copy comes from. */
    val explanation: LocalizedText = if (replacesSaga) Strings.copyImportExplainer else Strings.importExplainer

    val isWorking: Boolean get() = state.value.isWorking

    /** A file was picked: it is read and checked. Ignored while working. */
    @Suppress("TooGenericExceptionCaught") // Each failure is the copy's, shown in calm words.
    fun picked(file: PickedFile) {
        if (isWorking) return
        mutableState.value = DataImportState.Opening(0.0)
        opening =
            scope.launch {
                discardOpened()
                try {
                    val copy =
                        restore.open(file) { fraction ->
                            mutableState.update {
                                if (it is DataImportState.Opening) {
                                    DataImportState.Opening(
                                        fraction,
                                    )
                                } else {
                                    it
                                }
                            }
                        }
                    opened = copy
                    mutableState.value = DataImportState.Asking(question(copy))
                } catch (cancelled: CancellationException) {
                    mutableState.value = DataImportState.Ready
                    throw cancelled
                } catch (error: Exception) {
                    mutableState.value = DataImportState.Failed(DataTransferMessages.importFailed(error, replacesSaga))
                } finally {
                    opening = null
                }
            }
    }

    /** Cancel while the file is read: nothing is kept. */
    fun cancel() {
        opening?.cancel()
    }

    /** "Import": replaces the saga, then hands back to the root. */
    @Suppress("TooGenericExceptionCaught") // As `picked`.
    fun confirm() {
        val copy = opened
        if (mutableState.value !is DataImportState.Asking || copy == null) return
        opened = null
        mutableState.value = DataImportState.Importing
        val date = now()
        scope.launch {
            try {
                restore.restore(copy, date)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutableState.value = DataImportState.Failed(DataTransferMessages.importFailed(error, replacesSaga))
                return@launch
            }
            // The saga is replaced: what follows is tidying up, never a failure to import.
            discardCopies()
            mutableState.value = DataImportState.Ready
            onImported()
        }
    }

    /** "Cancel", or the question dismissed: what was read is let go. */
    fun decline() {
        if (mutableState.value !is DataImportState.Asking) return
        mutableState.value = DataImportState.Ready
        scope.launch { discardOpened() }
    }

    /** The page or the sheet closed: a copy read but never answered is let go. */
    fun closed() {
        if (mutableState.value is DataImportState.Asking) mutableState.value = DataImportState.Ready
        scope.launch { discardOpened() }
    }

    private suspend fun discardOpened() {
        val copy = opened ?: return
        opened = null
        restore.discard(copy)
    }

    private fun question(copy: OpenedSagaCopy): DataImportQuestion =
        DataImportQuestion(
            made =
                Strings.madeOn(
                    LocalizedText.DateTime(copy.madeAt, zone()),
                    LocalizedText.AndList(copy.childNames.map(LocalizedText::Verbatim)),
                ),
            replaces = if (replacesSaga) Strings.copyImportReplaces else null,
        )
}

/** Reading the file or replacing the saga: the page and the sheet can't be left. */
val DataImportState.isWorking: Boolean
    get() = this is DataImportState.Opening || this == DataImportState.Importing
