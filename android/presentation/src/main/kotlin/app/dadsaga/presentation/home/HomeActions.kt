package app.dadsaga.presentation.home

import java.util.UUID

/** What home's screen does (ADR-0098 §3), so its device tests pass a recorder. */
interface HomeActions {
    /** "Try again", after the first read failed. */
    fun retry()

    /** Shows another child's adventure; nothing for the child already shown. */
    fun selectChild(id: UUID)

    /**
     * The screen started again after a stop, or midnight passed while it showed (iOS's `appBecameActive`): reads again,
     * unless a read is under way.
     */
    fun onForeground()
}
