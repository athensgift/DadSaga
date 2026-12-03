package app.dadsaga.presentation.home

import app.dadsaga.application.CompleteQuestUseCase
import app.dadsaga.application.DefeatBossUseCase
import app.dadsaga.application.GetHomeOverviewUseCase

/**
 * What home reads and records (ADR-0099 §2), iOS's `HomeViewModel.UseCases`, so the view model's constructor stays one
 * shape while home's use cases grow: undo and the title seen (2.6c), the moments (2.6d), the reminder (3.1b), the
 * film's offer (4.4b). A plain class: nothing compares it.
 */
class HomeUseCases(
    val getOverview: GetHomeOverviewUseCase,
    val completeQuest: CompleteQuestUseCase,
    val defeatBoss: DefeatBossUseCase,
)
