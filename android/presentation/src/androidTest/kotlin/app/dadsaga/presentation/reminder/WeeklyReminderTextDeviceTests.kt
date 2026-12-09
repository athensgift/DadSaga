package app.dadsaga.presentation.reminder

import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import app.dadsaga.domain.LocalizedText as ContentText

/**
 * The Swift core's `notificationText` (`WeeklyReminderPresentationTests`), over the generated strings in each language.
 * Run by hand on the emulator (`./gradlew :presentation:connectedDebugAndroidTest`); `check` compiles it.
 */
@RunWith(AndroidJUnit4::class)
class WeeklyReminderTextDeviceTests {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun resources(language: String): Resources {
        val configuration =
            Configuration(context.resources.configuration).apply { setLocales(LocaleList(Locale(language))) }
        return context.createConfigurationContext(configuration).resources
    }

    @Test
    fun givenAQuestTitle_whenWritingTheNotification_thenANameLeadsOnlyWhenThereAreSiblings() {
        val greek = WeeklyReminderText { resources("el") }
        val quest = ContentText(el = "Διάβασε ένα βιβλίο μαζί", en = "Read a book together")

        assertEquals("Η αποστολή της εβδομάδας", greek.title())
        assertEquals("Διάβασε ένα βιβλίο μαζί", greek.body(quest, childName = null))
        assertEquals("Λένα · Διάβασε ένα βιβλίο μαζί", greek.body(quest, childName = "Λένα"))
        assertEquals("This week's quest", WeeklyReminderText { resources("en") }.title())
    }
}
