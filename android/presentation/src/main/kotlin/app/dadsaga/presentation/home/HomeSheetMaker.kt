package app.dadsaga.presentation.home

import app.dadsaga.application.HomeOverview
import app.dadsaga.domain.BossFight
import app.dadsaga.domain.Quest
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.bilingual

/**
 * A card's sheet from the overview home last showed (ADR-0099 §1), iOS's `detail(for:in:)`. Pure. The last journal
 * joins it in 2.6d.
 */
object HomeSheetMaker {
    fun quest(
        quest: Quest,
        overview: HomeOverview,
    ): QuestDetail =
        QuestDetail(
            id = quest.id,
            childID = overview.child.id,
            title = quest.title.bilingual(),
            description = quest.description.bilingual(),
            reward = HomeTexts.skill(quest.skill),
            tip = quest.tip?.let { tip -> TipDetail(tip.title.bilingual(), tip.steps.map { it.bilingual() }) },
            footer = if (quest.tip?.isMedical == true) Strings.medicalDisclaimer else null,
        )

    fun boss(
        boss: BossFight,
        overview: HomeOverview,
    ): BossDetail =
        BossDetail(
            id = boss.id,
            childID = overview.child.id,
            title = boss.title.bilingual(),
            intro = boss.intro.bilingual(),
            guide = boss.guide.map { it.bilingual() },
            reward = boss.badge.bilingual(),
            recorded = if (boss.id in overview.defeatedBossIDs) HomeTexts.recorded(boss) else null,
        )
}
