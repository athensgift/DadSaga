package app.dadsaga.presentation.datatransfer

import app.dadsaga.application.MadeSagaCopy
import app.dadsaga.application.MakeSagaCopyUseCase
import app.dadsaga.application.PickedFile
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

/** Making a copy, iOS's `DataExportViewModel.State` (ADR-0109 §8), with Android's own saving step. */
sealed interface DataExportState {
    data object Ready : DataExportState

    /** [fraction] from 0 to 1; Cancel stops it and leaves no file. */
    data class Exporting(
        val fraction: Double,
    ) : DataExportState

    /**
     * The copy is made: "Your copy is ready · 412 MB" and "Save", which the dad may tap again to save it elsewhere too.
     *
     * @property fileName the name the file picker suggests.
     */
    data class Exported(
        val readyLine: LocalizedText,
        val fileName: String,
        val saving: CopySaving = CopySaving.Idle,
    ) : DataExportState

    data class Failed(
        val message: LocalizedText,
    ) : DataExportState
}

/** Saving a made copy where the dad chose. Nothing records that it was saved, or when (ADR-0057 §1). */
sealed interface CopySaving {
    data object Idle : CopySaving

    data class Saving(
        val fraction: Double,
    ) : CopySaving

    data object Saved : CopySaving

    data class Failed(
        val message: LocalizedText,
    ) : CopySaving
}

/**
 * "Export and import" (ADR-0109 §8), iOS's `DataExportViewModel`: the copy is made in the cache, then saved through the
 * system's file picker; the import is [importer]'s. One works at a time. While either works the page can't be left and
 * the root holds the tabs, through [onWorking]. A plain class in Settings' scope, so a recreation keeps it. Its actions
 * run on the main thread.
 */
class DataExportViewModel(
    private val makeCopy: MakeSagaCopyUseCase,
    val importer: DataImportViewModel,
    private val onWorking: (Boolean) -> Unit,
    private val scope: CoroutineScope,
    private val now: () -> Instant = Instant::now,
) {
    private val mutableState = MutableStateFlow<DataExportState>(DataExportState.Ready)
    val state: StateFlow<DataExportState> = mutableState.asStateFlow()

    private var made: MadeSagaCopy? = null
    private var work: Job? = null

    /** Tells the root each time the page starts or stops working; stopped when the page closes. */
    private val holding: Job =
        scope.launch {
            combine(state, importer.state) { export, import -> export.isWorking || import.isWorking }
                // Nothing to tell until the page first works; a page that works before this collects is told at once.
                .dropWhile { !it }
                .distinctUntilChanged()
                .collect(onWorking)
        }

    val isWorking: Boolean get() = state.value.isWorking || importer.isWorking

    /** "Make a copy": any copy made before goes. Ignored while either part works. */
    @Suppress("TooGenericExceptionCaught") // Each failure is the copy's, shown in calm words.
    fun export() {
        if (isWorking) return
        made = null
        mutableState.value = DataExportState.Exporting(0.0)
        val date = now()
        work =
            scope.launch {
                try {
                    val copy =
                        makeCopy.execute(date) { fraction ->
                            mutableState.update {
                                if (it is DataExportState.Exporting) {
                                    DataExportState.Exporting(
                                        fraction,
                                    )
                                } else {
                                    it
                                }
                            }
                        }
                    made = copy
                    mutableState.value =
                        DataExportState.Exported(
                            readyLine = Strings.yourCopyIsReady(LocalizedText.FileSize(copy.byteCount)),
                            fileName = copy.file.name,
                        )
                } catch (cancelled: CancellationException) {
                    mutableState.value = DataExportState.Ready
                    throw cancelled
                } catch (error: Exception) {
                    mutableState.value = DataExportState.Failed(DataTransferMessages.exportFailed(error))
                }
            }
    }

    /** "Save": the document the dad created in the file picker; nothing happens when he cancelled it. */
    @Suppress("TooGenericExceptionCaught") // As `export`.
    fun saveTo(file: PickedFile) {
        val copy = made
        val exported = mutableState.value as? DataExportState.Exported
        if (copy == null || exported == null || isWorking) return
        mutableState.value = exported.copy(saving = CopySaving.Saving(0.0))
        work =
            scope.launch {
                val saving =
                    try {
                        makeCopy.save(
                            copy,
                            file,
                        ) { fraction -> saving(CopySaving.Saving(fraction), onlyWhileSaving = true) }
                        CopySaving.Saved
                    } catch (cancelled: CancellationException) {
                        saving(CopySaving.Idle)
                        throw cancelled
                    } catch (error: Exception) {
                        if (!copy.file.exists()) {
                            // Android cleared the cache while the picker was open: only a new copy can be saved.
                            made = null
                            mutableState.value = DataExportState.Failed(DataTransferMessages.exportFailed(error))
                            return@launch
                        }
                        CopySaving.Failed(DataTransferMessages.exportFailed(error))
                    }
                saving(saving)
            }
    }

    /** Cancel while the copy is made or saved: no file is left. */
    fun cancel() {
        work?.cancel()
    }

    /**
     * The page closed (Back, or the tabs' session ending): a copy read but not answered is let go, and the copy in the
     * cache is deleted, iOS's moment (ADR-0057 §6). A kill leaves it to the next start.
     */
    fun closed() {
        holding.cancel()
        onWorking(false)
        work?.cancel()
        importer.closed()
        made = null
        mutableState.value = DataExportState.Ready
        scope.launch { makeCopy.discardCopies() }
    }

    private fun saving(
        next: CopySaving,
        onlyWhileSaving: Boolean = false,
    ) {
        mutableState.update {
            if (it is DataExportState.Exported &&
                (!onlyWhileSaving || it.saving is CopySaving.Saving)
            ) {
                it.copy(saving = next)
            } else {
                it
            }
        }
    }
}

/** Making or saving the copy: the page can't be left. */
val DataExportState.isWorking: Boolean
    get() = this is DataExportState.Exporting || (this is DataExportState.Exported && saving is CopySaving.Saving)
