package app.dadsaga.presentation.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.autoSaver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import java.util.UUID

/** This process: made once per run of the app, so an earlier run's saved state can be told apart. */
private val thisRun: String = UUID.randomUUID().toString()

/**
 * A screen state kept over a rotation or a recreated screen, never after Android ended the app (ADR-0103, D9, D12):
 * the view model's draft doesn't outlive the process, so nothing that points into it may either. Holds no words: the
 * note is never in saved state.
 */
@Composable
internal fun <T> rememberForThisRun(
    saver: Saver<T, out Any> = autoSaver(),
    init: () -> T,
): MutableState<T> = rememberSaveable(saver = thisRunSaver(saver, init)) { mutableStateOf(init()) }

/** [inner]'s value with the run that saved it; restored by another run, it is [init]'s again. */
@Suppress("UNCHECKED_CAST")
internal fun <T> thisRunSaver(
    inner: Saver<T, out Any>,
    init: () -> T,
    run: String = thisRun,
): Saver<MutableState<T>, Any> {
    val saver = inner as Saver<T, Any>
    return listSaver(
        save = { state -> listOf(run, with(saver) { save(state.value) }) },
        restore = { saved ->
            val value = saved[1]
            mutableStateOf(if (saved[0] == run && value != null) saver.restore(value) ?: init() else init())
        },
    )
}
