package app.dadsaga.presentation.home

import app.dadsaga.application.GetPhotoUseCase
import app.dadsaga.application.PickedFile
import app.dadsaga.presentation.shared.PhotoLoader
import java.time.LocalDate
import java.util.UUID

/** Home's actions, recorded for the screen's device tests. */
internal class RecordingHomeActions : HomeActions {
    val chosen = mutableListOf<UUID>()
    var retries = 0
    val cards = mutableListOf<String>()
    var dismissals = 0
    var completions = 0
    var defeats = 0
    val situational = mutableListOf<Boolean>()
    val opened = mutableListOf<String>()
    var undos = 0
    var titleCardsClosed = 0
    val spoken = mutableListOf<SpokenNews>()

    override fun retry() {
        retries += 1
    }

    override fun selectChild(id: UUID) {
        chosen += id
    }

    var currentWorldShown = 0

    override fun showCurrentWorld() {
        currentWorldShown += 1
    }

    override fun onForeground() = Unit

    override fun selectCard(id: String) {
        cards += id
    }

    override fun dismissSheet() {
        dismissals += 1
    }

    override fun completeSelectedQuest() {
        completions += 1
    }

    override fun defeatSelectedBoss() {
        defeats += 1
    }

    override fun setCardDay(day: LocalDate) {
        days += day
    }

    override fun setSituationalOpen(open: Boolean) {
        situational += open
    }

    override fun openDoneCard(id: String) {
        opened += id
    }

    override fun undoLastRecord() {
        undos += 1
    }

    override fun closeTitleCard() {
        titleCardsClosed += 1
    }

    override fun spoke(news: SpokenNews) {
        spoken += news
    }

    var capturesStarted = 0
    val firstsPicked = mutableListOf<String>()
    var backs = 0
    val momentsEdited = mutableListOf<UUID>()
    val days = mutableListOf<LocalDate>()
    var momentSaves = 0
    var momentDeletions = 0

    override fun startCapture() {
        capturesStarted += 1
    }

    override fun pickFirst(firstID: String) {
        firstsPicked += firstID
    }

    override fun backToFirsts() {
        backs += 1
    }

    override fun editMoment(id: UUID) {
        momentsEdited += id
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

    var discards = 0
    var keptEditing = 0
    val notes = mutableListOf<String>()
    val picks = mutableListOf<List<PickedFile>>()
    var photosTaken = 0
    var camerasLaunched = 0
    val camerasClosed = mutableListOf<Boolean>()
    val covers = mutableListOf<String>()
    val removed = mutableListOf<String>()

    val reminderAnswers = mutableListOf<Boolean>()

    override fun answerReminderOffer(accept: Boolean) {
        reminderAnswers += accept
    }

    val filmOfferAnswers = mutableListOf<Boolean>()

    override fun answerSagaOffer(accept: Boolean) {
        filmOfferAnswers += accept
    }

    override fun discardChanges() {
        discards += 1
    }

    override fun keepEditing() {
        keptEditing += 1
    }

    override fun noteChanged(note: String) {
        notes += note
    }

    override fun photosPicked(files: List<PickedFile>) {
        picks += files
    }

    override fun takePhoto() {
        photosTaken += 1
    }

    override fun cameraLaunched() {
        camerasLaunched += 1
    }

    override fun cameraClosed(saved: Boolean) {
        camerasClosed += saved
    }

    override fun makeCover(key: String) {
        covers += key
    }

    override fun removePhoto(key: String) {
        removed += key
    }
}

/** A loader with no stored photo: every one reads as missing. */
internal val NoPhotos: PhotoLoader = GetPhotoUseCase { _, _ -> null }
