package app.dadsaga.presentation.shared

import app.dadsaga.domain.Appearance
import app.dadsaga.domain.Preferences
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The preferences as the screens show them, and back (ADR-0109 §3). */
class PreferencesChoiceTests {
    @Test
    fun `given each appearance and haptics setting, when shown and stored again, then nothing changes`() {
        Appearance.entries.forEach { appearance ->
            listOf(true, false).forEach { haptics ->
                val stored = Preferences(appearance, haptics)

                assertEquals(stored, PreferencesChoice.of(stored).toDomain())
            }
        }
    }

    @Test
    fun `given the defaults, when shown, then Automatic with haptics on`() {
        assertEquals(
            PreferencesChoice(AppearanceChoice.SYSTEM, isHapticsEnabled = true),
            PreferencesChoice.of(Preferences.DEFAULT),
        )
    }
}
