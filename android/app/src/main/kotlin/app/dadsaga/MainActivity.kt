package app.dadsaga

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dadsaga.presentation.root.AppLook
import app.dadsaga.presentation.root.RootRoute
import app.dadsaga.presentation.root.RootTab
import app.dadsaga.presentation.root.RootViewModel
import app.dadsaga.presentation.root.TabFactories
import app.dadsaga.presentation.settings.SettingsRoot

/**
 * The app's one Activity, opened from the launcher (ADR-0096 §8). A change of the phone's night mode or of the app's
 * language recreates it; the root's view model and each tab's saved state outlive that. The dad's own look is applied
 * by `AppLook`, with no recreation (ADR-0109 §4).
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as DadSagaApplication).container
        container.startOnce()
        val root = ViewModelProvider.create(this, container.rootViewModelFactory)[RootViewModel::class]
        val onboarding = container.onboardingViewModelFactory(root::onboardingFinished, root::sagaImported)
        val tabs =
            TabFactories(
                home = container.homeViewModelFactory(root.shows(RootTab.ADVENTURE)),
                timeline = container.timelineViewModelFactory(root.shows(RootTab.TIMELINE)),
                map = container.mapViewModelFactory(root.shows(RootTab.MAP)),
                settings =
                    container.settingsViewModelFactory(
                        root.shows(RootTab.SETTINGS),
                        SettingsRoot(
                            preferences = root.preferences,
                            onPreferencesChanged = root::preferencesChanged,
                            onStartedOver = root::startedOver,
                            onSagaImported = root::sagaImported,
                            onWorking = root::setTabsHeld,
                        ),
                    ),
            )
        setContent {
            // The dad's look and haptics, and the system bars and the window's ground with them (ADR-0109 §4).
            val preferences by root.preferences.collectAsStateWithLifecycle()
            AppLook(preferences) { RootRoute(root, onboarding, tabs) }
        }
    }
}
