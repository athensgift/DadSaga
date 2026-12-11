package app.dadsaga.presentation.film

import android.net.Uri
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.dadsaga.presentation.shared.ViewModelSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** What home and the timeline open the film sheet through (ADR-0123 §1): they know nothing of the sheet. */
fun interface SagaFilmOpening {
    fun open(request: SagaFilmRequest)
}

/**
 * The film sheet, one per process (ADR-0123 §1): the root draws [sheet] over the tabs, home's offer and the timeline
 * open it, the container tells it when the app leaves the screen. Each opening has a view model of its own, in a
 * session of its own, so a rotation keeps the film being made and a later sheet starts afresh. Used on the main thread.
 *
 * @param makeViewModel the sheet's view model for a request; the container's.
 * @param filmUri the app's `FileProvider` Uri of a made film, for the share sheet (ADR-0123 §5); the container's.
 * @param scope where a closed sheet's clean-up runs, never cancelled by whoever closed it.
 */
class SagaFilmSheetHost(
    private val makeViewModel: (SagaFilmRequest) -> SagaFilmViewModel,
    val filmUri: (File) -> Uri,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : SagaFilmOpening {
    /** The sheet on screen; [id] tells one opening from the next. */
    data class OpenFilmSheet(
        val id: Int,
        val viewModel: SagaFilmViewModel,
    )

    private val mutableSheet = MutableStateFlow<OpenFilmSheet?>(null)
    val sheet: StateFlow<OpenFilmSheet?> = mutableSheet.asStateFlow()

    private var openings = 0
    private var session: ViewModelSession? = null

    /** Opens the sheet on [request]'s film; a sheet already open is closed first, as iOS's. */
    override fun open(request: SagaFilmRequest) {
        close()
        openings += 1
        val session = ViewModelSession()
        val factory = viewModelFactory { initializer { makeViewModel(request) } }
        val viewModel = ViewModelProvider.create(session, factory)[SagaFilmViewModel::class]
        this.session = session
        mutableSheet.value = OpenFilmSheet(openings, viewModel)
    }

    /**
     * Takes the sheet away at once, then stops its film, deletes the films and ends its view model, however the
     * caller ends (ADR-0123 §1, §7). Nothing when no sheet is open. The job is the clean-up's, for the tests.
     */
    fun close(): Job? {
        val shown = mutableSheet.value ?: return null
        val session = session
        this.session = null
        mutableSheet.value = null
        return scope.launch {
            withContext(NonCancellable) {
                shown.viewModel.close()
                session?.end()
            }
        }
    }

    /** The app left the screen: the film being made stops, as iOS's (ADR-0084 §7, ADR-0123 §8). */
    fun appWentToBackground() {
        mutableSheet.value?.viewModel?.appWentToBackground()
    }
}
