package app.dadsaga.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.unit.dp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** ADR-0092 §4, §6: where rows stack, and how tall an icon beside its text is. */
class AdaptiveLayoutTests {
    @Test
    fun `given iOS's standard text sizes, when the font scale is up to xxxLarge, then rows stay side by side`() {
        for (scale in listOf(0.85f, 1f, 1.15f, 1.3f, 1.35f)) {
            assertFalse(isAccessibilityFontScale(scale), "$scale")
        }
    }

    @Test
    fun `given Android's larger font sizes, when the font scale is 1_5 or more, then rows stack`() {
        for (scale in listOf(1.5f, 1.8f, 2f)) {
            assertTrue(isAccessibilityFontScale(scale), "$scale")
        }
    }

    @Test
    fun `given a font drawn larger, when its line is measured, then it keeps the style's proportion`() {
        val typography = Typography()
        assertEquals(24.dp, lineHeight(16.dp, typography.bodyLarge))
        assertEquals(48.dp, lineHeight(32.dp, typography.bodyLarge))
        assertEquals(16.dp, lineHeight(12.dp, typography.bodySmall))
    }
}
