package app.dadsaga

import android.app.Application
import androidx.work.Configuration

/**
 * Holds the one [AppContainer] of the process, built on first use (ADR-0096 §7): DataStore allows one instance per
 * file, and the view models it makes outlive their Activity. It runs nothing at start: a process the system starts only
 * to serve a file deletes nothing.
 *
 * WorkManager, which Glance draws the widget with, asks it for a configuration on its first use instead of starting
 * with the app: with no widget placed it never starts (ADR-0114 §4).
 */
class DadSagaApplication :
    Application(),
    Configuration.Provider {
    internal val container: AppContainer by lazy { AppContainer(this) }

    override val workManagerConfiguration: Configuration get() = Configuration.Builder().build()
}
