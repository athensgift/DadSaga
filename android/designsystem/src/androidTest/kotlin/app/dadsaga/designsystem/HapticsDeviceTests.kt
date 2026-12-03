package app.dadsaga.designsystem

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Haptics are on until the root provides the dad's preference (ADR-0100 §7, 2.9b). */
@RunWith(AndroidJUnit4::class)
class HapticsDeviceTests {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun givenNoPreferenceProvided_whenRead_thenHapticsAreOn() {
        var enabled = false
        rule.setContent { enabled = LocalHapticsEnabled.current }

        assertTrue(enabled)
    }
}
