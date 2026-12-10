package app.dadsaga.presentation.root

import app.dadsaga.application.AppLink
import app.dadsaga.presentation.shared.UnsavedWork
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * What home takes of the root's links (ADR-0113 §4).
 *
 * @property pending the link home opens next, `null` with none.
 * @property unsavedWork what a link waits for.
 * @property handled home opened this link; a newer one that arrived meanwhile stays, to open next.
 */
class RootLinks(
    val pending: Flow<AppLink?> = emptyFlow(),
    val unsavedWork: UnsavedWork = UnsavedWork(),
    val handled: (AppLink) -> Unit = {},
)
