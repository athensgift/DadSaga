package app.dadsaga.presentation.shared

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Where work that a link would lose can be: at most one of each is open at a time. */
enum class UnsavedScope {
    /** Home's quest, boss or first's sheet; an Undo or a title card's close being saved too. */
    HOME,

    /** The timeline's editor. */
    TIMELINE,

    /** Settings' "My family". */
    FAMILY,

    /** A copy being made, saved or imported. */
    DATA_TRANSFER,
}

/**
 * Where something saves, or holds changes the dad hasn't saved, so a link from outside the app waits instead of closing
 * it (ADR-0050 §4, ADR-0113 §4). One for the whole app: the root owns it.
 *
 * iOS's editors report from their views. Here a rotation or a tab switch takes the view away while its draft lives on,
 * so each tab's view model reports what its state says ([follow]). Used on the main thread only.
 */
class UnsavedWork {
    private val mutableHeld = MutableStateFlow(emptySet<UnsavedScope>())

    /** Where something would be lost if it closed now; a link waits until it is empty. */
    val held: StateFlow<Set<UnsavedScope>> = mutableHeld.asStateFlow()

    fun set(
        scope: UnsavedScope,
        isHeld: Boolean,
    ) = mutableHeld.update { if (isHeld) it + scope else it - scope }

    /** Nothing is held any more: the saga it belonged to is gone. */
    fun endAll() {
        mutableHeld.value = emptySet()
    }

    /** Holds [scope] while [isHeld] says so, as long as [owner] lives. */
    fun follow(
        scope: UnsavedScope,
        isHeld: Flow<Boolean>,
        owner: CoroutineScope,
    ) {
        owner.launch { isHeld.distinctUntilChanged().collect { set(scope, it) } }
    }
}
