package app.dadsaga.presentation.home

import app.dadsaga.application.HomeOverview
import app.dadsaga.domain.BossFight
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Quest
import app.dadsaga.domain.UnlockRules
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.localization.skillName
import app.dadsaga.presentation.shared.EntryDateWindow
import app.dadsaga.presentation.shared.LastJournal
import app.dadsaga.presentation.shared.SagaTexts
import app.dadsaga.presentation.shared.bilingual
import java.time.Instant
import java.time.ZoneId

/**
 * A card's sheet from the overview home last showed (ADR-0099 §1), iOS's `detail(for:in:)`, with the last note or
 * photos the dad left on it with this child (ADR-0103 §9). Pure.
 */
object HomeSheetMaker {
    /** @param zone the phone's zone, which the last journal's day and today are read in. */
    fun quest(
        quest: Quest,
        overview: HomeOverview,
        zone: ZoneId,
        now: Instant,
    ): QuestDetail =
        QuestDetail(
            id = quest.id,
            childID = overview.child.id,
            title = quest.title.bilingual(),
            description = quest.description.bilingual(),
            reward = skillName(quest.skill),
            tip = quest.tip?.let { tip -> TipDetail(tip.title.bilingual(), tip.steps.map { it.bilingual() }) },
            footer = if (quest.tip?.isMedical == true) Strings.medicalDisclaimer else null,
            lastJournal = lastJournal(ProgressEvent.Kind.Quest(quest.id), overview, zone),
            dateWindow = dateWindow(quest.worldID, overview, now, zone),
        )

    /** @param zone the phone's zone, which the last journal's day and today are read in. */
    fun boss(
        boss: BossFight,
        overview: HomeOverview,
        zone: ZoneId,
        now: Instant,
    ): BossDetail =
        BossDetail(
            id = boss.id,
            childID = overview.child.id,
            title = boss.title.bilingual(),
            intro = boss.intro.bilingual(),
            guide = boss.guide.map { it.bilingual() },
            reward = boss.badge.bilingual(),
            recorded = if (boss.id in overview.defeatedBossIDs) SagaTexts.recorded(boss) else null,
            lastJournal = lastJournal(ProgressEvent.Kind.Boss(boss.id), overview, zone),
            dateWindow = dateWindow(boss.worldID, overview, now, zone),
        )

    /**
     * The quest a link names, for the child shown (ADR-0023): from the whole catalog, as last week's note may name one
     * of the previous world; `null` when it is gone or not offered to this child (ADR-0053).
     */
    fun linked(
        questID: String,
        overview: HomeOverview,
        zone: ZoneId,
        now: Instant,
    ): QuestDetail? =
        overview.catalog
            .quest(questID)
            ?.takeIf { UnlockRules.isOffered(it, overview.catalog, overview.adventure.age, overview.family) }
            ?.let { quest(it, overview, zone, now) }

    /** A quest of the overview, else a boss of its world, the situational ones included, as iOS's `select(cardID:)`. */
    fun card(
        id: String,
        overview: HomeOverview,
        zone: ZoneId,
        now: Instant,
    ): SheetCard? =
        overview.quests.firstOrNull { it.id == id }?.let { quest(it, overview, zone, now) }
            ?: (overview.bosses + overview.situationalBosses)
                .firstOrNull { it.id == id }
                ?.let { boss(it, overview, zone, now) }

    /**
     * [card] made again from a new [overview], or `null` when it is gone. The grid is made again, as an Undo may have
     * given a first back; a first's page stays as it is.
     */
    fun remade(
        card: SheetCard,
        overview: HomeOverview,
        zone: ZoneId,
        now: Instant,
    ): SheetCard? =
        when (card) {
            is QuestDetail -> overview.catalog.quest(card.id)?.let { quest(it, overview, zone, now) }
            is BossDetail -> overview.catalog.boss(card.id)?.let { boss(it, overview, zone, now) }
            is MomentCapture -> if (card.step is MomentStep.Choice) HomeMomentMaker.capture(overview, card.id) else card
        }

    /** Any day up to today for a card of before the birth, from the birth day for every other (`UnlockRules`). */
    private fun dateWindow(
        worldID: String,
        overview: HomeOverview,
        now: Instant,
        zone: ZoneId,
    ): EntryDateWindow =
        EntryDateWindow.of(overview.catalog.world(worldID)?.isBeforeBirth == true, overview.child, now, zone)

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
