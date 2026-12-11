package app.dadsaga.presentation.home

import app.dadsaga.application.AnswerSagaOfferUseCase
import app.dadsaga.application.CaptureMomentUseCase
import app.dadsaga.application.CompleteQuestUseCase
import app.dadsaga.application.DefeatBossUseCase
import app.dadsaga.application.DeleteEventUseCase
import app.dadsaga.application.GetHomeOverviewUseCase
import app.dadsaga.application.GetPhotoUseCase
import app.dadsaga.application.LoadPhotosUseCase
import app.dadsaga.application.MarkTitleSeenUseCase
import app.dadsaga.application.UndoRecordUseCase
import app.dadsaga.application.UpdateMomentUseCase
import app.dadsaga.presentation.reminder.ReminderUseCases

/**
 * What home reads and records (ADR-0099 §2), iOS's `HomeViewModel.UseCases`, so the view model's constructor stays one
 * shape while home's use cases grow: the film's offer joined with 4.4b (ADR-0123 §9). Undo and the title seen came with 2.6c
 * (ADR-0100 §1); the photos the sheets bring in and show with 2.6d-ii (ADR-0103 §9); a first's capture, edit and
 * deletion with 2.6d-iii (ADR-0104 §8); the weekly reminder's offer with 3.1b (ADR-0111 §8). A plain
 * class: nothing compares it.
 */
class HomeUseCases(
    val getOverview: GetHomeOverviewUseCase,
    val completeQuest: CompleteQuestUseCase,
    val defeatBoss: DefeatBossUseCase,
    val undoRecord: UndoRecordUseCase,
    val markTitleSeen: MarkTitleSeenUseCase,
    val loadPhotos: LoadPhotosUseCase,
    val getPhoto: GetPhotoUseCase,
    val captureMoment: CaptureMomentUseCase,
    val updateMoment: UpdateMomentUseCase,
    val deleteEvent: DeleteEventUseCase,
    val reminder: ReminderUseCases,
    val answerSagaOffer: AnswerSagaOfferUseCase,
)
