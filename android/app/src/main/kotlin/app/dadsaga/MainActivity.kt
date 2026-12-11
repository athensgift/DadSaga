package app.dadsaga

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.core.net.toUri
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
 *
 * Links reach it as `ACTION_VIEW` with a `dadsaga://` URL, from a tapped weekly note or another app (ADR-0113 §3). Any
 * app can send one, so it reads the intent's action and data and never its extras, whose mere reading can throw.
 */
class MainActivity : ComponentActivity() {
    private lateinit var root: RootViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (closeIfSecond()) return
        val container = (application as DadSagaApplication).container
        container.startOnce()
        root = ViewModelProvider.create(this, container.rootViewModelFactory)[RootViewModel::class]
        // Once: an Activity made again, or opened from Recents, brings the intent of a link opened before.
        val isFromRecents = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !isFromRecents) intent.link()?.let(root::open)
        val onboarding = container.onboardingViewModelFactory(root::onboardingFinished, root::sagaImported)
        val tabs =
            TabFactories(
                home = container.homeViewModelFactory(root.shows(RootTab.ADVENTURE), root.links),
                timeline = container.timelineViewModelFactory(root.shows(RootTab.TIMELINE), root.unsavedWork),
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
                            unsavedWork = root.unsavedWork,
                        ),
                    ),
            )
        setContent {
            // The dad's look and haptics, and the system bars and the window's ground with them (ADR-0109 §4).
            val preferences by root.preferences.collectAsStateWithLifecycle()
            AppLook(preferences) { RootRoute(root, onboarding, tabs, container.sagaFilmSheetHost) }
        }
    }

    /** A link while the app is open. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.link()?.let(root::open)
    }

    /**
     * Closes this one if it is a second screen over the first, or inside another app's task: two roots on one saga. A
     * link it brought goes on to the app's own task. `singleTask` would prevent it, but closes the camera or the photo
     * picker each time the dad comes back by the app's icon (ADR-0113 §2).
     *
     * @return whether it closed.
     */
    private fun closeIfSecond(): Boolean {
        val link = intent.link()
        // The icon makes one too, over a camera in a task that a link started: Android compares the two intents.
        val isOurs = link != null || intent.hasCategory(Intent.CATEGORY_LAUNCHER)
        // Once: where the first still isn't found below (a task whose root is something else), this one stays.
        val wasSentOn = intent.flags and Intent.FLAG_ACTIVITY_CLEAR_TOP != 0
        if (isTaskRoot || wasSentOn || !isOurs) return false
        // Closed first: the link would otherwise come back to this one, the topmost.
        finish()
        link?.let { startActivity(linkIntent(this, it)) }
        return true
    }

    companion object {
        /** Opens [link] in the app's one screen, closing a camera or picker over it. Explicit: no other app sees it. */
        fun linkIntent(
            context: Context,
            link: String,
        ): Intent =
            Intent(Intent.ACTION_VIEW, link.toUri(), context, MainActivity::class.java)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
                )

        /** Opens the app as its icon does, on whatever it showed. */
        fun iconIntent(context: Context): Intent =
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setClass(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        private fun Intent.link(): String? = dataString.takeIf { action == Intent.ACTION_VIEW }
    }
}
