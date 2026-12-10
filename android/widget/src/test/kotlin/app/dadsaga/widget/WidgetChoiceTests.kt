package app.dadsaga.widget

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.UUID

/** One widget's stored choice (ADR-0114 §6). */
class WidgetChoiceTests {
    private val child = UUID.randomUUID()

    @Test
    fun `given a widget never configured, when reading, then it is the first child with the photo on`() {
        assertEquals(WidgetChoice(childID = null, showsPhoto = true), WidgetChoice.of(mutablePreferencesOf()))
    }

    @Test
    fun `given a choice, when written and read, then it is the same`() {
        for (choice in listOf(
            WidgetChoice(child, showsPhoto = false),
            WidgetChoice(child),
            WidgetChoice(null, false),
        )) {
            val state = mutablePreferencesOf()
            choice.writeTo(state)

            assertEquals(choice, WidgetChoice.of(state))
        }
    }

    @Test
    fun `given a child was chosen, when writing no child, then the old one is gone`() {
        val state = mutablePreferencesOf()
        WidgetChoice(child).writeTo(state)
        WidgetChoice(null).writeTo(state)

        assertEquals(WidgetChoice(), WidgetChoice.of(state))
    }

    @Test
    fun `given an id that is no id, when reading, then it is the first child`() {
        assertEquals(WidgetChoice(), WidgetChoice.of(mutablePreferencesOf(stringPreferencesKey("child") to "Νίκος")))
    }
}
