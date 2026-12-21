package app.dadsaga.presentation.timeline

import app.dadsaga.application.PickedFile
import java.time.LocalDate
import java.util.UUID

/** The timeline's actions, recorded for the screen's device tests. */
internal open class RecordingTimelineActions : TimelineActions {
    var retries = 0
    val filters = mutableListOf<UUID?>()
    val edited = mutableListOf<UUID>()
    var dismissals = 0
    var discards = 0
    var keptEditing = 0
    var journalSaves = 0
    val deletionsAsked = mutableListOf<UUID>()
    var deletionsCancelled = 0
    val deletionsConfirmed = mutableListOf<UUID>()
    var alertsDismissed = 0
    val days = mutableListOf<LocalDate>()
    var momentSaves = 0
    var momentDeletions = 0
    val notes = mutableListOf<String>()

    override fun retry() {
        retries += 1
    }

    override fun select(filter: UUID?) {
        filters += filter
    }

    override fun edit(id: UUID) {
        edited += id
    }

    override fun dismissEditor() {
        dismissals += 1
    }

    override fun discardChanges() {
        discards += 1
    }

    override fun keepEditing() {
        keptEditing += 1
    }

    override fun saveJournal() {
        journalSaves += 1
    }

    override fun setJournalDay(day: LocalDate) {
        days += day
    }

    override fun requestDeletion(id: UUID) {
        deletionsAsked += id
    }

    override fun cancelDeletion() {
        deletionsCancelled += 1
    }

    override fun confirmDeletion(id: UUID) {
        deletionsConfirmed += id
    }

    override fun dismissAlert() {
        alertsDismissed += 1
    }

    var films = 0

    override fun makeFilm() {
        films += 1
    }

    override fun setMomentDay(day: LocalDate) {
        days += day
    }

    override fun saveMoment() {
        momentSaves += 1
    }

    override fun deleteMoment() {
        momentDeletions += 1
    }

    override fun noteChanged(note: String) {
        notes += note
    }

    override fun photosPicked(files: List<PickedFile>) = Unit

    override fun takePhoto() = Unit

    override fun cameraLaunched() = Unit

    override fun cameraClosed(saved: Boolean) = Unit

    override fun makeCover(key: String) = Unit

    override fun removePhoto(key: String) = Unit
}
