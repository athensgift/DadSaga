package app.dadsaga.presentation.reminder

import android.Manifest
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The system's dialog, launched once (ADR-0111 §7), over a registry that records instead of showing it. Run by hand on
 * the emulator: `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class NotificationPermissionRequestDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val calls = mutableListOf<String>()
    private var asks by mutableStateOf(false)
    private var requestCode = 0

    private val registry =
        object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                this@NotificationPermissionRequestDeviceTests.requestCode = requestCode
                calls += "launch $input"
            }
        }

    private val owner =
        object : ActivityResultRegistryOwner {
            override val activityResultRegistry = registry
        }

    @Test
    fun givenTheFlag_whenRaised_thenItIsUsedUpThenAskedOnceThroughARecreationAndARefusalIsAnAnswer() {
        val restoration = StateRestorationTester(rule)
        restoration.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                NotificationPermissionRequest(
                    asks,
                    onAsked = {
                        calls += "asked"
                        asks = false
                    },
                    onAnswered = { calls += "answered" },
                )
            }
        }
        rule.waitForIdle()
        assertEquals(emptyList<String>(), calls)

        asks = true
        rule.waitForIdle()
        restoration.emulateSavedInstanceStateRestore()
        rule.waitForIdle()
        val asked = listOf("asked", "launch ${Manifest.permission.POST_NOTIFICATIONS}")
        assertEquals(asked, calls)

        rule.runOnUiThread { registry.dispatchResult(requestCode, false) }
        rule.waitForIdle()
        assertEquals(asked + "answered", calls)
    }
}
