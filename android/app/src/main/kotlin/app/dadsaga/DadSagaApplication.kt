package app.dadsaga

import android.app.Application

/**
 * Holds the one [AppContainer] of the process, built on first use (ADR-0096 §7): DataStore allows one instance per
 * file, and the view models it makes outlive their Activity. It runs nothing at start: a process the system starts only
 * to serve a file deletes nothing.
 */
class DadSagaApplication : Application() {
    internal val container: AppContainer by lazy { AppContainer(this) }
}
