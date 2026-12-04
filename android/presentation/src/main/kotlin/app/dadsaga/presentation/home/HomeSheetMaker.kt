package app.dadsaga.presentation.home

import app.dadsaga.application.HomeOverview
import app.dadsaga.domain.BossFight
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Quest
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.LastJournal
import app.dadsaga.presentation.shared.bilingual
import java.time.ZoneId

/**
 * A card's sheet from the overview home last showed (ADR-0099 §1), iOS's `detail(for:in:)`, with the last note or
 * photos the dad left on it with this child (ADR-0103 §9). Pure.
 */
object HomeSheetMaker {
    /** @param zone the phone's zone, which the last journal's day is read in. */
    fun quest(
        quest: Quest,
        overview: HomeOverview,
        zone: ZoneId,
    ): QuestDetail =
        QuestDetail(
            id = quest.id,
            childID = overview.child.id,
            title = quest.title.bilingual(),
            description = quest.description.bilingual(),
            reward = HomeTexts.skill(quest.skill),
            tip = quest.tip?.let { tip -> TipDetail(tip.title.bilingual(), tip.steps.map { it.bilingual() }) },
            footer = if (quest.tip?.isMedical == true) Strings.medicalDisclaimer else null,
            lastJournal = lastJournal(ProgressEvent.Kind.Quest(quest.id), overview, zone),
        )

    /** @param zone the phone's zone, which the last journal's day is read in. */
    fun boss(
        boss: BossFight,
        overview: HomeOverview,
        zone: ZoneId,
    ): BossDetail =
        BossDetail(
            id = boss.id,
            childID = overview.child.id,
            title = boss.title.bilingual(),
            intro = boss.intro.bilingual(),
            guide = boss.guide.map { it.bilingual() },
            reward = boss.badge.bilingual(),
            recorded = if (boss.id in overview.defeatedBossIDs) HomeTexts.recorded(boss) else null,
            lastJournal = lastJournal(ProgressEvent.Kind.Boss(boss.id), overview, zone),
        )

    /**
     * "Last time (Nov 3) you wrote:" over a note, "Last time (Nov 3)" over photos alone; the day in the phone's zone.
     */
    private fun lastJournal(
        kind: ProgressEvent.Kind,
        overview: HomeOverview,
        zone: ZoneId,
    ): LastJournal? {
        val entry = overview.progress.lastJournal(kind, overview.child.id) ?: return null
        val day = LocalizedText.DayMonth(entry.date.atZone(zone).toLocalDate())
        val title = if (entry.note == null) Strings.lastTime(day) else Strings.lastTimeYouWrote(day)
        return LastJournal(title, entry.note, entry.photoIDs)
    }
}
