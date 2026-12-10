package app.dadsaga.widget

import app.dadsaga.application.AppLink
import app.dadsaga.application.WeeklyHighlights
import app.dadsaga.domain.Skill
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.localization.skillName
import java.time.LocalDate
import java.time.ZoneId
import app.dadsaga.domain.LocalizedText as ContentText

/**
 * Turns this week's highlights into what the widget shows (ADR-0023, ADR-0114 §2). Calm on purpose (ADR-0006): nothing
 * "left", "missed" or counted down.
 *
 * @param zone the phone's, read on every call: it changes while the app runs.
 */
class HomeWidgetPresenter(
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    /** `null` [highlights] mean there is no family yet (or the data could not be read). */
    fun content(
        highlights: WeeklyHighlights?,
        showsPhoto: Boolean,
    ): HomeWidgetContent {
        if (highlights == null) return HomeWidgetContent.Message(Strings.openDadsagaToStartThe)
        return HomeWidgetContent.Tiles(
            childName = highlights.child.name.takeIf { highlights.childCount > 1 },
            quest = questTile(highlights),
            moment = momentTile(highlights, showsPhoto),
        )
    }

    /** The widget picker's preview. Made-up content, never the family's data. */
    fun sample(today: LocalDate): HomeWidgetContent =
        HomeWidgetContent.Tiles(
            childName = null,
            quest =
                HomeWidgetContent.QuestTile(
                    header = Strings.questOfTheWeek,
                    title = Strings.cuddleTime,
                    skill = skillName(Skill.CARE),
                    doneText = null,
                    link = null,
                ),
            moment =
                HomeWidgetContent.MomentTile(
                    header = Strings.legendaryMoment,
                    emoji = "👣",
                    title = Strings.firstSteps,
                    date = LocalizedText.Day(today),
                    photo = null,
                    link = null,
                ),
        )

    private fun questTile(highlights: WeeklyHighlights): HomeWidgetContent.QuestTile {
        val childID = highlights.child.id
        return when (val slot = highlights.quest) {
            is WeeklyHighlights.QuestSlot.Suggested -> {
                HomeWidgetContent.QuestTile(
                    header = Strings.questOfTheWeek,
                    title = slot.quest.title.shown(),
                    skill = skillName(slot.quest.skill),
                    doneText = if (slot.isDone) Strings.doneThisWeek else null,
                    link = AppLink.Quest(slot.quest.id, childID),
                )
            }

            WeeklyHighlights.QuestSlot.ComingSoon -> {
                HomeWidgetContent.QuestTile(
                    header = Strings.questOfTheWeek,
                    title = Strings.adventuresComingSoon,
                    skill = null,
                    doneText = null,
                    link = AppLink.Child(childID),
                )
            }
        }
    }

    private fun momentTile(
        highlights: WeeklyHighlights,
        showsPhoto: Boolean,
    ): HomeWidgetContent.MomentTile {
        val childID = highlights.child.id
        val moment =
            highlights.latestMoment ?: return HomeWidgetContent.MomentTile(
                header = Strings.legendaryMoment,
                emoji = "⭐️",
                title = Strings.momentsEmpty,
                date = null,
                photo = null,
                link = AppLink.Child(childID),
            )
        return HomeWidgetContent.MomentTile(
            header = Strings.legendaryMoment,
            emoji = moment.first.emoji,
            title = moment.first.title.shown(),
            date = LocalizedText.Day(moment.date.atZone(zone()).toLocalDate()),
            photo = if (showsPhoto) highlights.momentPhoto?.let(::WidgetPhoto) else null,
            link = AppLink.Moment(moment.eventID, childID),
        )
    }

    private fun ContentText.shown(): LocalizedText = LocalizedText.Bilingual(el = el, en = en)

    companion object {
        /** Longest side of the photo the widget asks for: sharp on half a medium widget, still tiny in memory. */
        const val PHOTO_MAX_PIXEL_SIZE = 720
    }
}
