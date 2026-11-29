package app.dadsaga.application

import app.dadsaga.domain.Appearance
import app.dadsaga.domain.Preferences
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The Swift core's `PreferencesUseCaseTests` (in `SettingsUseCaseTests`). */
class PreferencesUseCaseTests {
    @Test
    fun `Given nothing saved, when reading, then System with haptics on, and after saving Dark, Dark`() =
        runTest {
            val repository = InMemoryPreferences()
            assertEquals(Preferences.DEFAULT, DefaultGetPreferencesUseCase(repository).execute())

            DefaultSavePreferencesUseCase(repository).execute(Preferences(Appearance.DARK, hapticsEnabled = false))

            assertEquals(
                Preferences(Appearance.DARK, hapticsEnabled = false),
                DefaultGetPreferencesUseCase(repository).execute(),
            )
        }
}
