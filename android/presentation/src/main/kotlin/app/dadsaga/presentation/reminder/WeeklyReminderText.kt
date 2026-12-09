package app.dadsaga.presentation.reminder

import android.content.res.Resources
import app.dadsaga.application.ReminderTextProvider
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.domain.LocalizedText as ContentText

/**
 * The words of the weekly note, in the language the app speaks when the notes are written (ADR-0024, ADR-0111 §11):
 * "This week's quest", and the quest's title, after the child's name only with siblings («Λένα · Διάβασε ένα βιβλίο
 * μαζί»). No count, no "you haven't", nothing left: it only suggests (ADR-0006). The settings page's day and time join
 * it with 3.1b.
 *
 * @param resources `resourcesInAppLanguage()`, read at each note: the app's language changes while the process lives.
 */
class WeeklyReminderText(
    private val resources: () -> Resources,
) : ReminderTextProvider {
    override fun title(): String = Strings.thisWeeksQuest.resolve(resources())

    override fun body(
        questTitle: ContentText,
        childName: String?,
    ): String {
        val quest = LocalizedText.Bilingual(el = questTitle.el, en = questTitle.en).resolve(resources())
        return childName?.let { "$it · $quest" } ?: quest
    }
}
