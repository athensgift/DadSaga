package app.dadsaga.presentation.shared

import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner

/**
 * Where a screen's view models live for as long as the root keeps the screen (ADR-0097 §5): longer than an Activity's
 * recreation, shorter than the Activity. [end] clears them, so their scopes are cancelled, and a later screen of the
 * same kind gets a session, and view models, of its own.
 */
class ViewModelSession : ViewModelStoreOwner {
    override val viewModelStore: ViewModelStore = ViewModelStore()

    /** Clears every view model in the session. */
    fun end() = viewModelStore.clear()
}
