package app.dadsaga.presentation.timeline

import app.dadsaga.application.DeleteEventUseCase
import app.dadsaga.application.GetPhotoUseCase
import app.dadsaga.application.GetProfileUseCase
import app.dadsaga.application.GetTimelineUseCase
import app.dadsaga.application.LoadPhotosUseCase
import app.dadsaga.application.UpdateJournalUseCase
import app.dadsaga.application.UpdateMomentUseCase

/** What the timeline reads and writes (ADR-0105 §3). */
class TimelineUseCases(
    val getProfile: GetProfileUseCase,
    val getTimeline: GetTimelineUseCase,
    val getPhoto: GetPhotoUseCase,
    val deleteEvent: DeleteEventUseCase,
    val updateJournal: UpdateJournalUseCase,
    val updateMoment: UpdateMomentUseCase,
    val loadPhotos: LoadPhotosUseCase,
)
