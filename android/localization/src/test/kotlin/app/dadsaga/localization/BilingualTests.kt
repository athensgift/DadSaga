package app.dadsaga.localization

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * The content's own text picks its language as the strings around it do (ADR-0097 §6). The resources' language is
 * already the app's by `resourcesInAppLanguage()`; `StringsReadBackTests` checks the two together on the emulator.
 */
class BilingualTests {
    private val title = LocalizedText.Bilingual(el = "Σούπερ Μπαμπάς", en = "Super Dad")

    @Test
    fun `given Greek resources, when resolved, then the Greek`() {
        assertEquals("Σούπερ Μπαμπάς", title.inLanguage("el"))
    }

    @Test
    fun `given English, French or no language, when resolved, then the English`() {
        for (language in listOf("en", "fr", "")) {
            assertEquals("Super Dad", title.inLanguage(language), language)
        }
    }
}
