package app.dadsaga

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.presentation.root.RootRoute
import app.dadsaga.presentation.root.RootTab
import app.dadsaga.presentation.root.RootViewModel

/**
 * The app's one Activity, opened from the launcher (ADR-0096 §8). A change of night mode or language recreates it;
 * the root's view model and each tab's saved state outlive that.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as DadSagaApplication).container
        container.startOnce()
        val root = ViewModelProvider.create(this, container.rootViewModelFactory)[RootViewModel::class]
        val onboarding = container.onboardingViewModelFactory(root::onboardingFinished)
        val home = container.homeViewModelFactory(root.shows(RootTab.ADVENTURE))
        val timeline = container.timelineViewModelFactory(root.shows(RootTab.TIMELINE))
        val map = container.mapViewModelFactory(root.shows(RootTab.MAP))
        setContent { DadSagaTheme { RootRoute(root, onboarding, home, timeline, map) } }
    }
}
