package app.dadsaga.designsystem

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The theme as Compose provides it on a phone: the raised contrast's secondary text, and the content colour a ripple
 * takes (ADR-0092 §3, §6). Run by hand on the emulator: `./gradlew :designsystem:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class DadSagaThemeDeviceTests {
    @get:Rule
    val rule = createComposeRule()

    private class Drawn(
        val secondary: Color,
        val onSurfaceVariant: Color,
        val content: Color,
    )

    private fun drawn(
        dark: Boolean,
        increasedContrast: Boolean,
    ): Drawn {
        var drawn: Drawn? = null
        rule.setContent {
            DadSagaTheme(darkTheme = dark, increasedContrast = increasedContrast) {
                drawn =
                    Drawn(
                        DSColor.textSecondary,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                        LocalContentColor.current,
                    )
            }
        }
        rule.waitForIdle()
        return checkNotNull(drawn)
    }

    private fun expected(
        pair: ColorPair,
        dark: Boolean,
    ) = composeColor(pair.resolve(DSAppearance(dark, isIncreasedContrast = false)))

    @Test
    fun givenTheContrastRaisedInLight_whenDrawn_thenSecondaryTextIsTheIncreasedValue() {
        val drawn = drawn(dark = false, increasedContrast = true)
        assertEquals(expected(DSText.secondaryIncreased, dark = false), drawn.secondary)
        assertEquals(expected(DSText.secondaryIncreased, dark = false), drawn.onSurfaceVariant)
    }

    @Test
    fun givenTheContrastRaisedInDark_whenDrawn_thenSecondaryTextIsTheIncreasedValue() {
        val drawn = drawn(dark = true, increasedContrast = true)
        assertEquals(expected(DSText.secondaryIncreased, dark = true), drawn.secondary)
        assertEquals(expected(DSText.secondaryIncreased, dark = true), drawn.onSurfaceVariant)
    }

    @Test
    fun givenTheDefaultContrast_whenDrawn_thenSecondaryTextIsTheStandardValue() {
        val drawn = drawn(dark = false, increasedContrast = false)
        assertEquals(expected(DSText.secondary, dark = false), drawn.secondary)
    }

    @Test
    fun givenDarkMode_whenDrawn_thenTheContentColourIsPrimaryText() {
        assertEquals(expected(DSText.primary, dark = true), drawn(dark = true, increasedContrast = false).content)
    }

    @Test
    fun givenLightMode_whenDrawn_thenTheContentColourIsPrimaryText() {
        assertEquals(expected(DSText.primary, dark = false), drawn(dark = false, increasedContrast = false).content)
    }
}
