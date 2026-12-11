package app.dadsaga.presentation.shared

import android.view.inspector.WindowInspector
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.platform.app.InstrumentationRegistry

/**
 * Back, given to the newest of the app's windows (a sheet, a dialog over it, the photo viewer) through that window's
 * own `OnBackPressedDispatcher`, as the root's tests give it to the activity.
 *
 * Not a key sent with `Instrumentation.sendKeyDownUpSync`: the system hands that one to whichever window holds its
 * input focus. Eight tests that sent it failed for days with Back reaching nothing and passed again with nothing
 * changed; the cause was never reproduced. Through the dispatcher the same callbacks run as for a real Back.
 *
 * Dialogs only: a Compose `Popup` (a `DropdownMenu`) has no dispatcher of its own, and pressing Back while one is open
 * fails here.
 */
fun ComposeTestRule.pressBack() {
    waitForIdle()
    InstrumentationRegistry.getInstrumentation().runOnMainSync {
        val window = WindowInspector.getGlobalWindowViews().last()
        val owner = checkNotNull(window.findViewTreeOnBackPressedDispatcherOwner()) { "$window has no Back dispatcher" }
        owner.onBackPressedDispatcher.onBackPressed()
    }
    waitForIdle()
}
